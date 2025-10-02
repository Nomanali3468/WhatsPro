package com.wizdom13.boostify.xposed.entry;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

import com.wizdom13.boostify.BuildConfig;
import com.wizdom13.boostify.util.PrefsCompat;

public final class SystemProcessEntry implements IXposedHookLoadPackage {
  @Override public void handleLoadPackage(LoadPackageParam lpparam) throws Throwable {
    if (!"android".equals(lpparam.packageName)) return; // system_server only
    XposedBridge.log("Boostify/SystemProcessEntry: loaded in " + lpparam.packageName);
    XSharedPreferences sysPrefs =
        new XSharedPreferences(BuildConfig.APPLICATION_ID, PrefsCompat.PREFS_NAME);
    sysPrefs.makeWorldReadable();
    new com.wizdom13.boostify.xposed.features.system.UpdateBlocker(
        lpparam.classLoader, sysPrefs
    ).doHook();
  }
}

