package ac.thorium.mc.plugin.integration;

import ac.thorium.mc.proto.ModAction;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LoopGuardTest {
    private final UUID id = UUID.randomUUID();

    private static Imported imp(ModAction a, UUID id, String name, long expires) {
        return new Imported(a, id, name, "Mod", "r", expires, "LiteBans", "x:1");
    }

    @Test
    void echoOfAPushedCommandIsIgnoredForTenSeconds() {
        LoopGuard g = new LoopGuard();
        g.suppress(id, "Steve", LoopGuard.family("tempban"), 1_000);
        assertFalse(imp(ModAction.MOD_ACTION_TEMPBAN, id, "", 0).accept(g, 5_000, LoopGuard.WINDOW_MS));
        assertFalse(imp(ModAction.MOD_ACTION_BAN, null, "steve", 0).accept(g, 5_000, LoopGuard.WINDOW_MS), "matched by name too");
        assertTrue(imp(ModAction.MOD_ACTION_MUTE, id, "Steve", 0).accept(g, 5_000, LoopGuard.WINDOW_MS), "other actions pass");
        assertTrue(imp(ModAction.MOD_ACTION_BAN, id, "Steve", 0).accept(g, 11_001, LoopGuard.WINDOW_MS), "window over");
        assertFalse(imp(ModAction.MOD_ACTION_BAN, id, "Steve", 0).accept(g, 30_000, 40_000), "vanilla's longer window");
    }

    @Test
    void rejectsAnonymousUnknownAndAlreadyExpired() {
        LoopGuard g = new LoopGuard();
        assertFalse(imp(ModAction.MOD_ACTION_BAN, null, "", 0).accept(g, 0, LoopGuard.WINDOW_MS));
        assertFalse(imp(ModAction.MOD_ACTION_HISTORY, id, "S", 0).accept(g, 0, LoopGuard.WINDOW_MS));
        assertFalse(imp(ModAction.MOD_ACTION_MUTE, id, "S", 100).accept(g, 200, LoopGuard.WINDOW_MS));
        assertTrue(imp(ModAction.MOD_ACTION_MUTE, id, "S", 300).accept(g, 200, LoopGuard.WINDOW_MS));
    }

    @Test
    void familiesAndPruning() {
        assertEquals("ban", LoopGuard.family(ModAction.MOD_ACTION_TEMPBAN));
        assertEquals("mute", LoopGuard.family("tempmute"));
        assertEquals("", LoopGuard.family((String) null));
        LoopGuard g = new LoopGuard();
        g.suppress(id, "S", "kick", 0);
        assertEquals(2, g.size());
        g.prune(100_000, 60_000);
        assertEquals(0, g.size());
        g.suppress(id, "S", "", 0);
        assertEquals(0, g.size());
    }
}
