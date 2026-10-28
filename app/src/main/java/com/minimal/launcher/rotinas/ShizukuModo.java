package com.minimal.launcher.rotinas;

import android.content.pm.PackageManager;
import android.os.ParcelFileDescriptor;

import androidx.annotation.NonNull;

import com.minimal.launcher.Log;

import java.util.List;
import java.util.concurrent.TimeUnit;

import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;

/**
 * The reinforcement, behind Shizuku: at the start of a block the hidden apps are
 * closed and suspended, and at the end they are unsuspended. Best effort, like
 * the X on the recents screen — without Shizuku the block still hides and still
 * silences, and nothing is touched in the system.
 *
 * <p>The command goes out through `newProcess`, the same path the recents screen
 * already uses, with the same traps: the `waitForTimeout` unit is the name of a
 * TimeUnit, and the remote process has to be waited for and destroyed, or
 * `am force-stop` dies halfway.
 */
public final class ShizukuModo {

    /** The package that must never be suspended: the launcher itself. */
    @NonNull
    private final String meuPacote;

    public ShizukuModo(@NonNull String meuPacote) {
        this.meuPacote = meuPacote;
    }

    /** Is Shizuku up and allowed? Its absence is not a failure, it is a quieter block. */
    public static boolean disponivel() {
        try {
            return Shizuku.pingBinder()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (RuntimeException semServico) {
            return false;
        }
    }

    /**
     * Closes and suspends every app of the list. The close comes first: a
     * suspended app still has its process, and closing it is what takes the
     * current screen away now instead of on the next launch attempt.
     *
     * @return true only when every `pm suspend` exited zero.
     */
    public boolean suspender(@NonNull List<String> pacotes) {
        if (!disponivel()) {
            return false;
        }
        boolean todos = true;
        for (String pacote : pacotes) {
            if (pacote == null || pacote.isEmpty() || pacote.equals(meuPacote)) {
                continue;
            }
            int parado = executar("am", "force-stop", pacote);
            if (parado != 0) {
                // Not fatal: suspend alone still keeps the app from opening.
                Log.modo("force-stop falhou: " + pacote + " exit " + parado);
            }
            int suspenso = executar("pm", "suspend", "--user", "0", pacote);
            if (suspenso != 0) {
                Log.modo("suspend falhou: " + pacote + " exit " + suspenso);
                todos = false;
            }
        }
        return todos;
    }

    /**
     * Gives every app of the list back.
     *
     * @return true only when every `pm unsuspend` exited zero.
     */
    public boolean unsuspender(@NonNull List<String> pacotes) {
        if (!disponivel()) {
            return false;
        }
        boolean todos = true;
        for (String pacote : pacotes) {
            if (pacote == null || pacote.isEmpty()) {
                continue;
            }
            int solto = executar("pm", "unsuspend", "--user", "0", pacote);
            if (solto != 0) {
                Log.modo("unsuspend falhou: " + pacote + " exit " + solto);
                todos = false;
            }
        }
        return todos;
    }

    /**
     * Runs one command and returns its exit code, or -1 when it could not run or
     * did not finish in time. Never waits without a limit: a dead binder or a
     * stuck command would otherwise block the reconciliation forever.
     */
    private int executar(@NonNull String... comando) {
        IRemoteProcess processo = null;
        try {
            IShizukuService servico = IShizukuService.Stub.asInterface(Shizuku.getBinder());
            if (servico == null) {
                return -1;
            }
            processo = servico.newProcess(comando, null, null);
            if (processo == null) {
                return -1;
            }
            fechar(processo.getOutputStream());
            boolean saiu;
            try {
                saiu = processo.waitForTimeout(3_000L, TimeUnit.MILLISECONDS.name());
            } catch (Throwable timeout) {
                Log.modo("comando sem resposta: " + timeout);
                return -1;
            }
            if (!saiu) {
                Log.modo("comando não terminou em 3s");
                return -1;
            }
            return processo.exitValue();
        } catch (Throwable semServico) {
            // Dead binder, denied permission, ROM without `am`: no command ran.
            Log.modo("comando não executado: " + semServico);
            return -1;
        } finally {
            if (processo != null) {
                try {
                    fechar(processo.getInputStream());
                } catch (Throwable ignorado) {
                    // Binder already gone.
                }
                try {
                    fechar(processo.getErrorStream());
                } catch (Throwable ignorado) {
                    // Binder already gone.
                }
                try {
                    processo.destroy();
                } catch (Throwable ignorado) {
                    // It already died on its own, which is the common case.
                }
            }
        }
    }

    private static void fechar(ParcelFileDescriptor descritor) {
        if (descritor == null) {
            return;
        }
        try {
            descritor.close();
        } catch (Throwable ignorado) {
            // The process may have closed it first.
        }
    }
}
