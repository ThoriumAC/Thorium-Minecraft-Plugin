package ac.thorium.mc.plugin.telemetry;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class TeleportLatch {
    private final Map<UUID, Integer> latest = new ConcurrentHashMap<>();

    void sent(UUID player, int id) { if (id >= 0) latest.put(player, id); }

    boolean isAwaited(UUID player, int id) { Integer l = latest.get(player); return id >= 0 && l != null && l == id; }

    boolean consume(UUID player, int id) { return latest.remove(player, id); }

    void forget(UUID player) { latest.remove(player); }
}
