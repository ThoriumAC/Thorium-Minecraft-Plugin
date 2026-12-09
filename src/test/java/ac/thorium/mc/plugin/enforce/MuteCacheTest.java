package ac.thorium.mc.plugin.enforce;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MuteCacheTest {
    private final UUID a = UUID.randomUUID();

    @Test
    void permanentMuteStaysUntilUnmuted() {
        MuteCache c = new MuteCache();
        c.mute(a, 0, "spam", "Mod");
        assertTrue(c.isMuted(a, Long.MAX_VALUE - 1));
        assertEquals(0, c.expiry(a, 1000));
        assertEquals("spam", c.get(a, 1000).reason);
        c.unmute(a);
        assertFalse(c.isMuted(a, 1000));
        assertEquals(-1, c.expiry(a, 1000));
    }

    @Test
    void timedMuteExpiresLazily() {
        MuteCache c = new MuteCache();
        c.mute(a, 5_000, "", "");
        assertTrue(c.isMuted(a, 4_999));
        assertEquals(1, c.size());
        assertFalse(c.isMuted(a, 5_000));
        assertEquals(0, c.size());
    }

    @Test
    void forgetOnQuitAndNullsAreSafe() {
        MuteCache c = new MuteCache();
        c.mute(a, 0, null, null);
        c.forget(a);
        assertFalse(c.isMuted(a, 0));
        c.mute(null, 0, "", "");
        assertFalse(c.isMuted(null, 0));
        assertEquals(0, c.size());
    }

    @Test
    void silentFlagIsKeptPerMute() {
        MuteCache c = new MuteCache();
        c.mute(a, 0, "spam", "Mod", true);
        assertTrue(c.get(a, 1000).silent);
        c.mute(a, 0, "spam", "Mod");
        assertFalse(c.get(a, 1000).silent);
    }
}
