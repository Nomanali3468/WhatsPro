package com.wizdom13.boostify.xposed.core;

import android.app.Activity;
import android.app.Application;
import android.app.Instrumentation;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.wizdom13.boostify.App;
import com.wizdom13.boostify.BuildConfig;
import com.wizdom13.boostify.UpdateChecker;
import com.wizdom13.boostify.xposed.core.components.AlertDialogWpp;
import com.wizdom13.boostify.xposed.core.components.FMessageWpp;
import com.wizdom13.boostify.xposed.core.components.SharedPreferencesWrapper;
import com.wizdom13.boostify.xposed.core.devkit.Unobfuscator;
import com.wizdom13.boostify.xposed.core.devkit.UnobfuscatorCache;
import com.wizdom13.boostify.xposed.features.customization.BubbleColors;
import com.wizdom13.boostify.xposed.features.customization.CustomThemeV2;
import com.wizdom13.boostify.xposed.features.customization.CustomTime;
import com.wizdom13.boostify.xposed.features.customization.CustomToolbar;
import com.wizdom13.boostify.xposed.features.customization.CustomView;
import com.wizdom13.boostify.xposed.features.customization.FilterGroups;
import com.wizdom13.boostify.xposed.features.customization.HideSeenView;
import com.wizdom13.boostify.xposed.features.customization.HideTabs;
import com.wizdom13.boostify.xposed.features.customization.IGStatus;
import com.wizdom13.boostify.xposed.features.customization.SeparateGroup;
import com.wizdom13.boostify.xposed.features.customization.ShowOnline;
import com.wizdom13.boostify.xposed.features.general.AntiRevoke;
import com.wizdom13.boostify.xposed.features.general.CallType;
import com.wizdom13.boostify.xposed.features.general.ChatLimit;
import com.wizdom13.boostify.xposed.features.general.DeleteStatus;
import com.wizdom13.boostify.xposed.features.general.LiteMode;
import com.wizdom13.boostify.xposed.features.general.MenuStatus;
import com.wizdom13.boostify.xposed.features.general.NewChat;
import com.wizdom13.boostify.xposed.features.general.Others;
import com.wizdom13.boostify.xposed.features.general.PinnedLimit;
import com.wizdom13.boostify.xposed.features.general.SeenTick;
import com.wizdom13.boostify.xposed.features.general.ShareLimit;
import com.wizdom13.boostify.xposed.features.general.ShowEditMessage;
import com.wizdom13.boostify.xposed.features.general.Tasker;
import com.wizdom13.boostify.xposed.features.general.SendLater;
import com.wizdom13.boostify.xposed.features.media.DownloadProfile;
import com.wizdom13.boostify.xposed.features.media.DownloadViewOnce;
import com.wizdom13.boostify.xposed.features.media.MediaPreview;
import com.wizdom13.boostify.xposed.features.media.MediaQuality;
import com.wizdom13.boostify.xposed.features.media.StatusDownload;
import com.wizdom13.boostify.xposed.features.others.ActivityController;
import com.wizdom13.boostify.xposed.features.others.AudioTranscript;
import com.wizdom13.boostify.xposed.features.others.Channels;
import com.wizdom13.boostify.xposed.features.others.ChatFilters;
import com.wizdom13.boostify.xposed.features.others.CopyStatus;
import com.wizdom13.boostify.xposed.features.others.DebugFeature;
import com.wizdom13.boostify.xposed.features.others.GoogleTranslate;
import com.wizdom13.boostify.xposed.features.others.GroupAdmin;
import com.wizdom13.boostify.xposed.features.others.MenuHome;
import com.wizdom13.boostify.xposed.features.others.Stickers;
import com.wizdom13.boostify.xposed.features.others.TextStatusComposer;
import com.wizdom13.boostify.xposed.features.others.ToastViewer;
import com.wizdom13.boostify.xposed.features.others.LinkSafety;
import com.wizdom13.boostify.xposed.features.privacy.AntiWa;
import com.wizdom13.boostify.xposed.features.privacy.CallPrivacy;
import com.wizdom13.boostify.xposed.features.privacy.CustomPrivacy;
import com.wizdom13.boostify.xposed.features.privacy.DndMode;
import com.wizdom13.boostify.xposed.features.privacy.FreezeLastSeen;
import com.wizdom13.boostify.xposed.features.privacy.HideChat;
import com.wizdom13.boostify.xposed.features.privacy.HideReceipt;
import com.wizdom13.boostify.xposed.features.privacy.HideSeen;
import com.wizdom13.boostify.xposed.features.privacy.TagMessage;
import com.wizdom13.boostify.xposed.features.privacy.TypingPrivacy;
import com.wizdom13.boostify.xposed.features.privacy.ViewOnce;
import com.wizdom13.boostify.xposed.features.general.ChatTitleCapture;
import com.wizdom13.boostify.xposed.features.system.UpdateBlocker;
import com.wizdom13.boostify.xposed.spoofer.HookBL;
import com.wizdom13.boostify.xposed.utils.DesignUtils;
import com.wizdom13.boostify.xposed.utils.ReflectionUtils;
import com.wizdom13.boostify.xposed.utils.ResId;
import com.wizdom13.boostify.xposed.utils.Utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import lombok.Getter;
import lombok.Setter;

public class FeatureLoader {
    public static Application mApp;

    public final static String PACKAGE_WPP = "com.whatsapp";
    public final static String PACKAGE_BUSINESS = "com.whatsapp.w4b";
    public final static String MODEL_WPP = "com.wizdom13.boostify";
    public final static String MODEL_BUSINESS = "com.wizdom13.boostify.w4b";

    private static final ArrayList<ErrorItem> list = new ArrayList<>();
    private static List<String> supportedVersions;
    private static String currentVersion;

    public static void start(@NonNull ClassLoader loader, @NonNull XSharedPreferences pref, String sourceDir) {

        if (!Unobfuscator.initWithPath(sourceDir)) {
            XposedBridge.log("Can't init dexkit");
            return;
        }
        Feature.DEBUG = pref.getBoolean("enablelogs", true);
        Utils.xprefs = pref;

        XposedHelpers.findAndHookMethod(Instrumentation.class, "callApplicationOnCreate", Application.class, new XC_MethodHook() {
            @SuppressWarnings("deprecation")
            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                mApp = (Application) param.args[0];

                // Inject Booloader Spoofer
                if (pref.getBoolean("bootloader_spoofer", false)) {
                    HookBL.hook(loader, pref);
                    XposedBridge.log("Bootloader Spoofer is Injected");
                }

                PackageManager packageManager = mApp.getPackageManager();
                pref.registerOnSharedPreferenceChangeListener((sharedPreferences, s) -> pref.reload());
                PackageInfo packageInfo = packageManager.getPackageInfo(mApp.getPackageName(), 0);
                XposedBridge.log(packageInfo.versionName);
                currentVersion = packageInfo.versionName;
                String[] arr = mApp.getResources().getStringArray(
                        Objects.equals(mApp.getPackageName(), FeatureLoader.PACKAGE_WPP)
                                ? ResId.array.supported_versions_wpp
                                : ResId.array.supported_versions_business
                );
                // strip leading G/O/R (display only)
                for (int i = 0; i < arr.length; i++) {
                    String s = arr[i];
                    if (s != null && s.length() > 1) {
                        char c = Character.toUpperCase(s.charAt(0));
                        if (c == 'G' || c == 'O' || c == 'R') {
                            arr[i] = s.substring(1);
                        }
                    }
                }
                supportedVersions = java.util.Arrays.asList(arr);
                mApp.registerActivityLifecycleCallbacks(new WaCallback());
                registerReceivers();
                try {
                    var timemillis = System.currentTimeMillis();
                    boolean isSupported = supportedVersions.stream().anyMatch(s -> packageInfo.versionName.startsWith(s.replace(".xx", "")));
                    if (!isSupported) {
                        disableExpirationVersion(mApp.getClassLoader());
                        if (!pref.getBoolean("bypass_version_check", false)) {
                            String sb = "Unsupported version: " +
                                    packageInfo.versionName +
                                    "\n" +
                                    "Only the function of ignoring the expiration of the WhatsApp version has been applied!";
                            throw new Exception(sb);
                        }
                    }
                    SharedPreferencesWrapper.hookInit(mApp.getClassLoader());
                    UnobfuscatorCache.init(mApp);
                    WppCore.Initialize(loader, pref);
                    DesignUtils.setPrefs(pref);
                    initComponents(loader, pref);
                    plugins(loader, pref, packageInfo.versionName);
                    sendEnabledBroadcast(mApp);
//                    XposedHelpers.setStaticIntField(XposedHelpers.findClass("com.whatsapp.util.Log", loader), "level", 5);
                    var timemillis2 = System.currentTimeMillis() - timemillis;
                    XposedBridge.log("Loaded Hooks in " + timemillis2 + "ms");
                } catch (Throwable e) {
                    XposedBridge.log(e);
                    var error = new ErrorItem();
                    error.setPluginName("MainFeatures[Critical]");
                    error.setWhatsAppVersion(packageInfo.versionName);
                    error.setModuleVersion(BuildConfig.VERSION_NAME);
                    error.setMessage(e.getMessage());
                    error.setError(Arrays.toString(Arrays.stream(e.getStackTrace()).filter(s -> !s.getClassName().startsWith("android") && !s.getClassName().startsWith("com.android")).map(StackTraceElement::toString).toArray()));
                    list.add(error);
                }

            }
        });

        XposedHelpers.findAndHookMethod(WppCore.getHomeActivityClass(loader), "onCreate", Bundle.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                super.afterHookedMethod(param);
                if (!list.isEmpty()) {
                    var activity = (Activity) param.thisObject;
                    var msg = String.join("\n", list.stream().map(item -> item.getPluginName() + " - " + item.getMessage()).toArray(String[]::new));

                    new AlertDialogWpp(activity)
                            .setTitle(activity.getString(ResId.string.error_detected))
                            .setMessage(activity.getString(ResId.string.version_error) + msg + "\n\nCurrent Version: " + currentVersion + "\nSupported Versions:\n" + String.join("\n", supportedVersions))
                            .setPositiveButton(activity.getString(ResId.string.copy_to_clipboard), (dialog, which) -> {
                                var clipboard = (ClipboardManager) mApp.getSystemService(Context.CLIPBOARD_SERVICE);
                                ClipData clip = ClipData.newPlainText("text", String.join("\n", list.stream().map(ErrorItem::toString).toArray(String[]::new)));
                                clipboard.setPrimaryClip(clip);
                                Toast.makeText(mApp, ResId.string.copied_to_clipboard, Toast.LENGTH_SHORT).show();
                                dialog.dismiss();
                            })
                            .show();
                }
            }
        });
    }

    public static void disableExpirationVersion(ClassLoader classLoader) {
        var expirationClass = Unobfuscator.loadExpirationClass(classLoader);
        var method = ReflectionUtils.findMethodUsingFilter(expirationClass, m -> m.getReturnType().equals(Date.class));
        XposedBridge.hookMethod(method, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                var calendar = Calendar.getInstance();
                calendar.set(2099, 12, 31);
                param.setResult(calendar.getTime());
            }
        });
    }

    private static void initComponents(ClassLoader loader, XSharedPreferences pref) throws Exception {
        AlertDialogWpp.initDialog(loader);
        FMessageWpp.initialize(loader);
        Utils.init(loader);
        WppCore.addListenerActivity((activity, state) -> {

            if (state == WppCore.ActivityChangeState.ChangeType.RESUMED) {
                checkUpdate(activity);
            }

            // Check for Boostify Update
            //noinspection ConstantValue
            if (App.isOriginalPackage() && pref.getBoolean("update_check", true)) {
                if (activity.getClass().getSimpleName().equals("HomeActivity") && state == WppCore.ActivityChangeState.ChangeType.CREATED) {
                    CompletableFuture.runAsync(new UpdateChecker(activity));
                }
            }
        });
    }


    private static void checkUpdate(@NonNull Activity activity) {
        if (WppCore.getPrivBoolean("need_restart", false)) {
            WppCore.setPrivBoolean("need_restart", false);
            try {
                new AlertDialogWpp(activity).
                        setMessage(activity.getString(ResId.string.restart_wpp)).
                        setPositiveButton(activity.getString(ResId.string.yes), (dialog, which) -> {
                            if (!Utils.doRestart(activity))
                                Toast.makeText(activity, "Unable to rebooting activity", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton(activity.getString(ResId.string.no), null)
                        .show();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void registerReceivers() {
        // Reboot receiver
        BroadcastReceiver restartReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (context.getPackageName().equals(intent.getStringExtra("PKG"))) {
                    var appName = context.getPackageManager().getApplicationLabel(context.getApplicationInfo());
                    Toast.makeText(context, context.getString(ResId.string.rebooting) + " " + appName + "...", Toast.LENGTH_SHORT).show();
                    if (!Utils.doRestart(context))
                        Toast.makeText(context, "Unable to rebooting " + appName, Toast.LENGTH_SHORT).show();
                }
            }
        };
        ContextCompat.registerReceiver(mApp, restartReceiver, new IntentFilter(BuildConfig.APPLICATION_ID + ".WHATSAPP.RESTART"), ContextCompat.RECEIVER_EXPORTED);

        /// Wpp receiver
        BroadcastReceiver wppReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                sendEnabledBroadcast(context);
            }
        };
        ContextCompat.registerReceiver(mApp, wppReceiver, new IntentFilter(BuildConfig.APPLICATION_ID + ".CHECK_WPP"), ContextCompat.RECEIVER_EXPORTED);

        // Dialog receiver restart
        BroadcastReceiver restartManualReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                WppCore.setPrivBoolean("need_restart", true);
            }
        };
        ContextCompat.registerReceiver(mApp, restartManualReceiver, new IntentFilter(BuildConfig.APPLICATION_ID + ".MANUAL_RESTART"), ContextCompat.RECEIVER_EXPORTED);
    }

    private static void sendEnabledBroadcast(Context context) {
        try {
            Intent wppIntent = new Intent(BuildConfig.APPLICATION_ID + ".RECEIVER_WPP");
            wppIntent.putExtra("VERSION", context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName);
            wppIntent.putExtra("PKG", context.getPackageName());
            wppIntent.setPackage(BuildConfig.APPLICATION_ID);
            context.sendBroadcast(wppIntent);
        } catch (Exception ignored) {
        }
    }

    private static void plugins(@NonNull ClassLoader loader, @NonNull XSharedPreferences pref, @NonNull String versionWpp) throws Exception {

        var classes = new Class<?>[]{
                DebugFeature.class,
                MenuStatus.class,
                ShowEditMessage.class,
                AntiRevoke.class,
                CustomToolbar.class,
                CustomView.class,
                SeenTick.class,
                BubbleColors.class,
                CallPrivacy.class,
                ActivityController.class,
                CustomThemeV2.class,
                ChatLimit.class,
                SeparateGroup.class,
                ShowOnline.class,
                DndMode.class,
                FreezeLastSeen.class,
                TypingPrivacy.class,
                HideChat.class,
                HideReceipt.class,
                HideSeen.class,
                HideSeenView.class,
                TagMessage.class,
                HideTabs.class,
                IGStatus.class,
                LiteMode.class,
                MediaQuality.class,
                NewChat.class,
                Others.class,
                PinnedLimit.class,
                CustomTime.class,
                ShareLimit.class,
                StatusDownload.class,
                ViewOnce.class,
                CallType.class,
                MediaPreview.class,
                FilterGroups.class,
                Tasker.class,
                SendLater.class,
                ChatTitleCapture.class,
                DeleteStatus.class,
                DownloadViewOnce.class,
                Channels.class,
                DownloadProfile.class,
                ChatFilters.class,
                GroupAdmin.class,
                Stickers.class,
                CopyStatus.class,
                TextStatusComposer.class,
                ToastViewer.class,
                MenuHome.class,
                AntiWa.class,
                CustomPrivacy.class,
                AudioTranscript.class,
                GoogleTranslate.class,
                LinkSafety.class,
                UpdateBlocker.class
        };
        XposedBridge.log("Loading Plugins");
        var executorService = Executors.newWorkStealingPool(Math.min(Runtime.getRuntime().availableProcessors(), 4));
        var times = new ArrayList<String>();
        for (var classe : classes) {
            CompletableFuture.runAsync(() -> {
                var timemillis = System.currentTimeMillis();
                try {
                    var constructor = classe.getConstructor(ClassLoader.class, XSharedPreferences.class);
                    var plugin = (Feature) constructor.newInstance(loader, pref);
                    plugin.doHook();
                } catch (Throwable e) {
                    XposedBridge.log(e);
                    var error = new ErrorItem();
                    error.setPluginName(classe.getSimpleName());
                    error.setWhatsAppVersion(versionWpp);
                    error.setModuleVersion(BuildConfig.VERSION_NAME);
                    error.setMessage(e.getMessage());
                    error.setError(Arrays.toString(Arrays.stream(e.getStackTrace()).filter(s -> !s.getClassName().startsWith("android") && !s.getClassName().startsWith("com.android")).map(StackTraceElement::toString).toArray()));
                    list.add(error);
                }
                var timemillis2 = System.currentTimeMillis() - timemillis;
                times.add("* Loaded Plugin " + classe.getSimpleName() + " in " + timemillis2 + "ms");
            }, executorService);
        }
        executorService.shutdown();
        executorService.awaitTermination(15, TimeUnit.SECONDS);
        if (DebugFeature.DEBUG) {
            for (var time : times) {
                if (time != null)
                    XposedBridge.log(time);
            }
        }
    }

    @Getter
    @Setter
    private static class ErrorItem {
        private String pluginName;
        private String whatsAppVersion;
        private String error;
        private String moduleVersion;
        private String message;

        @NonNull
        @Override
        public String toString() {
            return "pluginName='" + getPluginName() + '\'' +
                    "\nmoduleVersion='" + getModuleVersion() + '\'' +
                    "\nwhatsAppVersion='" + getWhatsAppVersion() + '\'' +
                    "\nMessage=" + getMessage() +
                    "\nerror='" + getError() + '\'';
        }

    }
}
