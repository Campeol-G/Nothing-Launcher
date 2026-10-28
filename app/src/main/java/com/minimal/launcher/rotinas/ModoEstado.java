package com.minimal.launcher.rotinas;

import android.content.Context;
import android.provider.Settings;

import androidx.annotation.NonNull;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * What this app applied to the phone, in a file of its own.
 *
 * It cannot live in the preferences: importing a settings file replaces them
 * whole, and a phone left silent whose "what I applied" was wiped by that import
 * would have no way back. Three numbers, written before the system call and not
 * after — a state recorded late is a state that can be lost with the process.
 *
 * <p>The boot id tells apart a filter this app applied from one the phone simply
 * lost on reboot. Without that, coming back from a reboot would look like
 * somebody changing Do Not Disturb by hand, and the home screen would warn about
 * a choice nobody made.
 */
public final class ModoEstado {

    private static final String ARQUIVO = "modo_aplicado.txt";

    /** The filter this app left applied. Zero means it applied nothing. */
    public final int aplicado;
    /** The filter that was there before, to give back at the end of the block. */
    public final int anterior;
    /** The boot that saw the change; zero when the file predates this field. */
    public final long bootId;

    private ModoEstado(int aplicado, int anterior, long bootId) {
        this.aplicado = aplicado;
        this.anterior = anterior;
        this.bootId = bootId;
    }

    @NonNull
    public static ModoEstado ler(@NonNull Context context) {
        File arquivo = arquivo(context);
        if (!arquivo.exists()) {
            // The common case by far: this is checked on every minute tick, and an
            // exception per minute is not a cost worth paying.
            return new ModoEstado(0, 0, 0);
        }
        try {
            String texto = new String(Files.readAllBytes(arquivo.toPath()), StandardCharsets.UTF_8);
            String[] linhas = texto.trim().split("\n");
            if (linhas.length < 2) {
                return new ModoEstado(0, 0, 0);
            }
            int aplicado = Integer.parseInt(linhas[0].trim());
            int anterior = Integer.parseInt(linhas[1].trim());
            // A file from before the boot id existed has two lines; zero means
            // "no information", treated as the same boot by the caller.
            long bootId = linhas.length >= 3 ? Long.parseLong(linhas[2].trim()) : 0L;
            return new ModoEstado(aplicado, anterior, bootId);
        } catch (IOException | RuntimeException semArquivo) {
            // No file, or a file that cannot be read: nothing is applied, and the
            // block still hides and closes apps.
            return new ModoEstado(0, 0, 0);
        }
    }

    public static void gravar(@NonNull Context context, int aplicado, int anterior) {
        gravar(context, aplicado, anterior, bootIdAtual(context));
    }

    public static void gravar(@NonNull Context context, int aplicado, int anterior, long bootId) {
        escrever(context, aplicado + "\n" + anterior + "\n" + bootId + "\n");
    }

    public static void limpar(@NonNull Context context) {
        File arquivo = arquivo(context);
        if (arquivo.exists() && !arquivo.delete()) {
            // Left behind on purpose: the next check reads it and tries again.
            android.util.Log.w("MODO", "estado não apagado: " + arquivo);
        }
    }

    /**
     * The system's boot count. It changes only on a real boot, unlike the wall
     * clock minus uptime, whose two readings drift by milliseconds within the
     * same boot and made the app misread its own record as a previous boot.
     * Zero means the phone could not tell; the caller treats it as no information.
     */
    public static long bootIdAtual(@NonNull Context context) {
        try {
            int contagem = Settings.Global.getInt(context.getContentResolver(),
                    Settings.Global.BOOT_COUNT, 0);
            return bootIdDeContagem(contagem);
        } catch (RuntimeException semAjuste) {
            // Some ROMs restrict this setting; "unknown" is safer than a guess.
            return 0;
        }
    }

    static long bootIdDeContagem(int contagem) {
        return contagem > 0 ? contagem : 0;
    }

    private static void escrever(@NonNull Context context, @NonNull String conteudo) {
        try (FileOutputStream saida = new FileOutputStream(arquivo(context))) {
            saida.write(conteudo.getBytes(StandardCharsets.UTF_8));
            saida.flush();
            // fsync before returning: the record must be on disk before the
            // system call it describes, or a crash could leave the phone silent
            // with nothing that says who silenced it.
            saida.getFD().sync();
        } catch (IOException e) {
            android.util.Log.w("MODO", "estado não escrito: " + e);
        }
    }

    @NonNull
    private static File arquivo(@NonNull Context context) {
        return new File(context.getApplicationContext().getFilesDir(), ARQUIVO);
    }
}
