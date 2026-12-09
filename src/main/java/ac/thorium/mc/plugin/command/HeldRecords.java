package ac.thorium.mc.plugin.command;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.function.Predicate;

public final class HeldRecords<T> {
    private final int capacity;
    private final int perWindow;
    private final long windowMs;
    private final Predicate<T> isRemoval;
    private final Deque<T> queue = new ArrayDeque<>();
    private long windowStart = Long.MIN_VALUE;
    private int sentInWindow;

    public HeldRecords(int capacity, int perWindow, long windowMs, Predicate<T> isRemoval) {
        this.capacity = Math.max(1, capacity); this.perWindow = Math.max(1, perWindow); this.windowMs = Math.max(1, windowMs); this.isRemoval = isRemoval;
    }

    public synchronized boolean add(T r) {
        if (queue.size() >= capacity) {
            if (!evictOldest(false)) {
                if (!isRemoval.test(r)) return false;
                evictOldest(true);
            }
        }
        queue.addLast(r);
        return true;
    }

    // Removals are never evicted: a lost unban would leave the ban active.
    private boolean evictOldest(boolean removal) {
        for (Iterator<T> it = queue.iterator(); it.hasNext(); ) {
            if (isRemoval.test(it.next()) == removal) { it.remove(); return true; }
        }
        return false;
    }

    public synchronized List<T> due(long nowMs) {
        if (windowStart == Long.MIN_VALUE || nowMs - windowStart >= windowMs || nowMs < windowStart) { windowStart = nowMs; sentInWindow = 0; }
        List<T> out = new ArrayList<>();
        while (sentInWindow < perWindow && !queue.isEmpty()) {
            out.add(queue.pollFirst());
            sentInWindow++;
        }
        return out;
    }

    public synchronized void requeue(List<T> unsent) {
        for (int i = unsent.size() - 1; i >= 0; i--) queue.addFirst(unsent.get(i));
        sentInWindow = Math.max(0, sentInWindow - unsent.size());
    }

    public synchronized boolean isEmpty() { return queue.isEmpty(); }

    public synchronized int size() { return queue.size(); }
}
