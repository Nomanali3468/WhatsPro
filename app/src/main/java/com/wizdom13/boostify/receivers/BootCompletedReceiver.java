package com.wizdom13.boostify.receivers;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.*;
import android.os.Build;
import android.util.Log;

import com.wizdom13.boostify.common.IntentActions;
import com.wizdom13.boostify.stores.ScheduleStore;

import org.json.JSONArray;
import org.json.JSONObject;

public class BootCompletedReceiver extends BroadcastReceiver {
    private static final String TAG = "Boostify/SendLater";

    @Override public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;

        long now = System.currentTimeMillis();
        JSONArray arr = ScheduleStore.getAll(context);
        Log.i(TAG, "BOOT got " + arr.length() + " items; now=" + now);

        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;

            int id = o.optInt("id", -1);
            long at = o.optLong("at", 0L);
            String msg = o.optString("msg", null);
            String raw = o.optString("jid", o.optString("number", null));

            Log.d(TAG, "BOOT item id=" + id + " at=" + at + " numIn=" + raw);

            if (id < 0 || at <= 0 || raw == null || msg == null) {
                Log.w(TAG, "BOOT drop invalid id=" + id);
                ScheduleStore.remove(context, id);
                continue;
            }

            // Fire immediately if missed by <10m; else drop past
            if (at <= now && now - at < 10 * 60 * 1000L) {
                Log.i(TAG, "BOOT firing missed (<10m) id=" + id);
                context.sendBroadcast(new Intent(IntentActions.ACTION_MESSAGE_SENT)
                        .putExtra("number", raw) // Pass raw identifier
                        .putExtra("message", msg)
                        .putExtra("id", id));
                ScheduleStore.remove(context, id);
                continue;
            }
            if (at <= now) {
                Log.w(TAG, "BOOT drop old id=" + id + " lateByMs=" + (now - at));
                try { ScheduleStore.remove(context, id); } catch (Throwable ignore) {}
                continue;
            }

            Intent fire = new Intent(IntentActions.ACTION_MESSAGE_SENT)
                    .putExtra("number", raw) // Pass raw identifier
                    .putExtra("message", msg)
                    .putExtra("id", id);

            PendingIntent pi = PendingIntent.getBroadcast(
                    context, id, fire, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            boolean exactOk = (Build.VERSION.SDK_INT < 31) || (am != null && am.canScheduleExactAlarms());
            Log.i(TAG, "BOOT rescheduling id=" + id + " exactOk=" + exactOk);

            try {
                if (am == null) continue;
                if (exactOk) {
                    if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                    else am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
                } else {
                    am.set(AlarmManager.RTC_WAKEUP, at, pi);
                }
            } catch (SecurityException se) {
                Log.e(TAG, "BOOT SecurityException on schedule id=" + id, se);
                if (am != null) am.set(AlarmManager.RTC_WAKEUP, at, pi);
            }
        }
    }
}