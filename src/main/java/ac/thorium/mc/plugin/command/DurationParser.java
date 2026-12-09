package ac.thorium.mc.plugin.command;

import java.util.Locale;

public final class DurationParser {
    public static final long SECOND = 1000L, MINUTE = 60 * SECOND, HOUR = 60 * MINUTE, DAY = 24 * HOUR,
            WEEK = 7 * DAY, MONTH = 30 * DAY, YEAR = 365 * DAY;
    public static final long INVALID = -1L;
    private static final long MAX = 100 * YEAR;

    private DurationParser() {}

    public static long parse(String s) {
        if (s == null) return INVALID;
        String in = s.trim().toLowerCase(Locale.ROOT);
        if (in.isEmpty()) return INVALID;
        if (in.equals("perm") || in.equals("permanent") || in.equals("forever")) return 0L;
        long total = 0;
        int i = 0, n = in.length();
        while (i < n) {
            int start = i;
            while (i < n && Character.isDigit(in.charAt(i))) i++;
            if (i == start || i - start > 9) return INVALID;
            long amount = Long.parseLong(in.substring(start, i));
            int us = i;
            while (i < n && Character.isLetter(in.charAt(i))) i++;
            long unit = unit(in.substring(us, i));
            if (unit <= 0) return INVALID;
            total += amount * unit;
            if (total > MAX) return INVALID;
        }
        return total > 0 ? total : INVALID;
    }

    public static boolean isDuration(String s) { return parse(s) != INVALID; }

    private static long unit(String u) {
        switch (u) {
            case "s": case "sec": case "secs": case "second": case "seconds": return SECOND;
            case "m": case "min": case "mins": case "minute": case "minutes": return MINUTE;
            case "h": case "hr": case "hrs": case "hour": case "hours": return HOUR;
            case "d": case "day": case "days": return DAY;
            case "w": case "week": case "weeks": return WEEK;
            case "mo": case "month": case "months": return MONTH;
            case "y": case "year": case "years": return YEAR;
            default: return -1;
        }
    }

    private static final long[] UNITS = {DAY, HOUR, MINUTE, SECOND};
    private static final String[] NAMES = {"d", "h", "m", "s"};

    public static String human(long ms) {
        if (ms <= 0) return "permanent";
        return format(ms, 2, " ");
    }

    public static String elapsed(long ms) {
        if (ms < SECOND) return "0s";
        return format(ms, 2, " ");
    }

    public static String compact(long ms) {
        if (ms <= 0) return "";
        long rounded = ms >= MINUTE ? Math.round(ms / (double) MINUTE) * MINUTE : Math.max(SECOND, Math.round(ms / (double) SECOND) * SECOND);
        return format(rounded, 4, "");
    }

    private static String format(long ms, int maxUnits, String sep) {
        StringBuilder sb = new StringBuilder();
        long rest = ms;
        int used = 0;
        for (int i = 0; i < UNITS.length && used < maxUnits; i++) {
            long q = rest / UNITS[i];
            if (q > 0) {
                if (sb.length() > 0) sb.append(sep);
                sb.append(q).append(NAMES[i]);
                rest -= q * UNITS[i];
                used++;
            } else if (used > 0) {
                used++;
            }
        }
        return sb.length() == 0 ? "0s" : sb.toString();
    }
}
