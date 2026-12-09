package ac.thorium.mc.plugin.enforce;

import ac.thorium.mc.plugin.config.PluginConfig;
import ac.thorium.mc.proto.Action;
import ac.thorium.mc.proto.PlayerRef;
import ac.thorium.mc.proto.Verdict;
import com.google.protobuf.ByteString;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnforcerStaffLineTest {
    private static Enforcer enforcer() {
        PluginConfig cfg = PluginConfig.from(new YamlConfiguration());
        return new Enforcer(null, null, null, null, null, cfg, null, null, null, null, null);
    }

    private static Verdict staff(Action a, String issuer, String pid) {
        Verdict.Builder b = Verdict.newBuilder().setAction(a).setStaff(true).setIssuer(issuer).setReason("x-ray").setAlertType("Staff")
                .setPlayer(PlayerRef.newBuilder().setUsername("Victim2"));
        if (!pid.isEmpty()) b.setPunishmentId(ByteString.copyFromUtf8(pid));
        return b.build();
    }

    @Test
    void joinReBanIsAStaffLineNotAnAlert() {
        Enforcer e = enforcer();
        String line = e.staffLine(staff(Action.ACTION_BAN, "", "p1"));
        assertNotNull(line);
        String plain = line.replaceAll("§.", "");
        assertEquals("[Thorium] Victim2 tried to join while banned (x-ray)", plain);
        assertFalse(plain.contains("failed"));
        assertNull(e.staffLine(staff(Action.ACTION_BAN, "", "p1")), "once per punishment id");
    }

    @Test
    void issuerLessMuteIsSilent() {
        assertNull(enforcer().staffLine(staff(Action.ACTION_MUTE, "", "p2")));
    }

    @Test
    void staffNoticeOncePerPunishmentAndSeparateFromJoinLine() {
        Enforcer e = enforcer();
        String notice = e.staffLine(staff(Action.ACTION_BAN, "Mod", "p3"));
        assertNotNull(notice);
        assertTrue(notice.replaceAll("§.", "").contains("Mod banned Victim2"), notice);
        assertNull(e.staffLine(staff(Action.ACTION_BAN, "Mod", "p3")));
        assertNotNull(e.staffLine(staff(Action.ACTION_BAN, "", "p3")), "a later join attempt is still shown once");
    }

    @Test
    void joinLineWithoutReason() {
        assertEquals("&8[&cThorium&8] &fSteve &7tried to join while banned", Enforcer.joinBannedLine("Steve", ""));
    }
}
