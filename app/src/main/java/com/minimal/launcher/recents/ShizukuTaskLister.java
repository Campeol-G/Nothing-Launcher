package com.minimal.launcher.recents;

import android.os.ParcelFileDescriptor;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;

/** Reads the tasks through Shizuku's shell; null means "could not read". */
final class ShizukuTaskLister implements RecentAppsSource.TaskLister {

    private static final String COMMAND = "dumpsys activity recents";
    /** A large recents dumpsys is a few KB. The ceiling only exists to avoid leaking. */
    private static final int MAX_BYTES = 512 * 1024;

    @Override
    @Nullable
    public String readTasks() {
        IRemoteProcess process = null;
        try {
            if (!Shizuku.pingBinder() || !ShizukuTaskKiller.isPermissionGranted()) {
                return null;
            }
            IShizukuService service = IShizukuService.Stub.asInterface(Shizuku.getBinder());
            if (service == null) {
                return null;
            }
            process = service.newProcess(new String[]{"dumpsys", "activity", "recents"}, null, null);
            return drain(process);
        } catch (Throwable ignored) {
            // Dead binder, permission denied, ROM without `dumpsys`: expected
            // state.
            return null;
        } finally {
            closeQuietly(process);
        }
    }

    /** Reads the whole output and closes the descriptors. */
    @Nullable
    private static String drain(@NonNull IRemoteProcess process) {
        ParcelFileDescriptor stdout = null;
        try {
            stdout = process.getInputStream();
            if (stdout == null) {
                return null;
            }
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            try (InputStream in = new FileInputStream(stdout.getFileDescriptor())) {
                int read;
                while ((read = in.read(chunk)) > 0) {
                    buffer.write(chunk, 0, read);
                    if (buffer.size() > MAX_BYTES) {
                        break;
                    }
                }
            }
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            // Truncated or unreadable output: the parser returns empty and the
            // screen warns.
            return null;
        } finally {
            closeDescriptorQuietly(stdout);
        }
    }

    private static void closeDescriptorQuietly(@Nullable ParcelFileDescriptor descriptor) {
        if (descriptor == null) {
            return;
        }
        try {
            descriptor.close();
        } catch (Throwable ignored) {
            // Already closed, or dead binder. Not worth reacting.
        }
    }

    /** The command is short-lived: holding the process around is not worth it. */
    private static void closeQuietly(@Nullable IRemoteProcess process) {
        if (process == null) {
            return;
        }
        try {
            process.destroy();
        } catch (Throwable ignored) {
            // It already died on its own, which is the common case.
        }
    }
}
