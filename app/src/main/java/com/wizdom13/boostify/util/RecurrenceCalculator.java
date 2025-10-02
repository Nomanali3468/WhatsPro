package com.wizdom13.boostify.util;

import java.util.Calendar;
import java.util.TimeZone;

public final class RecurrenceCalculator {
    private RecurrenceCalculator() {}

    /** Return the next run time (UTC millis) strictly after nowUtc for a recurrence that originally fired at "seedUtc".
     *  Returns -1 if there is no further occurrence (e.g., passed "until"). */
    public static long nextAfter(long nowUtc, long seedUtc, Recurrence rec, int occurrencesSoFar) {
        if (rec == null || !rec.isRepeating()) return -1L;

        // Stop by count if needed
        if (rec.count > 0 && occurrencesSoFar >= rec.count) return -1L;

        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        cal.setTimeInMillis(seedUtc);

        switch (rec.type) {
            case DAILY: {
                do {
                    cal.add(Calendar.DATE, rec.interval);
                } while (cal.getTimeInMillis() <= nowUtc);
                break;
            }
            case WEEKLY: {
                // advance day by day until match with weekdaysMask and > now
                long limit = nowUtc + 366L * 24 * 3600 * 1000; // 1y safety
                do {
                    cal.add(Calendar.DATE, 1);
                    int dow = cal.get(Calendar.DAY_OF_WEEK); // Sunday=1 ... Saturday=7
                    int bit = 1 << (dow - 1);
                    if ((rec.weekdaysMask & bit) != 0 && cal.getTimeInMillis() > nowUtc) break;
                } while (cal.getTimeInMillis() <= limit);
                // then ensure interval-weeks spacing by jumping in blocks if provided
                if (rec.interval > 1) {
                    // normalize to the same weekday "block" spaced by weeks
                    long delta = cal.getTimeInMillis() - seedUtc;
                    long oneWeek = 7L * 24 * 3600 * 1000;
                    long blocks = (delta / oneWeek + (rec.interval - 1)) / rec.interval;
                    long target = seedUtc + blocks * rec.interval * oneWeek;
                    if (target <= nowUtc) target += rec.interval * oneWeek;
                    cal.setTimeInMillis(target);
                }
                break;
            }
            case MONTHLY: {
                do {
                    cal.add(Calendar.MONTH, rec.interval);
                } while (cal.getTimeInMillis() <= nowUtc);
                break;
            }
            case YEARLY: {
                do {
                    cal.add(Calendar.YEAR, rec.interval);
                } while (cal.getTimeInMillis() <= nowUtc);
                break;
            }
            default:
                return -1L;
        }

        long next = cal.getTimeInMillis();
        if (rec.untilUtc > 0 && next > rec.untilUtc) return -1L;
        return next;
    }
}