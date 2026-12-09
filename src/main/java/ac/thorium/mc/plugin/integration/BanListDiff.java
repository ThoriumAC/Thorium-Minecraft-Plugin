package ac.thorium.mc.plugin.integration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class BanListDiff {
    public static final class Ban {
        public final String name, source, reason;
        public final long createdMs, expiresMs;
        public Ban(String name, String source, String reason, long createdMs, long expiresMs) {
            this.name = name == null ? "" : name; this.source = source == null ? "" : source; this.reason = reason == null ? "" : reason;
            this.createdMs = createdMs; this.expiresMs = Math.max(0, expiresMs);
        }
        String key() { return name.toLowerCase(Locale.ROOT); }
        String id() { return key() + ":" + createdMs; }
    }

    public final List<Ban> added = new ArrayList<>();
    public final List<Ban> removed = new ArrayList<>();

    public static Map<String, Ban> index(Iterable<Ban> bans) {
        Map<String, Ban> m = new HashMap<>();
        for (Ban b : bans) m.put(b.key(), b);
        return m;
    }

    public static BanListDiff of(Map<String, Ban> before, Map<String, Ban> after, long nowMs) {
        BanListDiff d = new BanListDiff();
        for (Map.Entry<String, Ban> e : after.entrySet()) {
            Ban old = before.get(e.getKey());
            if (old == null || old.createdMs != e.getValue().createdMs) d.added.add(e.getValue());
        }
        for (Map.Entry<String, Ban> e : before.entrySet()) {
            if (after.containsKey(e.getKey())) continue;
            Ban b = e.getValue();
            if (b.expiresMs > 0 && b.expiresMs <= nowMs) continue;
            d.removed.add(b);
        }
        return d;
    }
}
