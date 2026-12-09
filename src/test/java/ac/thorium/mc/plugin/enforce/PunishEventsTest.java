package ac.thorium.mc.plugin.enforce;

import com.google.protobuf.ByteString;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PunishEventsTest {
    private static ByteString id(String s) { return ByteString.copyFromUtf8(s); }

    @Test
    void decisionIsRememberedPerId() {
        PunishEvents e = new PunishEvents(16);
        assertNull(e.decision(id("a")));
        e.decide(id("a"), true);
        e.decide(id("b"), false);
        assertEquals(Boolean.TRUE, e.decision(id("a")));
        assertEquals(Boolean.FALSE, e.decision(id("b")));
    }

    @Test
    void emptyIdAlwaysFires() {
        PunishEvents e = new PunishEvents(16);
        e.decide(ByteString.EMPTY, true);
        assertNull(e.decision(ByteString.EMPTY));
        assertNull(e.decision(null));
        assertTrue(e.firstApplied(ByteString.EMPTY));
        assertTrue(e.firstApplied(ByteString.EMPTY));
    }

    @Test
    void appliedFiresOncePerId() {
        PunishEvents e = new PunishEvents(16);
        assertTrue(e.firstApplied(id("a")));
        assertFalse(e.firstApplied(id("a")), "echo or join re-send");
        assertTrue(e.firstApplied(id("b")));
    }

    @Test
    void bounded() {
        PunishEvents e = new PunishEvents(2);
        e.firstApplied(id("a"));
        e.firstApplied(id("b"));
        e.firstApplied(id("c"));
        assertEquals(2, e.size());
        assertTrue(e.firstApplied(id("a")), "evicted");
    }
}
