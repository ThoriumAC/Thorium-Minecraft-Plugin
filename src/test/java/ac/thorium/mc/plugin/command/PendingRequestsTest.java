package ac.thorium.mc.plugin.command;

import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class PendingRequestsTest {
    @Test
    void completesOnceAndIdsAreNonZero() {
        PendingRequests<String> p = new PendingRequests<>();
        long a = p.register("a", 0);
        long b = p.register("b", 0);
        assertNotEquals(0, a);
        assertNotEquals(a, b);
        assertEquals("a", p.complete(a));
        assertNull(p.complete(a));
        assertNull(p.complete(12345));
        assertEquals(1, p.size());
    }

    @Test
    void expiresAfterTenSeconds() {
        PendingRequests<String> p = new PendingRequests<>();
        long id = p.register("x", 1_000);
        assertTrue(p.expire(10_999).isEmpty());
        assertEquals(Collections.singletonList("x"), p.expire(11_000));
        assertNull(p.complete(id));
        assertEquals(0, p.size());
    }

}
