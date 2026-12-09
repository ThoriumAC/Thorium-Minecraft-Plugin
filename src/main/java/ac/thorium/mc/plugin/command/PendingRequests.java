package ac.thorium.mc.plugin.command;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class PendingRequests<T> {
    public static final long DEFAULT_TIMEOUT_MS = 10_000L;

    private static final class Entry<T> { final T value; final long deadline; Entry(T v, long d) { value = v; deadline = d; } }

    private final Map<Long, Entry<T>> pending = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong();
    private final long timeoutMs;

    public PendingRequests() { this(DEFAULT_TIMEOUT_MS); }

    public PendingRequests(long timeoutMs) { this.timeoutMs = timeoutMs; }

    public long register(T value, long nowMs) {
        long id = ids.incrementAndGet();
        if (id == 0) id = ids.incrementAndGet();
        pending.put(id, new Entry<>(value, nowMs + timeoutMs));
        return id;
    }

    public T complete(long id) {
        Entry<T> e = pending.remove(id);
        return e == null ? null : e.value;
    }

    public List<T> expire(long nowMs) {
        List<T> out = new ArrayList<>();
        for (Iterator<Map.Entry<Long, Entry<T>>> it = pending.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, Entry<T>> me = it.next();
            if (me.getValue().deadline <= nowMs && pending.remove(me.getKey(), me.getValue())) out.add(me.getValue().value);
        }
        return out;
    }

    public List<T> drain() {
        List<T> out = new ArrayList<>();
        for (Long id : new ArrayList<>(pending.keySet())) { Entry<T> e = pending.remove(id); if (e != null) out.add(e.value); }
        return out;
    }

    public int size() { return pending.size(); }
}
