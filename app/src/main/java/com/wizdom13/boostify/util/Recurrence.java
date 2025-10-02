package com.wizdom13.boostify.util;

import org.json.JSONException;
import org.json.JSONObject;

public final class Recurrence {

    public enum Type {
        NONE, DAILY, WEEKLY, MONTHLY, YEARLY
    }

    public final Type type;
    /** number of units between events (e.g., every 2 days). Minimum 1. */
    public final int interval;
    /** Bitmask for days of week: 1=Sunday ... 64=Saturday (used for WEEKLY). */
    public final int weekdaysMask;
    /** Bitmask for months: Jan=1, Feb=2, ... Dec=2048 (used for YEARLY/MONTHLY if needed). */
    public final int monthsMask;
    /** Optional hard stop timestamp (UTC millis). 0 = no "until". */
    public final long untilUtc;
    /** Optional max occurrences count. 0 = unlimited. */
    public final int count;

    public Recurrence(Type type, int interval, int weekdaysMask, int monthsMask, long untilUtc, int count) {
        this.type = type == null ? Type.NONE : type;
        this.interval = Math.max(1, interval);
        this.weekdaysMask = weekdaysMask;
        this.monthsMask = monthsMask;
        this.untilUtc = Math.max(0L, untilUtc);
        this.count = Math.max(0, count);
    }

    public static Recurrence none() {
        return new Recurrence(Type.NONE, 1, 0, 0, 0L, 0);
    }

    public boolean isRepeating() {
        return type != Type.NONE;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("type", type.name());
        o.put("interval", interval);
        o.put("weekdaysMask", weekdaysMask);
        o.put("monthsMask", monthsMask);
        o.put("untilUtc", untilUtc);
        o.put("count", count);
        return o;
    }

    public static Recurrence fromJson(JSONObject o) {
        if (o == null) return none();
        try {
            Type t = Type.valueOf(o.optString("type", "NONE"));
            int interval = Math.max(1, o.optInt("interval", 1));
            int wd = o.optInt("weekdaysMask", 0);
            int mm = o.optInt("monthsMask", 0);
            long until = Math.max(0L, o.optLong("untilUtc", 0L));
            int cnt = Math.max(0, o.optInt("count", 0));
            return new Recurrence(t, interval, wd, mm, until, cnt);
        } catch (Throwable ignore) {
            return none();
        }
    }
}