package com.minimal.launcher;

import android.content.Context;
import android.text.format.DateFormat;

import androidx.annotation.NonNull;

import java.util.Date;
import java.util.Locale;

/**
 * Time and date in the phone's format: DateFormat.getTimeFormat already brings
 * the system's 12h/24h preference, and the locale skeleton respects the
 * country's day/month order. hours and minutes split the time for the stacked
 * clock.
 */
public final class ClockFormatter {

    private ClockFormatter() {
    }

    public static String time(@NonNull Context context, long millis) {
        return DateFormat.getTimeFormat(context).format(new Date(millis));
    }

    /** Numeric date, such as 10/06/2026 or 06/10/2026, according to the locale. */
    public static String dateNumeric(@NonNull Context context, long millis) {
        Locale locale = Locale.getDefault();
        String skeleton = DateFormat.getBestDateTimePattern(locale, "yMd");
        return new java.text.SimpleDateFormat(skeleton, locale).format(new Date(millis));
    }

    /**
     * Written-out date, such as "October 6, 2026". It serves whoever wants the
     * screen filled: the longer text takes up more space without a bigger
     * clock.
     */
    public static String dateExtended(@NonNull Context context, long millis) {
        Locale locale = Locale.getDefault();
        String skeleton = DateFormat.getBestDateTimePattern(locale, "yMMMMd");
        return new java.text.SimpleDateFormat(skeleton, locale).format(new Date(millis));
    }

    /** Hours part, already in the device format. */
    @NonNull
    public static String hours(@NonNull Context context, long millis) {
        return timeParts(context, millis)[0];
    }

    /** Minutes part, already in the device format. */
    @NonNull
    public static String minutes(@NonNull Context context, long millis) {
        return timeParts(context, millis)[1];
    }

    /**
     * Splits the time into numeric groups, in the order they appear, without
     * enumerating cases: what matters are the digits, not the separators.
     * "18:02" gives [18, 02]; "6:02 PM" gives [6, 02].
     */
    @NonNull
    private static String[] timeParts(@NonNull Context context, long millis) {
        String[] groups = time(context, millis).split("[^0-9]+");
        int first = 0;
        while (first < groups.length && groups[first].isEmpty()) {
            first++;
        }
        String hours = first < groups.length ? groups[first] : "";
        String minutes = first + 1 < groups.length ? groups[first + 1] : "";
        return new String[]{hours, minutes};
    }
}
