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
 * Killing behind Shizuku, as a best effort: nothing here throws, and killing is
 * the bonus that may not come. It kills the process, it does not remove the task.
 *
 * The command goes out through `newProcess`, which sits one level below Shizuku
 * 13.1.5's public API; the path used is `getBinder` plus `asInterface`, only with
 * the public artifacts the project declares.
 */
public final class ShizukuTaskKiller implements TaskKiller {

    /** The package this class must never kill: the launcher itself. */
    @NonNull
    private final String selfPackage;

    /** Did we already ask? The user's answer is final; repeating only annoys. */
    private boolean permissionRequested;

    /**
     * @param selfPackage the launcher's own package, injected instead of
     * discovered from inside: avoids depending on `BuildConfig`, which this build
     * does not even generate.
     */
    public ShizukuTaskKiller(@NonNull String selfPackage) {
        this.selfPackage = selfPackage;
    }

    /**
     * Can this package be killed by this class? Not ours: the launcher shows up in
     * its own recents list, and without this guard the X on it would run
     * `am force-stop` on the process drawing the screen.
     */
    static boolean canKill(@NonNull String packageName, @NonNull String selfPackage) {
        return !packageName.isEmpty() && !packageName.equals(selfPackage);
    }

    /**
     * Is Shizuku ready? The screen depends on it both to read tasks and to kill,
     * so the question belongs to the service.
     */
    static boolean isPermissionGranted() {
        try {
            return Shizuku.pingBinder()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (RuntimeException noService) {
            // checkSelfPermission goes through requireService(), which throws when
            // the binder has not arrived yet.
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
            // Better to ask at the moment the person wants the list, not when they
            // touch the X: consent asked late arrives too late.
            requestPermissionOnce();
            return;
        }
        forceStop(packageName);
    }

    /**
     * Asks for Shizuku's consent, only once, as soon as the screen opens: deferred
     * to the tap on the X, the person would discover the X before knowing the
     * screen depends on Shizuku.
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
     * `am force-stop` in Shizuku's process, which runs as UID 2000. One process per
     * command: the IRemoteProcess is destroyed right after, because holding a live
     * process just to kill another app is more work than repeating the creation.
     */
    private void forceStop(@NonNull String packageName) {
        IRemoteProcess process = null;
        try {
            IShizukuService service = IShizukuService.Stub.asInterface(Shizuku.getBinder());
            if (service == null) {
                return;
            }
            // force-stop wants the package. Killing the process is what takes the
            // app out of the background; the task itself stays registered in the
            // system.
            process = service.newProcess(
                    new String[]{"am", "force-stop", packageName}, null, null);
        } catch (Throwable ignored) {
            // Dead binder, permission denied, ROM without `am`: it kills with no effect.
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
            // Already ran; only the command pipe did not close.
        }
        waitFor(process);
    }

    /**
     * Waits for the command to finish. Destroying the remote process right after
     * creating it killed the command itself before it ran: `am force-stop` left
     * midway and the app stayed in the list without having been killed.
     */
    private static void waitFor(@NonNull IRemoteProcess process) {
        try {
            // The unit is a TimeUnit by name, not a free string: the server calls
            // valueOf() and "ms" does not exist — the enum is MILLISECONDS. The 3s
            // limit only exists so a stuck command does not hold the queue.
            process.waitForTimeout(3_000L, java.util.concurrent.TimeUnit.MILLISECONDS.name());
        } catch (Throwable ignored) {
            // Timeout or wrong unit: the command may not have run, and the X takes
            // the app off the list anyway.
        }
        try {
            process.destroy();
        } catch (Throwable ignored) {
            // It already died on its own, which is the common case.
        }
    }

    private void requestPermissionOnce() {
        if (permissionRequested) {
            return;
        }
        permissionRequested = true;
        try {
            // requestPermission asks for a PID, not for the whole app: it is the
            // process that asks, and the process is this one. Passing -1 was
            // silently ignored by the server.
            Shizuku.requestPermission(Process.myPid());
        } catch (Throwable ignored) {
            // Without Shizuku there is nothing to ask for, and the screen keeps working.
        }
    }
}
