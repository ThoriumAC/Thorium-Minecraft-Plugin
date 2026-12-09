package ac.thorium.mc.plugin.enforce;

import ac.thorium.mc.proto.Action;
import ac.thorium.mc.proto.PlayerRef;
import ac.thorium.mc.proto.Verdict;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MessageFormatTest {
    @Test
    void moderationPlaceholders() {
        long now = 1_000_000_000_000L;
        Verdict v = Verdict.newBuilder().setAction(Action.ACTION_BAN).setPlayer(PlayerRef.newBuilder().setUsername("Steve"))
                .setReason("x-ray").setIssuer("Mod").setExpiresAtMs(now + 9_000_000L).build();
        assertEquals("§cSteve §7x-ray Mod 2h 30m 2001-09-09 04:16 UTC",
                MessageFormat.format("&c%player% &7%reason% %issuer% %duration% %expires%", v, now));
    }

}
