package ac.thorium.mc.plugin.command;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HeldRecordsTest {
    private static HeldRecords<String> q(int cap, int per, long window) {
        return new HeldRecords<>(cap, per, window, s -> s.startsWith("un"));
    }

    @Test
    void pacedPerWindow() {
        HeldRecords<String> h = q(500, 50, 10_000);
        for (int i = 0; i < 120; i++) h.add("ban" + i);
        assertEquals(50, h.due(0).size());
        assertTrue(h.due(5_000).isEmpty(), "same window");
        List<String> next = h.due(10_000);
        assertEquals(50, next.size());
        assertEquals("ban50", next.get(0), "in order");
        assertEquals(20, h.due(20_000).size());
        assertTrue(h.isEmpty());
    }

    @Test
    void requeuedRecordsGoBackFirstAndFreeTheirSlots() {
        HeldRecords<String> h = q(500, 3, 10_000);
        h.add("a"); h.add("b"); h.add("c"); h.add("d");
        List<String> due = h.due(0);
        assertEquals(Arrays.asList("a", "b", "c"), due);
        h.requeue(due.subList(1, 3));
        assertEquals(Arrays.asList("b", "c"), h.due(1));
        assertTrue(h.due(2).isEmpty());
        assertEquals(Arrays.asList("d"), h.due(10_000));
    }

    @Test
    void capKeepsRemovals() {
        HeldRecords<String> h = q(3, 50, 10_000);
        assertTrue(h.add("unban-old"));
        assertTrue(h.add("ban1"));
        assertTrue(h.add("ban2"));
        assertTrue(h.add("ban3"));
        assertEquals(3, h.size());
        assertEquals(Arrays.asList("unban-old", "ban2", "ban3"), h.due(0));

        HeldRecords<String> full = q(2, 50, 10_000);
        full.add("unban1"); full.add("unmute2");
        assertFalse(full.add("ban"), "only removals held: a punishment is dropped");
        assertTrue(full.add("unban3"), "a removal replaces the oldest removal");
        assertEquals(new ArrayList<>(Arrays.asList("unmute2", "unban3")), full.due(0));
    }
}
