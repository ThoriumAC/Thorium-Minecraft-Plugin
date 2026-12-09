package ac.thorium.mc.plugin.enforce;

import com.google.protobuf.ByteString;

import java.util.LinkedHashMap;
import java.util.Map;

public final class PunishEvents {
    private final int capacity;
    private final Map<ByteString, Boolean> decided;
    private final Map<ByteString, Boolean> applied;

    public PunishEvents(int capacity) {
        this.capacity = Math.max(1, capacity);
        this.decided = lru();
        this.applied = lru();
    }

    private Map<ByteString, Boolean> lru() {
        return new LinkedHashMap<ByteString, Boolean>(64, 0.75f, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<ByteString, Boolean> e) { return size() > capacity; }
        };
    }

    private static boolean empty(ByteString id) { return id == null || id.isEmpty(); }

    public synchronized Boolean decision(ByteString id) { return empty(id) ? null : decided.get(id); }

    public synchronized void decide(ByteString id, boolean cancelled) { if (!empty(id)) decided.put(id, cancelled); }

    public synchronized boolean firstApplied(ByteString id) {
        if (empty(id)) return true;
        return applied.put(id, Boolean.TRUE) == null;
    }

    public synchronized int size() { return Math.max(decided.size(), applied.size()); }
}
