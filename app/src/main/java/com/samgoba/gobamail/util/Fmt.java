package com.samgoba.gobamail.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class Fmt {

    private static final Locale AR = new Locale("ar", "EG");

    public static String listDate(long ms) {
        if (ms <= 0) return "";
        Calendar now = Calendar.getInstance();
        Calendar t = Calendar.getInstance();
        t.setTimeInMillis(ms);
        if (now.get(Calendar.YEAR) == t.get(Calendar.YEAR)
                && now.get(Calendar.DAY_OF_YEAR) == t.get(Calendar.DAY_OF_YEAR)) {
            return new SimpleDateFormat("h:mm a", AR).format(new Date(ms));
        }
        if (now.get(Calendar.YEAR) == t.get(Calendar.YEAR)) {
            return new SimpleDateFormat("d MMM", AR).format(new Date(ms));
        }
        return new SimpleDateFormat("d MMM yyyy", AR).format(new Date(ms));
    }

    public static String fullDate(long ms) {
        if (ms <= 0) return "";
        return new SimpleDateFormat("EEEE d MMM yyyy - h:mm a", AR).format(new Date(ms));
    }

    public static String size(long bytes) {
        if (bytes <= 0) return "";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return String.format(Locale.US, "%.1f MB", bytes / 1048576.0);
    }

    private static final int[] PALETTE = {
            0xFF3B82F6, 0xFFEF5350, 0xFF26A69A, 0xFFAB47BC,
            0xFFFFA726, 0xFF66BB6A, 0xFF42A5F5, 0xFFEC407A
    };

    public static int colorFor(String key) {
        if (key == null || key.isEmpty()) return PALETTE[0];
        return PALETTE[Math.abs(key.hashCode()) % PALETTE.length];
    }
}
