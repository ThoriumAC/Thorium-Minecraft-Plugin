package ac.thorium.mc.plugin.integration;

import ac.thorium.mc.plugin.command.DurationParser;
import ac.thorium.mc.proto.Action;
import ac.thorium.mc.proto.PlayerRef;
import ac.thorium.mc.proto.Verdict;
import com.google.protobuf.ByteString;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PunishCommandsTest {
    private static Verdict v(Action a, long expires, boolean push, String punishmentId) {
        Verdict.Builder b = Verdict.newBuilder().setAction(a).setStaff(true).setExpiresAtMs(expires).setPush(push)
                .setPlayer(PlayerRef.newBuilder().setUsername("Steve"));
        if (!punishmentId.isEmpty()) b.setPunishmentId(ByteString.copyFromUtf8(punishmentId));
        return b.build();
    }

    @Test
    void rendersPlaceholders() {
        UUID id = UUID.fromString("00000000-0000-0000-0000-000000000001");
        String s = PunishCommands.render("tempban %player% %duration% %reason% -s %uuid% %issuer% %duration_seconds%", "Steve", id,
                "x-ray\nmore", "Mod", 2 * DurationParser.HOUR + 30 * DurationParser.MINUTE, "");
        assertEquals("tempban Steve 2h30m x-ray more -s 00000000-0000-0000-0000-000000000001 Mod 9000", s);
        assertEquals("ban Steve -s", PunishCommands.render("ban %player% %reason% -s", "Steve", null, "", "", 0, ""));
    }

    @Test
    void renderNeutralisesInjectedFlagsAndCodes() {
        String s = PunishCommands.render("litebans:ban %player% %reason% -s", "Steve", null,
                "spam --sender=Console -p\u00a7c red\t\u0000x  \u200B-s", "-Mod", 0, "");
        assertEquals("litebans:ban Steve spam \u2010-sender=Console \u2010pc red x \u2010s -s", s);
        assertFalse(s.contains(" -p") || s.contains(" --") || s.contains("\u00a7"));
        assertEquals("\u2010Mod", PunishCommands.freeText("  -Mod\n"));
        assertEquals("a-b", PunishCommands.freeText("a-b"));
    }

    @Test
    void renderRefusesUnsafePlayerNames() {
        UUID id = UUID.randomUUID();
        assertNull(PunishCommands.render("ban %player%", "Steve -s", id, "", "", 0, ""));
        assertNull(PunishCommands.render("ban %player%", "-s", id, "", "", 0, ""));
        assertNull(PunishCommands.render("ban %player%", "", id, "", "", 0, ""));
        assertNull(PunishCommands.render("ban %player%", "AVeryLongNameOver16", id, "", "", 0, ""));
        assertNull(PunishCommands.render("ban %player%", ".BedrockName", id, "", "", 0, ""));
        assertEquals("ban " + id, PunishCommands.render("ban %uuid%", "Steve_01", id, "", "", 0, ""));
        assertTrue(PunishCommands.validPlayerName("a"));
        assertFalse(PunishCommands.validPlayerName(null));
    }

    @Test
    void timedMuteWithoutTempmuteTemplateIsNotPushed() {
        Map<String, String> cfg = new HashMap<>();
        cfg.put("mute", "mute %player% %reason%");
        PunishCommands pc = PunishCommands.resolve(cfg, null, "", "", "");
        assertEquals("tempmute", pc.keyFor(v(Action.ACTION_MUTE, 5, true, "p1")));
        assertNull(pc.templateFor(v(Action.ACTION_MUTE, 5, true, "p1")), "would become permanent");
        assertEquals("mute %player% %reason%", pc.templateFor(v(Action.ACTION_MUTE, 0, true, "p1")));
    }

    @Test
    void expiringBansNeverRunTheLegacyBanCommand() {
        PunishCommands legacy = PunishCommands.resolve(Collections.<String, String>emptyMap(), null, "", "ban %player% %reason%", "");
        assertNull(legacy.templateFor(v(Action.ACTION_BAN, 5, false, "")), "tempban without push: kick only");
        assertNull(legacy.templateFor(v(Action.ACTION_BAN, 5, true, "p1")), "no tempban template: kick only");
        assertEquals("ban %player% %reason%", legacy.templateFor(v(Action.ACTION_BAN, 0, true, "p1")));

        Map<String, String> cfg = new HashMap<>();
        cfg.put("tempban", "tb %player% %duration%");
        PunishCommands pc = PunishCommands.resolve(cfg, null, "", "ban %player%", "");
        assertEquals("tb %player% %duration%", pc.templateFor(v(Action.ACTION_BAN, 5, true, "p1")));
        assertNull(pc.templateFor(v(Action.ACTION_BAN, 5, true, "")));
        assertNull(pc.templateFor(v(Action.ACTION_BAN, 5, false, "")));
    }

    @Test
    void precedenceExplicitThenLegacyThenPreset() {
        Map<String, String> cfg = new HashMap<>();
        cfg.put("kick", "/mykick %player%");
        PunishCommands pc = PunishCommands.resolve(cfg, PunishCommands.presets("LiteBans"), "LiteBans", "oldban %player%", "");
        assertEquals("mykick %player%", pc.template("kick"));
        assertEquals("oldban %player%", pc.template("ban"));
        assertEquals("litebans:unban %player% -s", pc.template("unban"));
        assertEquals("litebans:tempban %player% %duration% %reason% -s", pc.template("tempban"));
        assertEquals("LiteBans", pc.presetSource());
        assertTrue(PunishCommands.presets("vanilla").isEmpty());
        assertFalse(PunishCommands.presets("Essentials").containsKey("mute"));
    }

    @Test
    void onlyPushedVerdictsRunTemplates() {
        PunishCommands pc = PunishCommands.resolve(Collections.<String, String>emptyMap(), PunishCommands.presets("AdvancedBan"), "AdvancedBan", "", "");
        assertNull(pc.templateFor(v(Action.ACTION_BAN, 0, false, "p1")));
        assertEquals("advancedban:ban %player% %reason%", pc.templateFor(v(Action.ACTION_BAN, 0, true, "p1")));
        assertEquals("advancedban:tempban %player% %duration% %reason%", pc.templateFor(v(Action.ACTION_BAN, 5, true, "p1")));
        assertEquals("advancedban:tempmute %player% %duration% %reason%", pc.templateFor(v(Action.ACTION_MUTE, 5, true, "p1")));
        assertEquals("advancedban:mute %player% %reason%", pc.templateFor(v(Action.ACTION_MUTE, 0, true, "p1")));
        assertNull(pc.templateFor(v(Action.ACTION_FLAG, 0, true, "p1")));
    }

    @Test
    void legacyBanCommandStillRunsWithoutPunishmentId() {
        PunishCommands pc = PunishCommands.resolve(Collections.<String, String>emptyMap(), null, "", "ban %player% %reason%", "pardon %player%");
        assertEquals("ban %player% %reason%", pc.templateFor(v(Action.ACTION_BAN, 0, false, "")));
        assertEquals("pardon %player%", pc.templateFor(v(Action.ACTION_UNBAN, 0, false, "")));
        assertNull(pc.templateFor(v(Action.ACTION_BAN, 0, false, "p1")), "with an id, only the pushed server runs it");
        assertNull(pc.templateFor(v(Action.ACTION_MUTE, 0, false, "")));
        assertEquals("", pc.presetSource());
    }

    @Test
    void canPushOnlyWithATemplateOrPresets() {
        assertFalse(PunishCommands.none().canPush());
        assertFalse(PunishCommands.resolve(Collections.<String, String>emptyMap(), Collections.<String, String>emptyMap(), "", "", "").canPush());
        Map<String, String> one = new HashMap<>();
        one.put("mute", "mute %player%");
        assertTrue(PunishCommands.resolve(one, Collections.<String, String>emptyMap(), "", "", "").canPush());
        assertTrue(PunishCommands.resolve(Collections.<String, String>emptyMap(), PunishCommands.presets("LiteBans"), "LiteBans", "", "").canPush());
        assertFalse(PunishCommands.resolve(Collections.<String, String>emptyMap(), PunishCommands.presets("vanilla"), "vanilla", "", "").canPush());
    }
}
