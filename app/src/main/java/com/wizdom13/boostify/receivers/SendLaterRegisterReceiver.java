package com.wizdom13.boostify.receivers;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;
import android.util.Log;

import com.wizdom13.boostify.common.IntentActions;
import com.wizdom13.boostify.xposed.core.WppCore;
import com.wizdom13.boostify.stores.ScheduleStore;
import com.wizdom13.boostify.stores.RecurringStore;
import com.wizdom13.boostify.util.Recurrence;

public class SendLaterRegisterReceiver extends BroadcastReceiver {
    private static final String TAG = "SendLaterRegister";

    @Override
    public void onReceive(Context context, Intent intent) {
        String uriString = "";
        String mime = "";
        try {
            // Expecting: extras "number" (legacy) or a full JID in "jid" (depending on who calls us),
            // plus "message" and "when" (millis)
            String raw = intent.getStringExtra("jid");    // sometimes callers pass full JID here
            if (TextUtils.isEmpty(raw)) raw = intent.getStringExtra("number");

            String message = intent.getStringExtra("message");
            String caption = intent.getStringExtra("caption"); // <-- FIX IS HERE
            long when = intent.getLongExtra("at", -1);

            if (TextUtils.isEmpty(raw) || TextUtils.isEmpty(message) || when <= 0) {
                Log.w(TAG, "Missing raw/message/when");
                return;
            }

            // MODIFIED: This block is updated to use the new centralized WppCore methods.
            String jidFull;
            if (raw.contains("@")) {
                jidFull = raw; // It's already a full JID, no need to process.
            } else {
                // Use the new centralized method for raw numbers/JIDs.
                String normalized = WppCore.normalizeNumber(raw);
                if (normalized != null && normalized.endsWith("@g.us")) {
                    jidFull = normalized; // It's a group JID.
                } else {
                    jidFull = WppCore.toUserJid(normalized); // It's a user number.
                }
            }
            Log.d(TAG, "schedule: raw=" + raw + " -> jid_full=" + jidFull);

            int id = (int) (System.currentTimeMillis() & 0x3fffffff);
            int requestCode = id;

            // Build the fire intent to MessageSentReceiver
            Intent fire = new Intent(IntentActions.ACTION_MESSAGE_SENT);
            fire.putExtra("message", message);
            fire.putExtra("jid_full", jidFull);
            // also keep legacy “number” for full backward compat
            fire.putExtra("number", raw);
            fire.putExtra("id", id);

            PendingIntent pi = PendingIntent.getBroadcast(
                    context,
                    id,
                    fire,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );

            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (am != null) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
                ScheduleStore.add(context, id, jidFull, message, when);
                String disp = intent.getStringExtra("display_name");
                if (!TextUtils.isEmpty(disp)) {
                    ScheduleStore.setName(context, id, disp);
                }
                android.util.Log.i("SendLaterRegisterReceiver", "add() id=" + id + " at=" + when + " jid=" + jidFull);

                // === Recurrence support (NEW) ===
                // Read optional recurrence extras and persist them for auto re-scheduling after send.
                // Extras (all optional):
                //   repeat: "NONE" | "DAILY" | "WEEKLY" | "MONTHLY" | "YEARLY"
                //   repeat_interval: int >=1
                //   repeat_weekdays: bitmask 1=Sun .. 64=Sat (for WEEKLY)
                //   repeat_months:   bitmask Jan=1 .. Dec=2048 (for YEARLY/MONTHLY if needed)
                //   repeat_until_utc: long UTC millis (0 = no until)
                //   repeat_count:     int (0 = unlimited)
                String repeat = intent.getStringExtra("repeat");
                int    interval = intent.getIntExtra("repeat_interval", 1);
                int    weekdays = intent.getIntExtra("repeat_weekdays", 0);
                int    months   = intent.getIntExtra("repeat_months", 0);
                long   until    = intent.getLongExtra("repeat_until_utc", 0L);
                int    count    = intent.getIntExtra("repeat_count", 0);

                if (!TextUtils.isEmpty(repeat) && !"NONE".equals(repeat)) {
                    try {
                        Recurrence.Type type = Recurrence.Type.valueOf(repeat);
                        Recurrence rec = new Recurrence(
                                type,
                                Math.max(1, interval),
                                weekdays,
                                months,
                                Math.max(0L, until),
                                Math.max(0, count)
                        );
                        RecurringStore.Entry e = new RecurringStore.Entry();
                        e.id = String.valueOf(id);
                        e.jid = jidFull;
                        e.message = message;
                        e.uri = uriString;
                        e.mime = mime;
                        e.caption = caption;
                        e.seedUtc = when;
                        e.occurrences = 0;
                        e.recurrence = rec;
                        RecurringStore.put(context, e);
                        android.util.Log.i("SendLaterRegisterReceiver", "recurrence saved for id=" + id + " => " + repeat + " every " + interval);
                    } catch (Throwable t) {
                        android.util.Log.w("SendLaterRegisterReceiver", "Invalid recurrence extras; ignoring", t);
                    }
                }
                // === End recurrence support ===
                
            }
            //ScheduleMirror.save(
            //    context, id, jidFull, message, uriString, mime, when, requestCode
            //);

        } catch (Throwable t) {
            Log.e(TAG, "onReceive error", t);
        }
    }
}