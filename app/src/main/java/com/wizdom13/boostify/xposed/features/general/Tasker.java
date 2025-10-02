package com.wizdom13.boostify.xposed.features.general;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.wizdom13.boostify.xposed.core.Feature;
import com.wizdom13.boostify.xposed.core.WppCore;
import com.wizdom13.boostify.xposed.core.components.FMessageWpp;
import com.wizdom13.boostify.xposed.core.devkit.Unobfuscator;
import com.wizdom13.boostify.xposed.utils.Utils;
import com.wizdom13.boostify.common.IntentActions;
import com.wizdom13.boostify.BuildConfig;

import java.util.Objects;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;

public class Tasker extends Feature {
    private static FMessageWpp fMessage;
    private static boolean taskerEnabled;
    private static final String TAG = "TaskerXposed";

    private static volatile boolean sRegistered = false;

    public Tasker(@NonNull ClassLoader classLoader, @NonNull XSharedPreferences preferences) {
        super(classLoader, preferences);
    }

    @Override
    public void doHook() throws Throwable {
        taskerEnabled = prefs.getBoolean("tasker", false);
        if (!taskerEnabled) return;
        hookReceiveMessage();
        registerSenderMessage();
    }

    @NonNull
    @Override
    public String getPluginName() {
        return "Tasker";
    }

    private void registerSenderMessage() {
        if (sRegistered) return; // idempotent
        sRegistered = true;

        IntentFilter filter = new IntentFilter(IntentActions.ACTION_MESSAGE_SENT);
        ContextCompat.registerReceiver(Utils.getApplication(), new SenderMessageBroadcastReceiver(), filter, ContextCompat.RECEIVER_EXPORTED);
    }

    public synchronized static void sendTaskerEvent(String name, String number, String event) {
        if (!taskerEnabled) return;

        Intent intent = new Intent(BuildConfig.APPLICATION_ID + ".EVENT");
        intent.putExtra("name", name);
        intent.putExtra("number", number);
        intent.putExtra("event", event);
        Utils.getApplication().sendBroadcast(intent);

    }

    public void hookReceiveMessage() throws Throwable {
        var method = Unobfuscator.loadReceiptMethod(classLoader);

        XposedBridge.hookMethod(method, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                if (param.args[4] == "sender" || param.args[1] == null || param.args[3] == null)
                    return;
                var fMessage = new FMessageWpp(WppCore.getFMessageFromKey(param.args[3]));
                var userJid = fMessage.getKey().remoteJid;
                var rawJid = WppCore.getRawString(userJid);
                var name = WppCore.getContactName(userJid);
                var number = WppCore.stripJID(rawJid);
                var msg = fMessage.getMessageStr();
                if (TextUtils.isEmpty(msg) || TextUtils.isEmpty(number) || rawJid.startsWith("status"))
                    return;
                new Handler(Utils.getApplication().getMainLooper()).post(() -> {
                    Intent intent = new Intent(IntentActions.ACTION_MESSAGE_RECEIVED);
                    intent.putExtra("number", number);
                    intent.putExtra("name", name);
                    intent.putExtra("message", msg);
                    Utils.getApplication().sendBroadcast(intent);
                });
            }
        });

    }

//    public static class SenderMessageBroadcastReceiver extends BroadcastReceiver {
//
//        @Override
//        public void onReceive(Context context, Intent intent) {
//            if (intent == null || !IntentActions.ACTION_MESSAGE_SEND.equals(intent.getAction())) return;
//            
//            XposedBridge.log("Message sent");
//            var number = intent.getStringExtra(IntentActions.EXTRA_NUMBER);
//            if (number == null) {
//                number = String.valueOf(intent.getLongExtra("number", 0));
//                number = Objects.equals(number, "0") ? null : number;
//            }
//            var message = intent.getStringExtra("message");
//            if (number == null || message == null) return;
//            WppCore.sendMessageSmart(number, message);
//        }
//    }

    static final class SenderMessageBroadcastReceiver extends BroadcastReceiver {

        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !IntentActions.ACTION_MESSAGE_SENT.equals(intent.getAction())) return;
            XposedBridge.log("Message sent");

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
                if (!TextUtils.isEmpty(uriS) && !TextUtils.isEmpty(mime)) {
                    WppCore.sendMediaSmart(target, uriS, mime, caption);
                } else if (!TextUtils.isEmpty(message)) {
                    WppCore.sendMessageSmart(target, message);
                } else {
                    Log.w(TAG, "Neither message nor media provided");
                }
            } catch (Throwable t) {
                Log.e(TAG, "Dispatch failed: " + t);
            }
        }
    }

}
