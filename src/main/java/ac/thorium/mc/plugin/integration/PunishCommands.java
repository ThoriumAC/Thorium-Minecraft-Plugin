package ac.thorium.mc.plugin.integration;

import ac.thorium.mc.plugin.command.DurationParser;
import ac.thorium.mc.proto.Verdict;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class PunishCommands {
    public static final String[] KEYS = {"ban", "tempban", "unban", "mute", "tempmute", "unmute", "warn", "kick"};

    private final Map<String, String> templates;
    private final String legacyBan, legacyUnban;
    private final String presetSource;

    private PunishCommands(Map<String, String> templates, String legacyBan, String legacyUnban, String presetSource) {
        this.templates = templates; this.legacyBan = legacyBan; this.legacyUnban = legacyUnban; this.presetSource = presetSource;
    }

    public static PunishCommands none() { return new PunishCommands(Collections.<String, String>emptyMap(), "", "", ""); }

    public static PunishCommands resolve(Map<String, String> configured, Map<String, String> presets, String presetSource,
                                         String legacyBan, String legacyUnban) {
        Map<String, String> out = new LinkedHashMap<>();
        String lb = clean(legacyBan), lu = clean(legacyUnban);
        for (String k : KEYS) {
            String v = clean(configured == null ? null : configured.get(k));
            if (v.isEmpty() && k.equals("ban")) v = lb;
            if (v.isEmpty() && k.equals("unban")) v = lu;
            if (v.isEmpty() && presets != null) v = clean(presets.get(k));
            if (!v.isEmpty()) out.put(k, v);
        }
        return new PunishCommands(Collections.unmodifiableMap(out), lb, lu, presets == null || presets.isEmpty() ? "" : presetSource);
    }

    private static String clean(String s) {
        if (s == null) return "";
        s = s.trim();
        while (s.startsWith("/")) s = s.substring(1);
        return s;
    }

    public String template(String key) { return templates.get(key); }

    public Map<String, String> templates() { return templates; }

    public String presetSource() { return presetSource; }

    public boolean canPush() { return !templates.isEmpty() || !presetSource.isEmpty(); }

    public String keyFor(Verdict v) {
        switch (v.getAction()) {
            case ACTION_BAN: return v.getExpiresAtMs() > 0 ? "tempban" : "ban";
            case ACTION_UNBAN: return "unban";
            case ACTION_MUTE: return v.getExpiresAtMs() > 0 ? "tempmute" : "mute";
            case ACTION_UNMUTE: return "unmute";
            case ACTION_WARN: return v.getStaff() ? "warn" : null;
            case ACTION_KICK: return "kick";
            default: return null;
        }
    }

    public String templateFor(Verdict v) {
        if (v.getShadow()) return null;
        String key = keyFor(v);
        if (key == null) return null;
        if (v.getPunishmentId().isEmpty() && v.getStaff() && v.getExpiresAtMs() > 0) return null;
        if (v.getPush()) return templates.get(key);
        if (v.getPunishmentId().isEmpty()) {
            if (key.equals("ban")) return legacyBan.isEmpty() ? null : legacyBan;
            if (key.equals("unban")) return legacyUnban.isEmpty() ? null : legacyUnban;
        }
        return null;
    }

    private static final java.util.regex.Pattern PLAYER_NAME = java.util.regex.Pattern.compile("[A-Za-z0-9_]{1,16}");

    public static boolean validPlayerName(String name) { return name != null && PLAYER_NAME.matcher(name).matches(); }

    // Sanitised: the result runs as a console command.
    public static String render(String template, String player, UUID uuid, String reason, String issuer, long durationMs, String check) {
        if (!validPlayerName(player)) return null;
        String s = template == null ? "" : template;
        long secs = durationMs <= 0 ? 0 : Math.round(durationMs / 1000.0);
        s = s.replace("%player%", player)
             .replace("%uuid%", uuid == null ? "" : uuid.toString())
             .replace("%reason%", freeText(reason))
             .replace("%issuer%", freeText(issuer))
             .replace("%duration_seconds%", String.valueOf(secs))
             .replace("%duration%", DurationParser.compact(durationMs))
             .replace("%check%", freeText(check));
        return s.replaceAll(" {2,}", " ").trim();
    }

    public static String freeText(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder b = new StringBuilder(s.length());
        boolean wordStart = true;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u00A7') continue;
            if (Character.isWhitespace(c) || Character.isISOControl(c) || Character.isSpaceChar(c)) {
                if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(' ');
                wordStart = true;
                continue;
            }
            if (Character.getType(c) == Character.FORMAT) continue;
            if (wordStart && c == '-') c = '\u2010';
            wordStart = false;
            b.append(c);
        }
        return b.toString().trim();
    }

    public static Map<String, String> presets(String bridge) {
        Map<String, String> m = new LinkedHashMap<>();
        switch (bridge == null ? "" : bridge.toLowerCase(Locale.ROOT)) {
            case "litebans":
                m.put("ban", "litebans:ban %player% %reason% -s");
                m.put("tempban", "litebans:tempban %player% %duration% %reason% -s");
                m.put("unban", "litebans:unban %player% -s");
                m.put("mute", "litebans:mute %player% %reason% -s");
                m.put("tempmute", "litebans:tempmute %player% %duration% %reason% -s");
                m.put("unmute", "litebans:unmute %player% -s");
                m.put("warn", "litebans:warn %player% %reason% -s");
                m.put("kick", "litebans:kick %player% %reason% -s");
                break;
            case "advancedban":
                m.put("ban", "advancedban:ban %player% %reason%");
                m.put("tempban", "advancedban:tempban %player% %duration% %reason%");
                m.put("unban", "advancedban:unban %player%");
                m.put("mute", "advancedban:mute %player% %reason%");
                m.put("tempmute", "advancedban:tempmute %player% %duration% %reason%");
                m.put("unmute", "advancedban:unmute %player%");
                m.put("warn", "advancedban:warn %player% %reason%");
                m.put("kick", "advancedban:kick %player% %reason%");
                break;
            case "essentials":
                m.put("ban", "essentials:ban %player% %reason%");
                m.put("tempban", "essentials:tempban %player% %duration% %reason%");
                m.put("unban", "essentials:unban %player%");
                m.put("kick", "essentials:kick %player% %reason%");
                break;
            default:
                break;
        }
        return m;
    }
}
