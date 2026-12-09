package ac.thorium.mc.plugin.enforce;

import ac.thorium.mc.plugin.command.DurationParser;
import ac.thorium.mc.proto.Verdict;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public final class MessageFormat {
    private MessageFormat() {}

    public static String colour(String s) {
        if (s == null) return "";
        char[] c = s.toCharArray();
        for (int i = 0; i < c.length - 1; i++) {
            if (c[i] == '&' && "0123456789AaBbCcDdEeFfKkLlMmNnOoRr".indexOf(c[i + 1]) >= 0) { c[i] = '§'; c[i + 1] = Character.toLowerCase(c[i + 1]); }
        }
        return new String(c);
    }

    public static String actionName(Verdict v) {
        String n = v.getAction().name();
        return n.startsWith("ACTION_") ? n.substring(7) : n;
    }

    public static String expires(long expiresAtMs) {
        if (expiresAtMs <= 0) return "never";
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.ROOT);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(expiresAtMs));
    }

    public static String duration(long expiresAtMs, long nowMs) {
        if (expiresAtMs <= 0) return "permanent";
        return DurationParser.human(Math.max(1000L, expiresAtMs - nowMs));
    }

    public static String format(String template, Verdict v) { return format(template, v, System.currentTimeMillis()); }

    public static String format(String template, Verdict v, long nowMs) {
        String s = template == null ? "" : template;
        s = s.replace("%player%", v.getPlayer().getUsername())
             .replace("%check%", v.getAlertType())
             .replace("%vl%", String.valueOf(Math.round(v.getVl())))
             .replace("%confidence%", String.valueOf(Math.round(v.getConfidence() * 100)))
             .replace("%reason%", v.getReason())
             .replace("%issuer%", v.getIssuer().isEmpty() ? "Thorium" : v.getIssuer())
             .replace("%duration%", duration(v.getExpiresAtMs(), nowMs))
             .replace("%expires%", expires(v.getExpiresAtMs()))
             .replace("%action%", actionName(v).toLowerCase(Locale.ROOT));
        return colour(s);
    }

    public static String moderation(String template, String player, String reason, String issuer, long expiresAtMs, long nowMs) {
        String s = template == null ? "" : template;
        s = s.replace("%player%", player == null ? "" : player)
             .replace("%reason%", reason == null ? "" : reason)
             .replace("%issuer%", issuer == null || issuer.isEmpty() ? "Thorium" : issuer)
             .replace("%duration%", duration(expiresAtMs, nowMs))
             .replace("%expires%", expires(expiresAtMs));
        return colour(s);
    }

    public static String consoleLine(Verdict v, Outcome o) {
        return String.format(Locale.ROOT, "[Thorium] %s %s %s conf=%.2f vl=%.1f shadow=%s -> %s",
                actionName(v), v.getAlertType(), v.getPlayer().getUsername(), v.getConfidence(), v.getVl(), v.getShadow(), o);
    }
}
