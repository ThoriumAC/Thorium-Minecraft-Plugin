package ac.thorium.mc.plugin.capture;

import ac.thorium.mc.proto.ChatLine;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

public final class ChatBuffer {
    public static final int MAX_QUEUED = 5_000;
    public static final int MAX_PER_FRAME = 500;
    public static final int MAX_TEXT = 256;

    private final Queue<ChatLine> queue = new ConcurrentLinkedQueue<>();
    private final AtomicInteger size = new AtomicInteger();
    private final AtomicInteger dropped = new AtomicInteger();

    public static String clamp(String text) {
        if (text == null) return "";
        return text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text;
    }

    public boolean offer(ChatLine line) {
        if (size.incrementAndGet() > MAX_QUEUED) { size.decrementAndGet(); dropped.incrementAndGet(); return false; }
        queue.add(line);
        return true;
    }

    public List<ChatLine> drain() {
        List<ChatLine> batch = new ArrayList<>();
        ChatLine l;
        while (batch.size() < MAX_PER_FRAME && (l = queue.poll()) != null) batch.add(l);
        size.addAndGet(-batch.size());
        return batch;
    }

    public void requeue(List<ChatLine> batch) { for (ChatLine l : batch) offer(l); }

    public boolean isEmpty() { return queue.isEmpty(); }
    public int size() { return size.get(); }
    public int dropped() { return dropped.get(); }
    public void clear() { queue.clear(); size.set(0); }
}
