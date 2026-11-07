package dev.payday.util;

import java.util.concurrent.TimeUnit;

public final class TimeFormat {

    private TimeFormat() {
    }

    public static String formatSeconds(long seconds) {
        long totalSeconds = Math.max(0L, seconds);
        long hours = TimeUnit.SECONDS.toHours(totalSeconds);
        long minutes = TimeUnit.SECONDS.toMinutes(totalSeconds) % 60L;
        long secs = totalSeconds % 60L;
        if (hours > 0L) {
            return hours + "h " + minutes + "m " + secs + "s";
        }
        if (minutes > 0L) {
            return minutes + "m " + secs + "s";
        }
        return secs + "s";
    }

    public static String formatAmount(double amount) {
        if (Math.rint(amount) == amount) {
            return String.valueOf((long) amount);
        }
        return String.format(java.util.Locale.ROOT, "%.2f", amount);
    }
}
