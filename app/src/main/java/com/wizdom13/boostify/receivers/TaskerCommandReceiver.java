package com.wizdom13.boostify.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;
import android.util.Log;

import com.wizdom13.boostify.BuildConfig;
import com.wizdom13.boostify.common.IntentActions;

// NOTE: This app-side receiver is optional. It forwards to WppCore if available at runtime.
// If Xposed is not active, it can no-op or queue work as you prefer.
public class TaskerCommandReceiver extends BroadcastReceiver {
    private static final String TAG = "TaskerCmdReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        final String action = intent.getAction();
        if (!IntentActions.ACTION_MESSAGE_SENT.equals(action)) return;

        String jid = intent.getStringExtra(IntentActions.EXTRA_JID);
        String number = intent.getStringExtra(IntentActions.EXTRA_NUMBER);
        String message = intent.getStringExtra(IntentActions.EXTRA_MESSAGE);

        String uriS = intent.getStringExtra(IntentActions.EXTRA_URI);
        String mime = intent.getStringExtra(IntentActions.EXTRA_MIME);
        String caption = intent.getStringExtra(IntentActions.EXTRA_CAPTION);

        String target = !TextUtils.isEmpty(jid) ? jid : number;
        if (TextUtils.isEmpty(target)) {
            Log.w(TAG, "No target (jid/number) supplied");
            return;
        }

        try {
            Class<?> core = Class.forName(BuildConfig.APPLICATION_ID + ".xposed.core.WppCore");
            if (!TextUtils.isEmpty(uriS) && !TextUtils.isEmpty(mime)) {
                core.getMethod("sendMediaSmart", String.class, String.class, String.class, String.class)
                        .invoke(null, target, uriS, mime, caption);
            } else if (!TextUtils.isEmpty(message)) {
                core.getMethod("sendMessageSmart", String.class, String.class)
                        .invoke(null, target, message);
            } else {
                Log.w(TAG, "Neither message nor media provided");
            }
        } catch (Throwable t) {
            Log.w(TAG, "WppCore not available yet or error calling it: " + t);
        }
    }
}
