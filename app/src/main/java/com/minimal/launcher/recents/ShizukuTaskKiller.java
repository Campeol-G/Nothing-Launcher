package com.minimal.launcher.recents;

import android.content.pm.PackageManager;
import android.os.Process;
import android.os.ParcelFileDescriptor;

import androidx.annotation.NonNull;

import java.util.List;

import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;

/**
 * Encerramento por trás do Shizuku, como melhor esforço: nada aqui lança, e
 * encerrar é o bônus que pode não vir. Ele encerra o processo, não remove a
 * task.
 *
 * O comando sai por `newProcess`, que está um nível abaixo da API pública do
 * Shizuku 13.1.5; o caminho usado é `getBinder` mais `asInterface`, só com os
 * artefatos públicos que o projeto declara.
 */
public final class ShizukuTaskKiller implements TaskKiller {

    /** O pacote que esta classe nunca pode encerrar: o próprio launcher. */
    @NonNull
    private final String selfPackage;

    /** Já pedimos? A resposta do usuário é definitiva; repetir só incomoda. */
    private boolean permissionRequested;

    /**
     * @param selfPackage o pacote do próprio launcher, injetado em vez de
     * descoberto por dentro: evita depender de `BuildConfig`, que este build
     * nem gera.
     */
    public ShizukuTaskKiller(@NonNull String selfPackage) {
        this.selfPackage = selfPackage;
    }

    /**
     * Este pacote pode ser encerrado por esta classe? Não o nosso: o launcher
     * aparece na própria lista de recentes, e sem esta guarda o X nele executa
     * `am force-stop` no processo que está desenhando a tela.
     */
    static boolean canKill(@NonNull String packageName, @NonNull String selfPackage) {
        return !packageName.isEmpty() && !packageName.equals(selfPackage);
    }

    /**
     * O Shizuku está pronto? A tela depende disso tanto para ler as tasks
     * quanto para encerrar, então a pergunta é do serviço.
     */
    static boolean isPermissionGranted() {
        try {
            return Shizuku.pingBinder()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (RuntimeException noService) {
            // checkSelfPermission passa por requireService(), que lança quando
            // o binder ainda não chegou.
            return false;
        }
    }

    @Override
    public boolean isAvailable() {
        return isPermissionGranted();
    }

    @Override
    public void kill(@NonNull String packageName) {
        if (!canKill(packageName, selfPackage)) {
            return;
        }
        if (!isAvailable()) {
            // Melhor pedir na hora em que a pessoa quer a lista, e não quando
            // ela toca no X: consentimento pedido tarde chega tarde demais.
            requestPermissionOnce();
            return;
        }
        forceStop(packageName);
    }

    /**
     * Pede o consentimento do Shizuku, uma vez só, assim que a tela abre:
     * adiado para o toque no X, a pessoa descobriria o X antes de saber que a
     * tela depende do Shizuku.
     */
    public void requestPermission() {
        if (!Shizuku.pingBinder()) {
            return;
        }
        requestPermissionOnce();
    }

    @Override
    public void killAll(@NonNull List<String> packageNames) {
        for (String packageName : packageNames) {
            kill(packageName);
        }
    }

    /**
     * `am force-stop` no processo do Shizuku, que roda como UID 2000. Um
     * processo por comando: o IRemoteProcess é destruído logo em seguida,
     * porque segurar um processo vivo só para matar outro app dá mais trabalho
     * do que repetir a criação.
     */
    private void forceStop(@NonNull String packageName) {
        IRemoteProcess process = null;
        try {
            IShizukuService service = IShizukuService.Stub.asInterface(Shizuku.getBinder());
            if (service == null) {
                return;
            }
            // force-stop quer o pacote. Encerrar o processo é o que tira o app
            // do fundo; a task em si continua registrada no sistema.
            process = service.newProcess(
                    new String[]{"am", "force-stop", packageName}, null, null);
        } catch (Throwable ignored) {
            // Binder morto, permissão negada, ROM sem `am`: encerra sem efeito.
            return;
        }
        if (process == null) {
            return;
        }
        try {
            ParcelFileDescriptor stdin = process.getOutputStream();
            if (stdin != null) {
                stdin.close();
            }
        } catch (Throwable ignored) {
            // Já executou; só o pipe de comando não fechou.
        }
        waitFor(process);
    }

    /**
     * Espera o comando terminar. Destruir o processo remoto logo depois de
     * criá-lo matava o próprio comando antes que ele rodasse: o `am force-stop`
     * saía no meio e o app ficava na lista sem ter sido encerrado.
     */
    private static void waitFor(@NonNull IRemoteProcess process) {
        try {
            // A unidade é um TimeUnit pelo nome, e não string livre: o servidor
            // faz valueOf() e "ms" não existe — o enum é MILLISECONDS. O limite
            // de 3s é só para um comando travado não segurar a fila.
            process.waitForTimeout(3_000L, java.util.concurrent.TimeUnit.MILLISECONDS.name());
        } catch (Throwable ignored) {
            // Tempo estourado ou unidade errada: o comando pode não ter rodado,
            // e o X tira o app da lista de qualquer jeito.
        }
        try {
            process.destroy();
        } catch (Throwable ignored) {
            // Já morreu sozinho, que é o caso comum.
        }
    }

    private void requestPermissionOnce() {
        if (permissionRequested) {
            return;
        }
        permissionRequested = true;
        try {
            // requestPermission pede para um PID, não para o app inteiro: quem
            // pede é o processo, e o processo é este. Passar -1 era ignorado em
            // silêncio pelo servidor.
            Shizuku.requestPermission(Process.myPid());
        } catch (Throwable ignored) {
            // Sem Shizuku não há o que pedir, e a tela segue funcionando.
        }
    }
}