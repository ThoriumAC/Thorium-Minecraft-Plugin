package ac.thorium.mc.plugin.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PluginConfigTest {
    private static PluginConfig load(String yaml) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(yaml);
        return PluginConfig.from(y);
    }

    @Test
    void defaultsWhenKeysMissing() throws Exception {
        PluginConfig c = load("server-token: abc\n");
        assertEquals("https://gateway.thorium.ac", c.gatewayUrl);
        assertEquals(75, c.flushIntervalMs);
        assertTrue(c.enforce);
        assertFalse(c.useBanCommand());
        assertTrue(c.isConfigured());
        assertEquals("", c.devSessionToken);
    }

    @Test
    void trailingSlashStrippedAndValuesRead() throws Exception {
        PluginConfig c = load("gateway-url: 'http://localhost:3100/'\nflush-interval-ms: 40\nenforce: false\nban-command: 'ban %player% %reason%'\ndev:\n  session-token: dev\n");
        assertEquals("http://localhost:3100", c.gatewayUrl);
        assertEquals(40, c.flushIntervalMs);
        assertFalse(c.enforce);
        assertTrue(c.useBanCommand());
        assertEquals("dev", c.devSessionToken);
        assertTrue(c.isConfigured());
    }

    @Test
    void flushIntervalClamped() throws Exception {
        assertEquals(25, load("flush-interval-ms: 1\n").flushIntervalMs);
        assertEquals(1000, load("flush-interval-ms: 5000\n").flushIntervalMs);
    }

    @Test
    void unconfiguredWithoutTokens() throws Exception {
        assertFalse(load("gateway-url: x\n").isConfigured());
    }

    @Test
    void moderationDefaults() throws Exception {
        PluginConfig c = load("server-token: abc\n");
        assertEquals(ac.thorium.mc.plugin.command.TakeOver.AUTO, c.takeOver);
        assertTrue(c.punishCommands.isEmpty());
        assertTrue(c.punishPresets);
        assertEquals(Messages.DEFAULT_OFFLINE, c.messages.offline);
        assertEquals(Messages.DEFAULT_TIMEOUT, c.messages.timeout);
        assertTrue(c.resolvePunishCommands("").templates().isEmpty());
        assertEquals("litebans:ban %player% %reason% -s", c.resolvePunishCommands("LiteBans").template("ban"));
    }

    @Test
    void muteBlockedCommands() throws Exception {
        assertTrue(load("server-token: abc\n").muteBlockedCommands.blocks("/essentials:msg Bob hi"));
        ac.thorium.mc.plugin.enforce.MutedCommands c = load("mute-blocked-commands: [tpa, '/Mail']\n").muteBlockedCommands;
        assertTrue(c.blocks("/tpa Bob"));
        assertTrue(c.blocks("/mail send Bob"));
        assertFalse(c.blocks("/msg Bob"));
        assertTrue(load("mute-blocked-commands: []\n").muteBlockedCommands.labels().isEmpty());
    }

    @Test
    void moderationValuesRead() throws Exception {
        PluginConfig c = load("commands:\n  take-over: never\n"
                + "punish-commands:\n  presets: false\n  tempban: 'tb %player% %duration%'\n  mute: ''\n"
                + "ban-command: 'ban %player%'\n"
                + "messages:\n  offline: 'down'\n");
        assertEquals(ac.thorium.mc.plugin.command.TakeOver.NEVER, c.takeOver);
        assertEquals("tb %player% %duration%", c.punishCommands.get("tempban"));
        assertFalse(c.punishCommands.containsKey("mute"));
        assertFalse(c.punishPresets);
        assertEquals("down", c.messages.offline);
        assertEquals(Messages.DEFAULT_TIMEOUT, c.messages.timeout);
        ac.thorium.mc.plugin.integration.PunishCommands pc = c.resolvePunishCommands("LiteBans");
        assertEquals("ban %player%", pc.template("ban"), "legacy ban-command is the ban template");
        assertNull(pc.template("mute"), "presets off");
        assertTrue(c.useBanCommand());
    }
}
