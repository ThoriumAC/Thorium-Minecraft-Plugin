package ac.thorium.mc.plugin.integration;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BanListDiffTest {
    @Test
    void addedRemovedAndReplaced() {
        BanListDiff.Ban a = new BanListDiff.Ban("Alice", "Mod", "r", 1, 0);
        BanListDiff.Ban b = new BanListDiff.Ban("Bob", "Mod", "r", 1, 0);
        BanListDiff.Ban bAgain = new BanListDiff.Ban("bob", "Mod", "r2", 2, 0);
        BanListDiff.Ban c = new BanListDiff.Ban("Carl", "Mod", "r", 1, 0);
        Map<String, BanListDiff.Ban> before = BanListDiff.index(Arrays.asList(a, b));
        Map<String, BanListDiff.Ban> after = BanListDiff.index(Arrays.asList(bAgain, c));
        BanListDiff d = BanListDiff.of(before, after, 10);
        assertEquals(2, d.added.size());
        assertEquals(1, d.removed.size());
        assertEquals("Alice", d.removed.get(0).name);
    }

    @Test
    void expiredRemovalIsNotAnUnban() {
        BanListDiff.Ban t = new BanListDiff.Ban("T", "", "", 1, 50);
        BanListDiff d = BanListDiff.of(BanListDiff.index(Arrays.asList(t)), BanListDiff.index(Arrays.<BanListDiff.Ban>asList()), 100);
        assertTrue(d.removed.isEmpty());
    }

    @Test
    void kickCommandDetection() {
        assertEquals("Steve", VanillaBridge.kickTarget("/kick Steve spamming"));
        assertEquals("Steve", VanillaBridge.kickTarget("minecraft:kick Steve"));
        assertEquals("Steve", VanillaBridge.kickTarget("/essentials:kick Steve"));
        assertEquals("", VanillaBridge.kickTarget("/thorium:kick Steve"));
        assertEquals("", VanillaBridge.kickTarget("/kick"));
        assertEquals("", VanillaBridge.kickTarget("/kit Steve"));
    }
}
