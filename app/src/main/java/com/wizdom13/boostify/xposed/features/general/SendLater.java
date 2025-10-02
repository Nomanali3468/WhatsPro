package com.wizdom13.boostify.xposed.features.general;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.text.TextUtils;
import android.view.View;
import com.wizdom13.boostify.ui.sendlater.SendLaterRecurrenceUi;
import com.wizdom13.boostify.R;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.Toast;
import android.app.DatePickerDialog;
import android.widget.DatePicker;
import android.app.AlertDialog;
import android.view.inputmethod.InputMethodManager;
import android.content.ContextWrapper;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.wizdom13.boostify.common.IntentActions;
import com.wizdom13.boostify.xposed.core.Feature;
import com.wizdom13.boostify.xposed.core.TitleBus;
import com.wizdom13.boostify.BuildConfig;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Locale;
import android.util.Log;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

import com.wizdom13.boostify.xposed.core.WppCore;
import com.wizdom13.boostify.R;
import com.wizdom13.boostify.ui.sendlater.SendLaterRecurrenceUi;

public class SendLater extends Feature {

    private static final String TAG = "SendLaterNorm";

    private static final String MODULE_PKG   = BuildConfig.APPLICATION_ID;
    private static final String PREFS_FILE   = MODULE_PKG + "_preferences";
    private static final String KEY_ENABLED  = "pref_enable_send_later";

    private static volatile XSharedPreferences sPrefs;
    private static long sLastReload = 0L;    

    public SendLater(ClassLoader loader, XSharedPreferences preferences) {
        super(loader, preferences);
    }

    @NonNull @Override public String getPluginName() { return "Send Later"; }

    @Override public void doHook() throws Exception {
        // Hook Activity.onResume for all activities; narrow to WhatsApp/Business by package prefix.
        XposedHelpers.findAndHookMethod(
                Activity.class, "onResume",
                new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        Activity a = (Activity) param.thisObject;
                        String pkg = a.getPackageName();
                        if (!pkg.startsWith("com.whatsapp")) return; // WA & W4B both start with com.whatsapp
                        tryAttachLongClick(a);
                    }
                });
    }

    private static boolean isEnabled() {
        if (sPrefs == null) {
            sPrefs = new XSharedPreferences(MODULE_PKG, PREFS_FILE);
            // Ensure the XML is world-readable on the app side (see section 2 below).
            sPrefs.makeWorldReadable();
        }
        // cheap throttle to avoid I/O storms if this is called a lot
        long now = System.currentTimeMillis();
        if (now - sLastReload > 1500) {
            sPrefs.reload();
            sLastReload = now;
        }
        return sPrefs.getBoolean(KEY_ENABLED, false);
    }

    private void tryAttachLongClick(Activity activity) {
                // Gate at attach time
        if (!isEnabled()) {
            Log.d(TAG, "Send Later disabled — skip attaching long-click");
            return;
        }

        View root = activity.getWindow() != null ? activity.getWindow().getDecorView() : null;
        if (root == null) return;

        // Heuristic: find a "send" button by id name or contentDescription.
        View send = findByIdName(root, activity, "send", "send_button", "menuitem_send", "voice_note_btn", "compose_send");
        if (send == null) send = findFirstSendLike(root);

        if (send == null) return;
        // Avoid stacking listeners
        send.setOnLongClickListener(v -> {
            if (!isEnabled()) {
                Log.d(TAG, "Send Later toggled OFF — ignoring long-click");
                return false; // let the original behavior proceed
            }
            EditText input = findFirstEditText(root);
            if (input == null) {
                Toast.makeText(activity, "No input field found", Toast.LENGTH_SHORT).show();
                return true;
            }
            String text = String.valueOf(input.getText());
            if (TextUtils.isEmpty(text.trim())) {
                Toast.makeText(activity, "Type a message first", Toast.LENGTH_SHORT).show();
                return true;
            }
            String jid = resolveCurrentJid(activity);
            if (jid == null) {
                Toast.makeText(activity, "Could not resolve JID", Toast.LENGTH_SHORT).show();
                return true;
            }
            showDateTimePicker(activity, jid, text, input);
            return true; // consume long-press
        });
    }

    // --- UI helpers ---

    private void showDateTimePicker(Activity a, String jid, String message, @Nullable EditText inputToClear) {
        final Calendar now = Calendar.getInstance();
        DatePickerDialog dp = new DatePickerDialog(
                a,
                (view, y, m, d) -> {
                    // Time row (existing)
                    LinearLayout layout = new LinearLayout(a);
                    layout.setOrientation(LinearLayout.HORIZONTAL);
                    int pad = (int) (a.getResources().getDisplayMetrics().density * 12);
                    layout.setPadding(pad, pad, pad, pad);

                    NumberPicker h  = buildPicker(a, 0, 23);
                    NumberPicker mi = buildPicker(a, 0, 59);
                    NumberPicker s  = buildPicker(a, 0, 59);

                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    h.setLayoutParams(lp);
                    mi.setLayoutParams(lp);
                    s.setLayoutParams(lp);
                    h.setWrapSelectorWheel(true);
                    mi.setWrapSelectorWheel(true);
                    s.setWrapSelectorWheel(true);

                    // Prefill with current time so you don’t get 00:00:00 accidentally
                    Calendar nowLocal = Calendar.getInstance();
                    h.setValue(nowLocal.get(Calendar.HOUR_OF_DAY));
                    mi.setValue(nowLocal.get(Calendar.MINUTE));
                    s.setValue(0);

                    // Make sure the pickers are actually added to the row
                    layout.addView(h);
                    layout.addView(mi);
                    layout.addView(s);

                    // NEW: outer container + recurrence UI (inflate from MODULE context!)
                    LinearLayout container = new LinearLayout(a);
                    container.setOrientation(LinearLayout.VERTICAL);
                    container.setPadding(pad, pad, pad, pad);

                    Context modCtx = getModuleContext(a);
                    View recView = LayoutInflater.from(modCtx)
                            .inflate(R.layout.dialog_send_later_recurrence, null, false);
                    SendLaterRecurrenceUi.init(recView, a);

                    container.addView(layout);
                    container.addView(recView);

                    new AlertDialog.Builder(a)
                            .setView(container)
                            .setPositiveButton("Schedule", (dBtn, wBtn) -> {
                                try {
                                    Calendar when = Calendar.getInstance();
                                    when.set(Calendar.YEAR, y);
                                    when.set(Calendar.MONTH, m);
                                    when.set(Calendar.DAY_OF_MONTH, d);
                                    when.set(Calendar.HOUR_OF_DAY, h.getValue());
                                    when.set(Calendar.MINUTE, mi.getValue());
                                    when.set(Calendar.SECOND, s.getValue());
                                    when.set(Calendar.MILLISECOND, 0);

                                    long at = when.getTimeInMillis();
                                    if (at <= System.currentTimeMillis()) {
                                        Toast.makeText(a, "Please pick a time in the future.", Toast.LENGTH_LONG).show();
                                        return; // do NOT schedule
                                    }

                                    int reqCode = (int) (System.currentTimeMillis() & 0x7FFFFFFF);
                                    // Pass recView so we can append recurrence extras
                                    registerWithApp(a, WppCore.normalizeNumber(jid), message, at, reqCode, recView);

                                    // Clear draft + hide keyboard (if requested)
                                    try {
                                        if (inputToClear != null) {
                                            inputToClear.setText("");
                                            InputMethodManager imm = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
                                            if (imm != null) imm.hideSoftInputFromWindow(inputToClear.getWindowToken(), 0);
                                        }
                                    } catch (Throwable ignored) {}

                                    // Feedback toast (you can keep your localized format)
                                    java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault());
                                    Toast.makeText(a, "Scheduled for " + fmt.format(when.getTime()), Toast.LENGTH_SHORT).show();
                                } catch (Throwable crash) {
                                    Toast.makeText(a, "Failed to schedule: " + crash, Toast.LENGTH_LONG).show();
                                }
                            })
                            .setNegativeButton(android.R.string.cancel, null)
                            .show();
                },
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH),
                now.get(Calendar.DAY_OF_MONTH)
        );
        // Disallow picking a past calendar day
        dp.getDatePicker().setMinDate(System.currentTimeMillis());
        dp.show();
    }

    private int scheduleBroadcast(Context ctx, String jid, String message, long atMillis) {
        Intent intent = new Intent(IntentActions.ACTION_MESSAGE_SENT);
        intent.putExtra("number", jid);
        intent.putExtra("message", message);
        String pkg = BuildConfig.APPLICATION_ID;    //String pkg = detectBoostifyPackage(ctx);
        if (pkg != null) intent.setPackage(pkg);


        int reqCode = (int) (System.currentTimeMillis() & 0x7FFFFFFF);
        PendingIntent pi = PendingIntent.getBroadcast(
            ctx, reqCode, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi);
            else am.setExact(AlarmManager.RTC_WAKEUP, atMillis, pi);
        }
        return reqCode;
    }

    private void registerWithApp(Context ctx, String jid, String message, long atMillis, int reqCode, @Nullable View recurrenceView) {
        String number = WppCore.normalizeNumber(jid);

        // 1) Try the Xposed-captured title first
        String display = TitleBus.get();
        if (display != null) display = display.trim();

        // 2) Fallback: sniff the chat toolbar title from the current Activity
        if (TextUtils.isEmpty(display)) {
            Activity a = getActivityFrom(ctx);
            display = sniffConversationTitle(a);
            if (display != null) display = display.trim();
        }

        // Build the register intent for our app
        Intent i = new Intent(IntentActions.ACTION_SENDLATER_REGISTER)
                .putExtra("id", reqCode)
                // Your legacy keys
                .putExtra("number", number)
                .putExtra("at", atMillis)
                .putExtra("message", message)
                // Aliases your receiver expects (compat)
                .putExtra("jid", number)
                .putExtra("when", atMillis);

        if (!TextUtils.isEmpty(display)) {
            i.putExtra("display_name", display);
            i.putExtra("displayName", display); // alias for receiver
        }

        // Append recurrence extras from the recurrence UI
        if (recurrenceView != null) {
            try {
                SendLaterRecurrenceUi.writeExtras(recurrenceView, i);
            } catch (Throwable ignored) {}
        }

        // target our module package and broadcast
        String pkg = BuildConfig.APPLICATION_ID;  // or detectBoostifyPackage(ctx) if you use that
        if (pkg != null) i.setPackage(pkg);
        ctx.sendBroadcast(i);
    }

    private static Activity getActivityFrom(Context c) {
        while (c instanceof ContextWrapper) {
            if (c instanceof Activity) return (Activity) c;
            c = ((ContextWrapper) c).getBaseContext();
        }
        return null;
    }

    private static String sniffConversationTitle(Activity a) {
        if (a == null) return null;

        // Try a few stable id names first (WhatsApp/WA Business)
        String[] ids = { "conversation_contact_name", "toolbar_title", "action_bar_title" };
        for (String name : ids) {
            int id = a.getResources().getIdentifier(name, "id", "com.whatsapp");
            if (id == 0) id = a.getResources().getIdentifier(name, "id", "com.whatsapp.w4b");
            if (id != 0) {
                View v = a.findViewById(id);
                if (v instanceof TextView) {
                    CharSequence t = ((TextView) v).getText();
                    if (t != null && t.length() > 0) return t.toString();
                }
            }
        }

        // Fallback: walk the view tree and pick the most title-ish visible TextView
        View root = a.findViewById(android.R.id.content);
        TextView best = findBestTextView(root);
        return (best != null && best.getText() != null) ? best.getText().toString() : null;
    }

    private static TextView findBestTextView(View v) {
        TextView best = null;
        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            if (tv.getVisibility() == View.VISIBLE) best = tv;
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView cand = findBestTextView(g.getChildAt(i));
                if (cand != null) {
                    if (best == null || (textLen(cand) > textLen(best))) best = cand;
                }
            }
        }
        return best;
    }

    private static int textLen(TextView tv) {
        CharSequence t = tv.getText();
        return (t == null) ? 0 : t.length();
    }

    private NumberPicker buildPicker(Context c, int min, int max) {
        NumberPicker np = new NumberPicker(c);
        np.setMinValue(min);
        np.setMaxValue(max);
        np.setWrapSelectorWheel(true);
        return np;
    }

//    private String detectBoostifyPackage(Context ctx) {
//        // Prefer business flavor if that’s the one installed beside WhatsApp Business; otherwise base package
//        String[] candidates = new String[] {
//                "com.wizdom13.boostify.w4b",
//                "com.wizdom13.boostify"
//        };
//        PackageManager pm = ctx.getPackageManager();
//        for (String p : candidates) {
//            try { pm.getPackageInfo(p, 0); return p; } catch (Exception ignored) {}
//        }
//        return null; // fallback: implicit broadcast
//    }

    // --- View discovery helpers ---

    private View findByIdName(View root, Context c, String... names) {
        for (String n : names) {
            int id = c.getResources().getIdentifier(n, "id", c.getPackageName());
            if (id == 0) continue;
            View v = root.findViewById(id);
            if (v != null) return v;
        }
        // Also try WA package resource namespace
        for (String waPkg : new String[]{"com.whatsapp", "com.whatsapp.w4b"}) {
            for (String n : names) {
                int id = c.getResources().getIdentifier(n, "id", waPkg);
                if (id == 0) continue;
                View v = root.findViewById(id);
                if (v != null) return v;
            }
        }
        return null;
    }

    private View findFirstSendLike(View root) {
        if (root == null) return null;
        if (root.isClickable() && root.getContentDescription() != null) {
            String cd = root.getContentDescription().toString().toLowerCase(Locale.ROOT);
            if (cd.contains("send")) return root; // crude but works across many builds/locales if untranslated
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View v = findFirstSendLike(vg.getChildAt(i));
                if (v != null) return v;
            }
        }
        return null;
    }

    private EditText findFirstEditText(View root) {
        if (root instanceof EditText && root.isShown()) return (EditText) root;
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                EditText e = findFirstEditText(vg.getChildAt(i));
                if (e != null) return e;
            }
        }
        return null;
    }

    private static Context getModuleContext(Context host) {
        try {
            return host.createPackageContext(
                BuildConfig.APPLICATION_ID,
                Context.CONTEXT_IGNORE_SECURITY | Context.CONTEXT_INCLUDE_CODE
            );
        } catch (Throwable t) {
            return host; // graceful fallback so we never crash
        }
    }

    // --- JID resolution ---

    private String resolveCurrentJid(Activity a) {
        // 1) Try common intent extras used by conversation activities
        String[] keys = {"jid", "JID", "chatJid", "conversation_jid", "rawJid"};
        for (String k : keys) {
            try {
                String v = a.getIntent().getStringExtra(k);
                if (!TextUtils.isEmpty(v)) return v;
            } catch (Throwable ignored) {}
        }
        // 2) Try reflection on fields that look like a Jid object (endsWith "Jid") and call getRawString()/toString()
        try {
            Object candidate = null;
            Class<?> cls = a.getClass();
            while (cls != null && !cls.equals(Object.class)) {
                for (java.lang.reflect.Field f : cls.getDeclaredFields()) {
                    f.setAccessible(true);
                    Object v = f.get(a);
                    if (v == null) continue;
                    String name = v.getClass().getName();
                    if (name.endsWith("Jid")) { candidate = v; break; }
                }
                if (candidate != null) break;
                cls = cls.getSuperclass();
            }
            if (candidate != null) {
                try {
                    Object raw = XposedHelpers.callMethod(candidate, "getRawString");
                    if (raw != null) return String.valueOf(raw);
                } catch (Throwable ignored2) {}
                return candidate.toString();
            }
        } catch (Throwable ignored) {}
        return null;
    }
}
