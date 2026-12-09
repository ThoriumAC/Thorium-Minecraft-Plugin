package ac.thorium.mc.plugin.integration;

import java.util.UUID;

final class Uuids {
    private Uuids() {}

    static UUID parse(Object o) {
        if (o == null) return null;
        if (o instanceof UUID) return (UUID) o;
        String s = o.toString().trim();
        if (s.length() == 32) s = s.substring(0, 8) + "-" + s.substring(8, 12) + "-" + s.substring(12, 16) + "-" + s.substring(16, 20) + "-" + s.substring(20);
        if (s.length() != 36) return null;
        try { return UUID.fromString(s); } catch (IllegalArgumentException e) { return null; }
    }
}
