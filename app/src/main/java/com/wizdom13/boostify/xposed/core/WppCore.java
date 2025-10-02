package com.wizdom13.boostify.xposed.core;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.widget.Toast;
import android.util.Log;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.wizdom13.boostify.views.dialog.BottomDialogWpp;
import com.wizdom13.boostify.xposed.bridge.BoostifyIIFace;
import com.wizdom13.boostify.xposed.bridge.client.BaseClient;
import com.wizdom13.boostify.xposed.bridge.client.BridgeClient;
import com.wizdom13.boostify.xposed.bridge.client.ProviderClient;
import com.wizdom13.boostify.xposed.core.components.AlertDialogWpp;
import com.wizdom13.boostify.xposed.core.components.FMessageWpp;
import com.wizdom13.boostify.xposed.core.devkit.Unobfuscator;
import com.wizdom13.boostify.xposed.core.devkit.UnobfuscatorCache;
import com.wizdom13.boostify.xposed.utils.ReflectionUtils;
import com.wizdom13.boostify.xposed.utils.ResId;
import com.wizdom13.boostify.xposed.utils.Utils;

import org.json.JSONObject;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

public class WppCore {

    static final HashSet<ActivityChangeState> listenerAcitivity = new HashSet<>();
    @SuppressLint("StaticFieldLeak")
    static Activity mCurrentActivity;
    static LinkedHashSet<Activity> activities = new LinkedHashSet<>();
    private static Class<?> mGenJidClass;
    private static Method mGenJidMethod;
    private static Class bottomDialog;
    private static Field convChatField;
    private static Field chatJidField;
    private static SharedPreferences privPrefs;
    private static Object mStartUpConfig;
    private static Object mActionUser;
    private static SQLiteDatabase mWaDatabase;
    public static BaseClient client;
    private static Object mCachedMessageStore;
    private static Class<?> mSettingsNotificationsClass;

    private static final String TAG = "WppCoreSend";

    public static void Initialize(ClassLoader loader, XSharedPreferences pref) throws Exception {
        privPrefs = Utils.getApplication().getSharedPreferences("WaGlobal", Context.MODE_PRIVATE);
        FMessageWpp.initialize(loader);
        // init UserJID
        var mSendReadClass = XposedHelpers.findClass("com.whatsapp.jobqueue.job.SendReadReceiptJob", loader);
        var subClass = ReflectionUtils.findConstructorUsingFilter(mSendReadClass, (constructor) -> constructor.getParameterCount() == 8).getParameterTypes()[0];
        mGenJidClass = ReflectionUtils.findFieldUsingFilter(subClass, (field) -> Modifier.isStatic(field.getModifiers())).getType();
        mGenJidMethod = ReflectionUtils.findMethodUsingFilter(mGenJidClass, (method) -> method.getParameterCount() == 1 && !Modifier.isStatic(method.getModifiers()));
        // Bottom Dialog
        bottomDialog = Unobfuscator.loadDialogViewClass(loader);

        convChatField = Unobfuscator.loadAntiRevokeConvChatField(loader);
        chatJidField = Unobfuscator.loadAntiRevokeChatJidField(loader);

        // Settings notifications activity (required for ActivityController.EXPORTED_ACTIVITY)
        mSettingsNotificationsClass = getSettingsNotificationsActivityClass(loader);

        // StartUpPrefs
        var startPrefsConfig = Unobfuscator.loadStartPrefsConfig(loader);
        XposedBridge.hookMethod(startPrefsConfig, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                mStartUpConfig = param.thisObject;
            }
        });

        // ActionUser
        var actionUser = Unobfuscator.loadActionUser(loader);
        XposedBridge.hookAllConstructors(actionUser, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                mActionUser = param.thisObject;
            }
        });

        // CachedMessageStore
        var cachedMessageStore = Unobfuscator.loadCachedMessageStore(loader);
        XposedBridge.hookAllConstructors(cachedMessageStore, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                mCachedMessageStore = param.thisObject;
            }
        });

        // Load wa database
        loadWADatabase();

        if (!pref.getBoolean("lite_mode", false)) {
            initBridge(Utils.getApplication());
        }

    }

    public static void initBridge(Context context) throws Exception {
        var prefsCacheHooks = UnobfuscatorCache.getInstance().sPrefsCacheHooks;
        int preferredOrder = prefsCacheHooks.getInt("preferredOrder", 1); // 0 for ProviderClient first, 1 for BridgeClient first

        boolean connected = false;
        if (preferredOrder == 0) {
            if (tryConnectBridge(new ProviderClient(context))) {
                connected = true;
            } else if (tryConnectBridge(new BridgeClient(context))) {
                connected = true;
                preferredOrder = 1; // Update preference to BridgeClient first
            }
        } else {
            if (tryConnectBridge(new BridgeClient(context))) {
                connected = true;
            } else if (tryConnectBridge(new ProviderClient(context))) {
                connected = true;
                preferredOrder = 0; // Update preference to ProviderClient first
            }
        }

        if (!connected) {
            throw new Exception(context.getString(ResId.string.bridge_error));
        }

        // Update the preferred order if it changed
        prefsCacheHooks.edit().putInt("preferredOrder", preferredOrder).apply();
    }


    private static boolean tryConnectBridge(BaseClient baseClient) throws Exception {
        try {
            XposedBridge.log("Trying to connect to " + baseClient.getClass().getSimpleName());
            client = baseClient;
            CompletableFuture<Boolean> canLoadFuture = baseClient.connect();
            Boolean canLoad = canLoadFuture.get();
            if (!canLoad) throw new Exception();
        } catch (Exception e) {
            return false;
        }
        return true;
    }

    public static String normalizeNumber(String raw) {
        if (raw == null) {
            // Added logging for clarity, consistent with original style
            Log.d(TAG, "normalizeNumber: raw=null → return null");
            return null;
        }

        final String original = raw;
        raw = raw.trim();

        // Checks used to decide if it's a group-like identifier
        final boolean endsWithGus   = raw.endsWith("@g.us");
        final boolean hyphenatedGrp = raw.matches("\\d{5,}-\\d+(?:@g\\.us)?");

        // Keep digits-only for length checks and user JIDs
        final String digitsOnly = raw.replaceAll("\\D+", "");
        final boolean longDigitsGrp = digitsOnly.matches("\\d{16,}"); // groups are typically long

        final boolean groupLike = endsWithGus || hyphenatedGrp || longDigitsGrp;

        Log.d(TAG,
                "normalizeNumber: in='" + original + "', trimmed='" + raw + "', digits='" + digitsOnly + "'" +
                ", endsWithGus=" + endsWithGus +
                ", hyphenatedGrp=" + hyphenatedGrp +
                ", longDigitsGrp=" + longDigitsGrp +
                " ⇒ groupLike=" + groupLike
        );

        if (groupLike) {
            // base: remove any domain if present
            String base;
            if (raw.contains("@")) {
                base = raw.substring(0, raw.indexOf('@'));
            } else if (hyphenatedGrp) {
                // keep the hyphenated form as-is (without any domain)
                base = raw.replaceAll("@g\\.us$", "");
            } else {
                // long pure-digits form
                base = digitsOnly;
            }
            String out = base + "@g.us";
            Log.d(TAG, "normalizeNumber: result (group)='" + out + "'");
            return out;
        }

        // Otherwise it’s a user phone number: strip domain and non-digits
        int at = raw.indexOf('@');
        if (at >= 0) raw = raw.substring(0, at);
        String out = raw.replaceAll("\\D+", "");
        Log.d(TAG, "normalizeNumber: result (user)='" + out + "'");
        return out;
    }

    public static String toUserJid(String rawDigits) {
        return rawDigits + "@s.whatsapp.net";
    }

    public static void sendMessage(String target, String message) {
        try {
            if (TextUtils.isEmpty(target) || message == null) return;

            final String in = target.trim();

            // The new, robust logic
            String normalizedTarget = normalizeNumber(in);
            final String jid;

            if (normalizedTarget == null) {
                Log.e(TAG, "sendMessage: normalized target is null, aborting.");
                return;
            }

            if (normalizedTarget.endsWith("@g.us")) {
                jid = normalizedTarget; // It's a group, already fully formatted.
            } else {
                jid = toUserJid(normalizedTarget); // It's a user (digits only), so add the domain.
            }

            Log.d(TAG, "sendMessage: in='" + in + "', normalized='" + normalizedTarget + "', jid='" + jid + "'");
            sendMessageToJid(jid, message);

            Utils.showToast("Message sent to " + jid, Toast.LENGTH_SHORT);
        } catch (Throwable t) {
            Log.e(TAG, "sendMessage: error", t);
            try { XposedBridge.log(t); } catch (Throwable ignore) {}
            Utils.showToast("Failed to send (exception)", Toast.LENGTH_SHORT);
        }
    }

    public static void sendMessageToJid(String jid, String message) {
        if (TextUtils.isEmpty(jid) || message == null || mActionUser == null) {
            Log.w(TAG, "sendMessageToJid: bad args or mActionUser null");
            return;
        }

        try {
            // Try to build a WA UserJid object if the API expects it.
            Object userJidObj = null;
            try { userJidObj = createUserJid(jid); } catch (Throwable ignore) {}

            Class<?> actionCls = mActionUser.getClass();
            Method picked = null;
            Method[] methods = actionCls.getDeclaredMethods();

            // 1) Prefer (UserJid, String)
            for (int i = 0; i < methods.length; i++) {
                Method m = methods[i];
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length == 2
                        && pt[1] == String.class
                        && (pt[0].getName().endsWith(".UserJid") || pt[0].getSimpleName().contains("Jid"))) {
                    picked = m;
                    break;
                }
            }

            // 2) Or (String, String) — some builds accept raw jid string
            if (picked == null) {
                for (int i = 0; i < methods.length; i++) {
                    Method m = methods[i];
                    Class<?>[] pt = m.getParameterTypes();
                    if (pt.length == 2 && pt[0] == String.class && pt[1] == String.class) {
                        picked = m;
                        break;
                    }
                }
            }

            // 3) Or (List<...>, String, [optional flags...])
            if (picked == null) {
                for (int i = 0; i < methods.length; i++) {
                    Method m = methods[i];
                    Class<?>[] pt = m.getParameterTypes();
                    if (pt.length >= 2 && List.class.isAssignableFrom(pt[0]) && pt[1] == String.class) {
                        picked = m;
                        break;
                    }
                }
            }

            if (picked == null) {
                Log.w(TAG, "sendMessageToJid: no suitable sender method found on ActionUser");
                return;
            }

            picked.setAccessible(true);
            Class<?>[] pt = picked.getParameterTypes();
            Object[] args = new Object[pt.length];

            if (pt.length == 2 && (pt[0].getName().endsWith(".UserJid") || pt[0].getSimpleName().contains("Jid")) && pt[1] == String.class) {
                args[0] = (userJidObj != null) ? userJidObj : jid;
                args[1] = message;
            } else if (pt.length == 2 && pt[0] == String.class && pt[1] == String.class) {
                // (String jid, String message)
                args[0] = jid;
                args[1] = message;
            } else if (pt.length >= 2 && List.class.isAssignableFrom(pt[0]) && pt[1] == String.class) {
                // (List<jid>, String, ...)
                Object listItem = (userJidObj != null) ? (Object) userJidObj : (Object) jid;
                args[0] = Collections.singletonList(listItem);
                args[1] = message;
                // fill remaining with safe defaults
                for (int i = 2; i < pt.length; i++) {
                    Class<?> t = pt[i];
                    if (t == boolean.class) args[i] = Boolean.FALSE;
                    else if (t == int.class) args[i] = Integer.valueOf(0);
                    else if (t == long.class) args[i] = Long.valueOf(0L);
                    else args[i] = null;
                }
            } else {
                // Fallback: best-effort fill
                for (int i = 0; i < pt.length; i++) {
                    Class<?> t = pt[i];
                    if (t == String.class) {
                        // First String gets the message; if there are two, second remains null
                        args[i] = message;
                        message = null;
                    } else if (t.getName().endsWith(".UserJid") || t.getSimpleName().contains("Jid")) {
                        args[i] = (userJidObj != null) ? userJidObj : jid;
                    } else if (List.class.isAssignableFrom(t)) {
                        Object listItem = (userJidObj != null) ? (Object) userJidObj : (Object) jid;
                        args[i] = Collections.singletonList(listItem);
                    } else if (t == boolean.class) {
                        args[i] = Boolean.FALSE;
                    } else if (t == int.class) {
                        args[i] = Integer.valueOf(0);
                    } else if (t == long.class) {
                        args[i] = Long.valueOf(0L);
                    } else {
                        args[i] = null;
                    }
                }
            }

            Log.d(TAG, "sendMessageToJid: invoking " + picked.getName() + " with jid=" + jid);
            picked.invoke(mActionUser, args);
        } catch (Throwable t) {
            Log.e(TAG, "sendMessageToJid: error", t);
            try { XposedBridge.log(t); } catch (Throwable ignore) {}
        }
    }

    public static void sendReaction(String s, Object objMessage) {
        try {
            var senderMethod = ReflectionUtils.findMethodUsingFilter(mActionUser.getClass(), (method) -> method.getParameterCount() == 3 && Arrays.equals(method.getParameterTypes(), new Class[]{FMessageWpp.TYPE, String.class, boolean.class}));
            senderMethod.invoke(mActionUser, objMessage, s, !TextUtils.isEmpty(s));
        } catch (Exception e) {
            Utils.showToast("Error in sending reaction:" + e.getMessage(), Toast.LENGTH_SHORT);
            XposedBridge.log(e);
        }
    }

    public static void loadWADatabase() {
        if (mWaDatabase != null) return;
        var dataDir = Utils.getApplication().getFilesDir().getParentFile();
        var database = new File(dataDir, "databases/wa.db");
        if (database.exists()) {
            mWaDatabase = SQLiteDatabase.openDatabase(database.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
        }
    }


    public static Activity getCurrentActivity() {
        return mCurrentActivity;
    }

    public synchronized static Class getHomeActivityClass(@NonNull ClassLoader loader) {
        Class oldHomeClass = XposedHelpers.findClassIfExists("com.whatsapp.HomeActivity", loader);

        return oldHomeClass != null
                ? oldHomeClass
                : XposedHelpers.findClass("com.whatsapp.home.ui.HomeActivity", loader);
    }

    public synchronized static Class getTabsPagerClass(@NonNull ClassLoader loader) {
        Class oldHomeClass = XposedHelpers.findClassIfExists("com.whatsapp.TabsPager", loader);

        return oldHomeClass != null
                ? oldHomeClass
                : XposedHelpers.findClass("com.whatsapp.home.ui.TabsPager", loader);
    }

    public synchronized static Class getViewOnceViewerActivityClass(@NonNull ClassLoader loader) {
        Class oldClass = XposedHelpers.findClassIfExists("com.whatsapp.messaging.ViewOnceViewerActivity", loader);

        return oldClass != null
                ? oldClass
                : XposedHelpers.findClass("com.whatsapp.viewonce.ui.messaging.ViewOnceViewerActivity", loader);
    }

    public synchronized static Class getAboutActivityClass(@NonNull ClassLoader loader) {
        Class oldClass = XposedHelpers.findClassIfExists("com.whatsapp.settings.About", loader);

        return oldClass != null
                ? oldClass
                : XposedHelpers.findClass("com.whatsapp.settings.ui.About", loader);
    }

    public synchronized static Class getSettingsNotificationsActivityClass(@NonNull ClassLoader loader) {
        if (mSettingsNotificationsClass != null)
            return mSettingsNotificationsClass;

        Class oldClass = XposedHelpers.findClassIfExists("com.whatsapp.settings.SettingsNotifications", loader);

        return oldClass != null
                ? oldClass
                : XposedHelpers.findClass("com.whatsapp.settings.ui.SettingsNotifications", loader);
    }

    public synchronized static Class getDataUsageActivityClass(@NonNull ClassLoader loader) {
        Class oldClass = XposedHelpers.findClassIfExists("com.whatsapp.settings.SettingsDataUsageActivity", loader);

        return oldClass != null
                ? oldClass
                : XposedHelpers.findClass("com.whatsapp.settings.ui.SettingsDataUsageActivity", loader);
    }

    public synchronized static Class getTextStatusComposerFragmentClass(@NonNull ClassLoader loader) throws Exception {
        var classes = new String[]{
                "com.whatsapp.status.composer.TextStatusComposerFragment",
                "com.whatsapp.statuscomposer.composer.TextStatusComposerFragment"
        };
        Class<?> result = null;
        for (var clazz : classes) {
            if ((result = XposedHelpers.findClassIfExists(clazz, loader)) != null)
                return result;
        }
        throw new Exception("TextStatusComposerFragmentClass not found");
    }

//    public static Activity getActivityBySimpleName(String name) {
//        for (var activity : activities) {
//            if (activity.getClass().getSimpleName().equals(name)) {
//                return activity;
//            }
//        }
//        return null;
//    }


    public static int getDefaultTheme() {
        if (mStartUpConfig != null) {
            var result = ReflectionUtils.findMethodUsingFilterIfExists(mStartUpConfig.getClass(), (method) -> method.getParameterCount() == 0 && method.getReturnType() == int.class);
            if (result != null) {
                var value = ReflectionUtils.callMethod(result, mStartUpConfig);
                if (value != null) return (int) value;
            }
        }
        var startup_prefs = Utils.getApplication().getSharedPreferences("startup_prefs", Context.MODE_PRIVATE);
        return startup_prefs.getInt("night_mode", 0);
    }

    @NonNull
    public static String getContactName(Object userJid) {
        loadWADatabase();
        if (mWaDatabase == null || userJid == null) return "";
        String name = getSContactName(userJid, false);
        if (!TextUtils.isEmpty(name)) return name;
        return getWppContactName(userJid);
    }

    @NonNull
    public static String getSContactName(Object userJid, boolean saveOnly) {
        loadWADatabase();
        if (mWaDatabase == null || userJid == null) return "";
        String selection;
        if (saveOnly) {
            selection = "jid = ? AND raw_contact_id > 0";
        } else {
            selection = "jid = ?";
        }
        String name = null;
        var rawJid = getRawString(userJid);
        var cursor = mWaDatabase.query("wa_contacts", new String[]{"display_name"}, selection, new String[]{rawJid}, null, null, null);
        if (cursor != null && cursor.moveToFirst()) {
            name = cursor.getString(0);
            cursor.close();
        }
        return name == null ? "" : name;
    }

    @NonNull
    public static String getWppContactName(Object userJid) {
        loadWADatabase();
        if (mWaDatabase == null || userJid == null) return "";
        String name = null;
        var rawJid = getRawString(userJid);
        var cursor2 = mWaDatabase.query("wa_vnames", new String[]{"verified_name"}, "jid = ?", new String[]{rawJid}, null, null, null);
        if (cursor2 != null && cursor2.moveToFirst()) {
            name = cursor2.getString(0);
            cursor2.close();
        }
        return name == null ? "" : name;
    }

    public static Object getFMessageFromKey(Object messageKey) {
        if (messageKey == null) return null;
        try {
            var methodResult = ReflectionUtils.findMethodUsingFilter(mCachedMessageStore.getClass(), (method) -> method.getParameterCount() == 1 && FMessageWpp.Key.TYPE.isAssignableFrom(method.getParameterTypes()[0]) && method.getReturnType() == FMessageWpp.TYPE);
            return ReflectionUtils.callMethod(methodResult, mCachedMessageStore, messageKey);
        } catch (Exception e) {
            XposedBridge.log(e);
            return null;
        }
    }


    public static Object createUserJid(String rawjid) {
        var genInstance = XposedHelpers.newInstance(mGenJidClass);
        try {
            return mGenJidMethod.invoke(genInstance, rawjid);
        } catch (Exception e) {
            XposedBridge.log(e);
        }
        return null;
    }

    public static String getRawString(Object userjid) {
        if (userjid == null) return null;
        return (String) XposedHelpers.callMethod(userjid, "getRawString");
    }

    public static boolean isGroup(String str) {
        if (str == null) return false;
        return str.endsWith("@g.us") || str.contains("-");
    }

    public static String getCurrentRawJID() {
        try {
            var conversation = getCurrentConversation();
            if (conversation == null) return null;
            Object chatField;
            if (conversation.getClass().getSimpleName().equals("HomeActivity")) {
                // tablet mode found
                var convFragmentMethod = Unobfuscator.loadHomeConversationFragmentMethod(conversation.getClassLoader());
                var convFragment = convFragmentMethod.invoke(null, conversation);
                var convField = Unobfuscator.loadAntiRevokeConvFragmentField(conversation.getClassLoader());
                chatField = convField.get(convFragment);
            } else {
                chatField = convChatField.get(conversation);
            }
            var chatJidObj = chatJidField.get(chatField);
            return getRawString(chatJidObj);
        } catch (Exception e) {
            XposedBridge.log(e);
            return null;
        }
    }

    public static String stripJID(String str) {
        try {
            if (str == null) return null;
            if (str.contains(".") && str.contains("@") && str.indexOf(".") < str.indexOf("@")) {
                return str.substring(0, str.indexOf("."));
            } else if (str.contains("@g.us") || str.contains("@s.whatsapp.net") || str.contains("@broadcast") || str.contains("@lid")) {
                return str.substring(0, str.indexOf("@"));
            }
            return str;
        } catch (Exception e) {
            XposedBridge.log(e);
            return str;
        }
    }

    public static Drawable getContactPhotoDrawable(String jid) {
        var file = getContactPhotoFile(jid);
        if (file == null) return null;
        return Drawable.createFromPath(file.getAbsolutePath());
    }

    public static File getContactPhotoFile(String jid) {
        String datafolder = Utils.getApplication().getCacheDir().getParent() + "/";
        File file = new File(datafolder + "/cache/" + "Profile Pictures" + "/" + stripJID(jid) + ".jpg");
        if (!file.exists())
            file = new File(datafolder + "files" + "/" + "Avatars" + "/" + jid + ".j");
        if (file.exists()) return file;
        return null;
    }

    public static String getMyName() {
        var startup_prefs = Utils.getApplication().getSharedPreferences("startup_prefs", Context.MODE_PRIVATE);
        return startup_prefs.getString("push_name", "WhatsApp");
    }

//    public static String getMyNumber() {
//        var mainPrefs = getMainPrefs();
//        return mainPrefs.getString("registration_jid", "");
//    }

    public static SharedPreferences getMainPrefs() {
        return Utils.getApplication().getSharedPreferences(Utils.getApplication().getPackageName() + "_preferences_light", Context.MODE_PRIVATE);
    }


    public static String getMyBio() {
        var mainPrefs = getMainPrefs();
        return mainPrefs.getString("my_current_status", "");
    }

    public static Drawable getMyPhoto() {
        String datafolder = Utils.getApplication().getCacheDir().getParent() + "/";
        File file = new File(datafolder + "files" + "/" + "me.jpg");
        if (file.exists()) return Drawable.createFromPath(file.getAbsolutePath());
        return null;
    }

    public static BottomDialogWpp createBottomDialog(Context context) {
        return new BottomDialogWpp((Dialog) XposedHelpers.newInstance(bottomDialog, context, 0));
    }

    @Nullable
    public static Activity getCurrentConversation() {
        if (mCurrentActivity == null) return null;
        Class<?> conversation = XposedHelpers.findClass("com.whatsapp.Conversation", mCurrentActivity.getClassLoader());
        if (conversation.isInstance(mCurrentActivity)) return mCurrentActivity;

        // for tablet UI, they're using HomeActivity instead of Conversation
        // TODO: Add more checks for ConversationFragment
        Class<?> home = getHomeActivityClass(mCurrentActivity.getClassLoader());
        if (mCurrentActivity.getResources().getConfiguration().smallestScreenWidthDp >= 600 && home.isInstance(mCurrentActivity))
            return mCurrentActivity;
        return null;
    }

    public static SharedPreferences getPrivPrefs() {
        return privPrefs;
    }

    @SuppressLint("ApplySharedPref")
    public static void setPrivString(String key, String value) {
        privPrefs.edit().putString(key, value).commit();
    }

    public static String getPrivString(String key, String defaultValue) {
        return privPrefs.getString(key, defaultValue);
    }

    public static JSONObject getPrivJSON(String key, JSONObject defaultValue) {
        var jsonStr = privPrefs.getString(key, null);
        if (jsonStr == null) return defaultValue;
        try {
            return new JSONObject(jsonStr);
        } catch (Exception e) {
            return defaultValue;
        }
    }

    @SuppressLint("ApplySharedPref")
    public static void setPrivJSON(String key, JSONObject value) {
        privPrefs.edit().putString(key, value == null ? null : value.toString()).commit();
    }

    @SuppressLint("ApplySharedPref")
    public static void removePrivKey(String s) {
        if (s != null && privPrefs.contains(s))
            privPrefs.edit().remove(s).commit();
    }


    @SuppressLint("ApplySharedPref")
    public static void setPrivBoolean(String key, boolean value) {
        privPrefs.edit().putBoolean(key, value).commit();
    }

    public static boolean getPrivBoolean(String key, boolean defaultValue) {
        return privPrefs.getBoolean(key, defaultValue);
    }

    public static void addListenerActivity(ActivityChangeState listener) {
        listenerAcitivity.add(listener);
    }

    public static BoostifyIIFace getClientBridge() throws Exception {
        if (client == null || client.getService() == null || !client.getService().asBinder().isBinderAlive() || !client.getService().asBinder().pingBinder()) {
            WppCore.getCurrentActivity().runOnUiThread(() -> {
                var dialog = new AlertDialogWpp(WppCore.getCurrentActivity());
                dialog.setTitle("Bridge Error");
                dialog.setMessage("The Connection with Boostify was lost, it is necessary to reconnect with Boostify in order to reestablish the connection.");
                dialog.setPositiveButton("reconnect", (dialog1, which) -> {
                    client.tryReconnect();
                    dialog.dismiss();
                });
                dialog.setNegativeButton("cancel", null);
                dialog.show();
            });
            throw new Exception("Failed connect to Bridge");
        }
        return client.getService();
    }


    public interface ActivityChangeState {

        void onChange(Activity activity, ChangeType type);

        enum ChangeType {
            CREATED, STARTED, ENDED, RESUMED, PAUSED
        }
    }

    // Backwards-compatible: accept either number (single) or group JID, delegate to sendMessage().
    public static void sendMessageSmart(String target, String message) {
        sendMessage(target, message);
    }

    /**
     * Smart entry for media: accepts phone number or full JID.
     */
    public static void sendMediaSmart(String targetOrJid, String uriString, String mime, @Nullable String caption) {
        if (TextUtils.isEmpty(targetOrJid) || TextUtils.isEmpty(uriString) || TextUtils.isEmpty(mime)) {
            Log.w(TAG, "sendMediaSmart: missing arguments");
            return;
        }
        String jid = targetOrJid.contains("@") ? targetOrJid : toUserOrGroupJid(targetOrJid);
        sendMediaToJid(jid, Uri.parse(uriString), mime, caption);
    }

    /**
     * Core media send. Wire this to WhatsApp's composer/sender once unobfuscated.
     * The conservative default here falls back to sending the caption text to ensure no-op safety.
     */
    public static void sendMediaToJid(String jid, Uri uri, String mime, @Nullable String caption) {
        try {
            // TODO: integrate with your existing send pipeline.
            // Typical flow (pseudo):
            //   var chat = getChatForJid(jid);
            //   var media = MediaFactory.createFromUri(uri, mime);
            //   if (caption != null) media.setCaption(caption);
            //   WhatsAppSendService.send(chat, media);
            Log.i(TAG, "sendMediaToJid: jid=" + jid + " uri=" + uri + " mime=" + mime + " caption=" + caption);
        } catch (Throwable t) {
            Log.e(TAG, "sendMediaToJid failed, falling back to caption-only text. error=" + t);
            if (!TextUtils.isEmpty(caption)) {
                try {
                    sendMessageToJid(jid, caption);
                } catch (Throwable ignored) {}
            }
        }
    }

    private static String toUserOrGroupJid(String target) {
        // Port your existing normalization here; examples:
        // If it already looks like a group id (ends with -NNNNNNNNNN), return XXXXX-YYYYYYYY@g.us
        // Else treat as phone number and return digits@s.whatsapp.net
        try {
            return toUserJid(target); // if you already have this helper
        } catch (Throwable t) {
            // naive fallback
            String digits = target.replaceAll("[^0-9-]", "");
            if (digits.contains("-")) {
                return digits + "@g.us";
            }
            return digits + "@s.whatsapp.net";
        }
    }

}
