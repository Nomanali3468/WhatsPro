package com.wizdom13.boostify.stores;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import com.wizdom13.boostify.util.Recurrence;

import org.json.JSONException;
import org.json.JSONObject;

public final class RecurringStore {
    private RecurringStore() {}
    private static final String PREF = "sendlater_recurrence_store";
    // a single JSON object keyed by id (string/int to string), each value is a JSON with payload + recurrence
    private static final String KEY = "map";

    public static final class Entry {
        public String id;
        public String jid;
        public String message;
        public String uri;       // content:// or file://
        public String mime;
        public String caption;
        public long   seedUtc;   // first scheduled time
        public int occurrences;  // how many times we fired so far
        public Recurrence recurrence;

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("jid", jid);
            o.put("message", message);
            o.put("uri", uri);
            o.put("mime", mime);
            o.put("caption", caption);
            o.put("seedUtc", seedUtc);
            o.put("occurrences", occurrences);
            o.put("recurrence", recurrence == null ? null : recurrence.toJson());
            return o;
        }

        public static Entry fromJson(JSONObject o) {
            if (o == null) return null;
            Entry e = new Entry();
            e.id = o.optString("id", null);
            e.jid = o.optString("jid", null);
            e.message = o.optString("message", null);
            e.uri = o.optString("uri", null);
            e.mime = o.optString("mime", null);
            e.caption = o.optString("caption", null);
            e.seedUtc = o.optLong("seedUtc", 0L);
            e.occurrences = o.optInt("occurrences", 0);
            e.recurrence = Recurrence.fromJson(o.optJSONObject("recurrence"));
            return e;
        }
    }

    private static SharedPreferences sp(Context c){
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private static JSONObject readAll(Context c){
        try {
            String s = sp(c).getString(KEY, "{}");
            return new JSONObject(s == null ? "{}" : s);
        } catch (Throwable t){
            return new JSONObject();
        }
    }

    private static void writeAll(Context c, JSONObject map){
        sp(c).edit().putString(KEY, map.toString()).apply();
    }

    public static void put(Context c, Entry e){
        if (e == null || TextUtils.isEmpty(e.id)) return;
        try {
            JSONObject map = readAll(c);
            map.put(e.id, e.toJson());
            writeAll(c, map);
        } catch (Throwable ignore){}
    }

    public static Entry get(Context c, String id){
        try {
            JSONObject map = readAll(c);
            JSONObject o = map.optJSONObject(String.valueOf(id));
            return Entry.fromJson(o);
        } catch (Throwable t){ return null; }
    }

    public static void remove(Context c, String id){
        try {
            JSONObject map = readAll(c);
            map.remove(String.valueOf(id));
            writeAll(c, map);
        } catch (Throwable ignore){}
    }

    public static boolean contains(Context c, String id){
        try {
            JSONObject map = readAll(c);
            return map.has(String.valueOf(id));
        } catch (Throwable t){ return false; }
    }
}