package com.wizdom13.boostify.utils;

import android.content.Context;
import androidx.annotation.Nullable;

import com.wizdom13.boostify.shell.BusyBoxLocator;

/**
 * Compatibility shim: we no longer install our own BusyBox.
 * This class now only detects the BusyBox provided by KernelSU/Magisk.
 *
 * TODO: After confirming no callers rely on install/uninstall, delete this class.
 */
public final class BusyboxInstaller {

    private BusyboxInstaller() {}

    /** Returns absolute BusyBox path or null. */
    @Nullable
    public static String getInstalledPath() {
        return BusyBoxLocator.detect();
    }

    /** True if BusyBox is available via root PATH or known locations. */
    public static boolean isInstalled() {
        return getInstalledPath() != null;
    }

    /** Legacy API kept to avoid crashes. Now a no-op that reports the detected path (if any). */
    public static void install(Context ctx, @Nullable Listener listener) {
        String path = getInstalledPath();
        if (path != null) {
            if (listener != null) listener.onSuccess(path, /*installedNow=*/false);
        } else {
            if (listener != null) listener.onError("BusyBox not found via KernelSU/Magisk PATH.");
        }
    }

    /** Legacy API, no-op. */
    public static void uninstall(Context ctx, @Nullable Listener listener) {
        if (listener != null) listener.onSuccess(null, /*installedNow=*/false);
    }

    /** Optional: human-readable status text for settings screens. */
    public static String statusLine() {
        String path = getInstalledPath();
        return path == null ? "BusyBox: Not found" : ("BusyBox: " + path);
    }

    /** Minimal listener interface to keep call sites compiling. */
    public interface Listener {
        /** @param path detected BusyBox path (or null) */
        void onSuccess(@Nullable String path, boolean installedNow);
        void onError(String message);
    }
}
