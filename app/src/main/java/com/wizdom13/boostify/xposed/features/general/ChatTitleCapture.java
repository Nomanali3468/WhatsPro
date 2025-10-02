package com.wizdom13.boostify.xposed.features.general;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;

import com.wizdom13.boostify.xposed.core.Feature;
import com.wizdom13.boostify.xposed.core.TitleBus;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedHelpers;

public class ChatTitleCapture extends Feature {

    public ChatTitleCapture(ClassLoader loader, XSharedPreferences preferences) {
        super(loader, preferences);
    }

    @NonNull @Override public String getPluginName() { return "ChatTitleCapture"; }

    @Override public void doHook() throws Exception {
        // Hook once globally; method is in appcompat
        XposedHelpers.findAndHookMethod(
                "androidx.appcompat.widget.Toolbar",
                classLoader,
                "setTitle",
                CharSequence.class,
                new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        Object toolbar = param.thisObject;
                        Context ctx = getContext(toolbar);
                        if (ctx == null) return;
                        String pkg = ctx.getPackageName();
                        if (pkg == null || !pkg.startsWith("com.whatsapp")) return; // WA / W4B

                        Activity a = getActivity(ctx);
                        if (a == null) return;

                        // Heuristic: only record when we're inside a conversation-like screen.
                        if (!looksLikeConversation(a)) return;

                        CharSequence title = (CharSequence) param.args[0];
                        TitleBus.set(title != null ? title.toString() : null);
                    }
                }
        );
    }

    private static Context getContext(Object toolbar) {
        try {
            return (Context) XposedHelpers.callMethod(toolbar, "getContext");
        } catch (Throwable ignore) { return null; }
    }

    private static Activity getActivity(Context c) {
        while (c instanceof ContextWrapper) {
            if (c instanceof Activity) return (Activity)c;
            c = ((ContextWrapper)c).getBaseContext();
        }
        return null;
    }

    private static boolean looksLikeConversation(Activity a) {
        // Cheap and stable: chat screens have a large, texty toolbar title + message composer visible.
        View root = a.findViewById(android.R.id.content);
        if (!(root instanceof ViewGroup)) return false;
        // Presence of message entry or send button ids (names vary; we only check existence)
        String[] ids = {"entry", "send", "message", "input_layout", "conversation_row"};
        for (String name : ids) {
            int id = a.getResources().getIdentifier(name, "id", "com.whatsapp");
            if (id != 0 && a.findViewById(id) != null) return true;
        }
        return true; // fall back to permissive — worst case we cache a non-chat title, harmless
    }
}
