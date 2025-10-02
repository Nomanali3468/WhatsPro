package com.wizdom13.boostify.stores;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ScheduleStore {
    private static final String PREF = "sendlater_store";
    private static final String KEY = "items";
    private static final String KEY_NAME = "name";

    public static synchronized void add(Context c, int id, String jid, String msg, long at) {
        try {
            JSONArray arr = getAll(c);
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("jid", jid);
            o.put("msg", msg);
            o.put("at", at);
            arr.put(o);
            saveAll(c, arr);
        } catch (Exception ignored) {}
    }

    public static synchronized void remove(Context c, int id) {
        JSONArray arr = getAll(c);
        JSONArray out = new JSONArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null || o.optInt("id", -1) == id) continue;
            out.put(o);
        }
        saveAll(c, out);
    }

    public static synchronized JSONArray getAll(Context c) {
        SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY, "[]");
        try { return new JSONArray(raw); } catch (JSONException e) { return new JSONArray(); }
    }

    private static synchronized void saveAll(Context c, JSONArray arr) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
          .edit()
          .putString(KEY, arr.toString())
          .commit();
    }

    public static synchronized void setName(Context c, int id, String name) {
        try {
            JSONArray arr = getAll(c);
            JSONArray out = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                if (o.optInt("id", -1) == id) {
                    o.put(KEY_NAME, name);
                }
                out.put(o);
            }
            saveAll(c, out); // you already use commit(); keep it
        } catch (Throwable ignore) {}
    }
    
}
