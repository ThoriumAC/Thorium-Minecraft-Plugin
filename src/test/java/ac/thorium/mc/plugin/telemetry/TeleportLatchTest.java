package ac.thorium.mc.plugin.telemetry;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeleportLatchTest {
    private final UUID u = UUID.randomUUID();

    @Test
    void latestIdIsConsumedOnce() {
        TeleportLatch l = new TeleportLatch();
        l.sent(u, 5);
        assertTrue(l.consume(u, 5));
        assertFalse(l.consume(u, 5));
    }

    @Test
    void staleAndUnknownIdsAreRejectedWithoutConsuming() {
        TeleportLatch l = new TeleportLatch();
        l.sent(u, 4);
        l.sent(u, 5);
        assertFalse(l.consume(u, 4));
        assertFalse(l.consume(u, 9));
        assertTrue(l.consume(u, 5));
    }

    @Test
    void newTeleportSupersedesOlderOne() {
        TeleportLatch l = new TeleportLatch();
        l.sent(u, 1);
        l.sent(u, 2);
        assertFalse(l.consume(u, 1));
        assertTrue(l.consume(u, 2));
        assertFalse(l.consume(UUID.randomUUID(), 2));
    }

    @Test
    void awaitedCheckDoesNotConsumeAndRejectsBogusIds() {
        TeleportLatch l = new TeleportLatch();
        l.sent(u, 7);
        assertFalse(l.isAwaited(u, 123));
        assertTrue(l.isAwaited(u, 7));
        assertTrue(l.isAwaited(u, 7));
        assertTrue(l.consume(u, 7));
        assertFalse(l.isAwaited(u, 7));
    }

    @Test
    void negativeIdsAreNeverAwaited() {
        TeleportLatch l = new TeleportLatch();
        l.sent(u, 3);
        assertFalse(l.isAwaited(u, -1500));
        l.sent(u, -1500);
        assertTrue(l.isAwaited(u, 3));
        assertFalse(l.isAwaited(u, -1500));
    }
}
