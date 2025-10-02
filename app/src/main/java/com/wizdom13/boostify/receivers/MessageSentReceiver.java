package com.wizdom13.boostify.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Toast;

import com.wizdom13.boostify.xposed.utils.Utils;
import com.wizdom13.boostify.xposed.core.WppCore;
import com.wizdom13.boostify.stores.ScheduleStore;
import com.wizdom13.boostify.common.IntentActions;
import com.wizdom13.boostify.ui.fragments.SendLaterQueueFragment;

public class MessageSentReceiver extends BroadcastReceiver {
    private static final String TAG = "MsgSentReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            String message = intent.getStringExtra("message");
            if (TextUtils.isEmpty(message)) {
                Log.w(TAG, "No message extra");
                return;
            }

            // 1) Prefer the “don’t touch this” full JID
            String jid = intent.getStringExtra("jid_full");

            // 2) Fallback to legacy “number”
            if (TextUtils.isEmpty(jid)) {
                String number = intent.getStringExtra("number");
                if (!TextUtils.isEmpty(number)) {
                    // MODIFIED: Replaced old logic with a call to the new centralized method
                    if (number.contains("@")) {
                        jid = number; // already full JID
                    } else {
                        // The 'number' extra from the scheduler might be a full group JID or just user digits.
                        // Our new centralized method handles both cases perfectly.
                        String normalized = WppCore.normalizeNumber(number);
                        if (normalized != null && normalized.endsWith("@g.us")) {
                            jid = normalized;
                        } else {
                            jid = WppCore.toUserJid(normalized);
                        }
                    }
                }
            }

            if (TextUtils.isEmpty(jid)) {
                Log.e(TAG, "No jid_full/number extras; cannot send");
                Utils.showToast("Failed to send (no JID)", Toast.LENGTH_SHORT);
                return;
            }

            Log.d(TAG, "onReceive: sending to jid=" + jid);
            WppCore.sendMessageToJid(jid, message);

            Utils.showToast("Message sent to " + jid, Toast.LENGTH_SHORT);

            int id = intent.getIntExtra("id", -1);
            if (id != -1) {
                // remove from the store
                ScheduleStore.remove(context, id);
                Log.i("MsgSentReceiver", "Removed id=" + id + " size=" + ScheduleStore.getAll(context).length());

                // defensively cancel the exact PendingIntent
                android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(
                    context,
                    id, // requestCode used during registration
                    new Intent(intent.getAction()),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE
                );
                android.app.AlarmManager am =
                    (android.app.AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
                if (am != null) am.cancel(pi);
                if (pi != null) pi.cancel();

                                try {
                    String idStr = String.valueOf(id);
                    com.wizdom13.boostify.stores.RecurringStore.Entry e =
                            com.wizdom13.boostify.stores.RecurringStore.get(context, idStr);
                    if (e != null && e.recurrence != null && e.recurrence.isRepeating()) {
                        long now = System.currentTimeMillis();
                        long next = com.wizdom13.boostify.util.RecurrenceCalculator
                                .nextAfter(now, e.seedUtc, e.recurrence, e.occurrences + 1);
                        if (next > 0) {
                            // bump occurrences and seed for next iteration to preserve rhythm
                            e.occurrences += 1;
                            e.seedUtc = next;
                            com.wizdom13.boostify.stores.RecurringStore.put(context, e);

                            android.content.Intent i = new android.content.Intent(com.wizdom13.boostify.common.IntentActions.ACTION_MESSAGE_SENT);
                            i.setPackage(context.getPackageName());
                            i.putExtra("id", id); // keep the same id
                            i.putExtra("jid", e.jid);
                            if (!android.text.TextUtils.isEmpty(e.message)) i.putExtra("message", e.message);
                            if (!android.text.TextUtils.isEmpty(e.uri))     i.putExtra("uri", e.uri);
                            if (!android.text.TextUtils.isEmpty(e.mime))    i.putExtra("mime", e.mime);
                            if (!android.text.TextUtils.isEmpty(e.caption)) i.putExtra("caption", e.caption);

                            pi = android.app.PendingIntent.getBroadcast(
                                    context, id, i, android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
                            am = (android.app.AlarmManager) context.getSystemService(android.content.Context.ALARM_SERVICE);
                            if (am != null) {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                                    am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, next, pi);
                                } else {
                                    am.setExact(android.app.AlarmManager.RTC_WAKEUP, next, pi);
                                }
                            }

                            // notify UI
                            context.sendBroadcast(new android.content.Intent(com.wizdom13.boostify.common.IntentActions.ACTION_SENDLATER_CHANGED)
                                    .setPackage(context.getPackageName()));
                        } else {
                            // recurrence finished
                            com.wizdom13.boostify.stores.RecurringStore.remove(context, idStr);
                        }
                    }
                } catch (Throwable ignore) {}

                Log.d("MsgSentReceiver", "BROADCAST " + IntentActions.ACTION_SENDLATER_CHANGED);
                context.sendBroadcast(
                    new Intent(IntentActions.ACTION_SENDLATER_CHANGED)
                        .setPackage(context.getPackageName())
                );
                SendLaterQueueFragment.requestRefresh();
                Log.d("MsgSentReceiver", "Removed id=" + id + " and broadcasted SENDLATER_CHANGED");

            }

        } catch (Throwable t) {
            Log.e(TAG, "onReceive error", t);
            Utils.showToast("Failed to send (exception)", Toast.LENGTH_SHORT);
        }
    }
}