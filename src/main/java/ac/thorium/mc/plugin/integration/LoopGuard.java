package ac.thorium.mc.plugin.integration;

import ac.thorium.mc.proto.ModAction;

import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LoopGuard {
    public static final long WINDOW_MS = 10_000L;

    private final Map<String, Long> marks = new ConcurrentHashMap<>();

    public static String family(ModAction a) {
        switch (a) {
            case MOD_ACTION_BAN: case MOD_ACTION_TEMPBAN: return "ban";
            case MOD_ACTION_UNBAN: return "unban";
            case MOD_ACTION_MUTE: return "mute";
            case MOD_ACTION_UNMUTE: return "unmute";
            case MOD_ACTION_WARN: return "warn";
            case MOD_ACTION_KICK: return "kick";
            default: return "";
        }
    }

    public static String family(String templateKey) {
        if (templateKey == null) return "";
        switch (templateKey) {
            case "tempban": return "ban";
            case "tempmute": return "mute";
            default: return templateKey;
        }
    }

    public void suppress(UUID uuid, String name, String family, long nowMs) {
        if (family == null || family.isEmpty()) return;
        if (uuid != null) marks.put("u:" + uuid + ":" + family, nowMs);
        if (name != null && !name.isEmpty()) marks.put("n:" + name.toLowerCase(Locale.ROOT) + ":" + family, nowMs);
        if (marks.size() > 4096) prune(nowMs, WINDOW_MS * 6);
    }

    public boolean suppressed(UUID uuid, String name, String family, long nowMs) { return suppressed(uuid, name, family, nowMs, WINDOW_MS); }

    public boolean suppressed(UUID uuid, String name, String family, long nowMs, long windowMs) {
        if (family == null || family.isEmpty()) return false;
        if (uuid != null && within(marks.get("u:" + uuid + ":" + family), nowMs, windowMs)) return true;
        return name != null && !name.isEmpty() && within(marks.get("n:" + name.toLowerCase(Locale.ROOT) + ":" + family), nowMs, windowMs);
    }

    private static boolean within(Long at, long nowMs, long windowMs) { return at != null && nowMs - at <= windowMs && nowMs >= at; }

    public void prune(long nowMs, long olderThanMs) {
        for (Iterator<Map.Entry<String, Long>> it = marks.entrySet().iterator(); it.hasNext(); ) {
            if (nowMs - it.next().getValue() > olderThanMs) it.remove();
        }
    }

    public int size() { return marks.size(); }
}
