package com.minimal.launcher.rotinas;

import android.content.Context;

import androidx.annotation.NonNull;

import com.minimal.launcher.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * The file behind {@link SuspensosRegistro}: which apps this launcher suspended.
 * It is device state, not a preference, so it stays out of the backup — importing
 * another phone's list would leave apps suspended with no matching block.
 *
 * <p>Callers write the record before calling {@code pm suspend} and remove it
 * only after a successful {@code pm unsuspend}; a crash in between is exactly
 * what the list is for.
 */
public final class Suspensos {

    private static final String ARQUIVO = "suspensos.txt";

    private Suspensos() {
    }

    @NonNull
    public static List<SuspensosRegistro> ler(@NonNull Context context) {
        File arquivo = arquivo(context);
        if (!arquivo.exists()) {
            return new ArrayList<>();
        }
        try {
            return SuspensosRegistro.parse(
                    new String(Files.readAllBytes(arquivo.toPath()), StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException naoLido) {
            Log.modo("suspensos não lidos: " + naoLido);
            return new ArrayList<>();
        }
    }

    public static void gravar(@NonNull Context context,
                              @NonNull List<SuspensosRegistro> registros) {
        File destino = arquivo(context);
        File temporario = new File(context.getFilesDir(), ARQUIVO + ".tmp");
        try (FileOutputStream saida = new FileOutputStream(temporario)) {
            saida.write(SuspensosRegistro.serializar(registros)
                    .getBytes(StandardCharsets.UTF_8));
            saida.flush();
            // fsync before the rename: a rename over a half-written file would
            // lose the list exactly when it is needed to free the apps.
            saida.getFD().sync();
        } catch (IOException falhou) {
            Log.modo("suspensos não gravados: " + falhou);
            temporario.delete();
            return;
        }
        if (temporario.renameTo(destino)) {
            return;
        }
        // Some filesystems refuse to rename over an existing file.
        if (destino.exists() && destino.delete() && temporario.renameTo(destino)) {
            return;
        }
        Log.modo("suspensos não substituídos: " + destino);
        temporario.delete();
    }

    public static void adicionar(@NonNull Context context, @NonNull String pacote,
                                 long quando) {
        List<SuspensosRegistro> atuais = ler(context);
        List<SuspensosRegistro> novos = new ArrayList<>(atuais.size() + 1);
        boolean encontrado = false;
        for (SuspensosRegistro registro : atuais) {
            if (registro.pacote.equals(pacote)) {
                novos.add(new SuspensosRegistro(pacote, quando));
                encontrado = true;
            } else {
                novos.add(registro);
            }
        }
        if (!encontrado) {
            novos.add(new SuspensosRegistro(pacote, quando));
        }
        gravar(context, novos);
    }

    public static void remover(@NonNull Context context, @NonNull String pacote) {
        List<SuspensosRegistro> atuais = ler(context);
        List<SuspensosRegistro> novos = new ArrayList<>(atuais.size());
        for (SuspensosRegistro registro : atuais) {
            if (!registro.pacote.equals(pacote)) {
                novos.add(registro);
            }
        }
        if (novos.size() != atuais.size()) {
            gravar(context, novos);
        }
    }

    @NonNull
    private static File arquivo(@NonNull Context context) {
        return new File(context.getApplicationContext().getFilesDir(), ARQUIVO);
    }
}
