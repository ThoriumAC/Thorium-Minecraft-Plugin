package ac.thorium.mc.plugin.command;

import ac.thorium.mc.proto.HistoryEntry;
import ac.thorium.mc.proto.ModAction;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HistoryRendererTest {
    private static final long NOW = 100L * DurationParser.DAY;

    @Test
    void emptyHistory() {
        List<String> l = HistoryRenderer.render("Steve", Collections.<HistoryEntry>emptyList(), 1, NOW, "thistory");
        assertEquals(1, l.size());
        assertTrue(l.get(0).contains("No history"));
    }

    @Test
    void replyHasOneHeaderWhetherOrNotTheEngineSendsOne() {
        List<HistoryEntry> one = Collections.singletonList(HistoryEntry.newBuilder().setAction(ModAction.MOD_ACTION_WARN).setAtMs(NOW).build());
        List<String> l = HistoryRenderer.reply(Collections.singletonList("§7History of §fSteve§7 (1):"), "Steve", one, 1, NOW, "thistory");
        assertEquals(2, l.size());
        assertTrue(l.get(0).contains("History of"));
        assertEquals(2, HistoryRenderer.reply(Collections.<String>emptyList(), "Steve", one, 1, NOW, "thistory").size());
    }

    @Test
    void replyUsesTheEngineNoHistoryLineAlone() {
        List<String> l = HistoryRenderer.reply(Collections.singletonList("§fSteve§7 has no punishments."), "Steve", Collections.<HistoryEntry>emptyList(), 1, NOW, "thistory");
        assertEquals(Collections.singletonList("§fSteve§7 has no punishments."), l);
        List<String> fallback = HistoryRenderer.reply(Collections.<String>emptyList(), "Steve", Collections.<HistoryEntry>emptyList(), 1, NOW, "thistory");
        assertEquals(1, fallback.size());
        assertTrue(fallback.get(0).contains("No history"));
    }

    @Test
    void pages() {
        List<HistoryEntry> many = new ArrayList<>();
        for (int i = 0; i < 20; i++) many.add(HistoryEntry.newBuilder().setAction(ModAction.MOD_ACTION_WARN).setAtMs(NOW).build());
        List<String> p1 = HistoryRenderer.render("S", many, 1, NOW, "thistory");
        assertEquals(1 + HistoryRenderer.PAGE_SIZE + 1, p1.size());
        assertTrue(p1.get(p1.size() - 1).contains("/thistory S 2"));
        List<String> p3 = HistoryRenderer.render("S", many, 99, NOW, "thistory");
        assertTrue(p3.get(0).contains("page 3/3"));
        assertEquals(1 + 4, p3.size());
    }
}
