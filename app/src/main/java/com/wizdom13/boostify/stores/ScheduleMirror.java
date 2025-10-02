package com.wizdom13.boostify.stores;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import com.wizdom13.boostify.BuildConfig;

import java.lang.reflect.Method;

public final class ScheduleMirror {
    private static final String TAG = "ScheduleMirror";
    private static final String PREF = "sendlater_store"; // matches existing store name
    private static final String KEY  = "items";

    private ScheduleMirror() {}

    /** Call this where you schedule the alarm. */
    public static void save(Context ctx, int id, String target, String message, String uri, String mime, long atMillis, int requestCode) {
        // Try real ScheduleStore.add(Context, int id, String jid, String msg, long at)
        Log.i("ScheduleMirror", "save id=" + id + " pkg=" + ctx.getPackageName() + " uid=" + Process.myUid());
        try {
            Class<?> clz = Class.forName(BuildConfig.APPLICATION_ID + ".stores.ScheduleStore");
            Method m = clz.getMethod("add", Context.class, int.class, String.class, String.class, long.class);
            String jid = (target != null && target.contains("@")) ? target : null;
            m.invoke(null, ctx, id, jid, message, atMillis);
            Log.i(TAG, "Mirrored to ScheduleStore.add id=" + id);
        } catch (Throwable e) {
            // Fallback to SharedPreferences JSON
            try {
                SharedPreferences sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
                JSONArray arr = new JSONArray(sp.getString(KEY, "[]"));
                // remove same id if exists
                JSONArray out = new JSONArray();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    if (o.optInt("id", -1) != id) out.put(o);
                }
                JSONObject o = new JSONObject();
                o.put("id", id);
                if (target != null && target.contains("@")) o.put("jid", target);
                else if (target != null) o.put("number", target);
                if (message != null) o.put("msg", message);
                if (uri != null) o.put("uri", uri);
                if (mime != null) o.put("mime", mime);
                o.put("at", atMillis);
                // requestCode may equal id; store if helpful
                o.put("requestCode", requestCode);
                out.put(o);
                sp.edit().putString(KEY, out.toString()).apply();
                Log.i(TAG, "Saved to SharedPreferences fallback id=" + id);
            } catch (JSONException ex) {
                Log.e(TAG, "Fallback save failed", ex);
            }
        }
    }

    /** Call this when you cancel/delete a scheduled alarm. */
    public static void remove(Context ctx, int id) {
        // Try real ScheduleStore.remove(Context, int id)
        try {
            Class<?> clz = Class.forName(BuildConfig.APPLICATION_ID + ".stores.ScheduleStore");
            Method m = clz.getMethod("remove", Context.class, int.class);
            m.invoke(null, ctx, id);
            Log.i(TAG, "Mirrored to ScheduleStore.remove id=" + id);
        } catch (Throwable e) {
            // Fallback to SharedPreferences JSON
            SharedPreferences sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            try {
                JSONArray arr = new JSONArray(sp.getString(KEY, "[]"));
                JSONArray out = new JSONArray();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    if (o.optInt("id", -1) != id) out.put(o);
                }
                sp.edit().putString(KEY, out.toString()).apply();
                Log.i(TAG, "Removed from SharedPreferences fallback id=" + id);
            } catch (JSONException ex) {
                Log.e(TAG, "Fallback remove failed", ex);
            }
        }
    }
}
