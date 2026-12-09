package ac.thorium.mc.plugin.config;

import ac.thorium.mc.plugin.command.TakeOver;
import ac.thorium.mc.plugin.integration.PunishCommands;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class PluginConfig {
    public final String gatewayUrl;
    public final String serverToken;

    public final String serverName;
    public final int flushIntervalMs;
    public final boolean enforce;
    public final boolean mitigate;
    public final String banCommand;
    public final String unbanCommand;
    public final String alertFormat;
    public final String devSessionToken;
    public final int entityRadius;
    public final TakeOver takeOver;
    public final Map<String, String> punishCommands;
    public final boolean punishPresets;
    public final Messages messages;
    public final ac.thorium.mc.plugin.enforce.MutedCommands muteBlockedCommands;

    private PluginConfig(String gatewayUrl, String serverToken, String serverName, int flushIntervalMs, boolean enforce, boolean mitigate, String banCommand, String unbanCommand,
                         String alertFormat, String devSessionToken, int entityRadius, TakeOver takeOver, Map<String, String> punishCommands,
                         boolean punishPresets, Messages messages, ac.thorium.mc.plugin.enforce.MutedCommands muteBlockedCommands) {
        this.gatewayUrl = gatewayUrl; this.serverToken = serverToken; this.serverName = serverName; this.flushIntervalMs = flushIntervalMs;
        this.enforce = enforce; this.mitigate = mitigate; this.banCommand = banCommand; this.unbanCommand = unbanCommand; this.alertFormat = alertFormat;
        this.devSessionToken = devSessionToken; this.entityRadius = entityRadius; this.takeOver = takeOver;
        this.punishCommands = punishCommands; this.punishPresets = punishPresets; this.messages = messages;
        this.muteBlockedCommands = muteBlockedCommands;
    }

    public static PluginConfig from(ConfigurationSection c) {
        String url = c.getString("gateway-url", "https://gateway.thorium.ac").trim();
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        int flush = Math.max(25, Math.min(1000, c.getInt("flush-interval-ms", 75)));
        Map<String, String> punish = new LinkedHashMap<>();
        ConfigurationSection pc = c.getConfigurationSection("punish-commands");
        boolean presets = true;
        if (pc != null) {
            presets = pc.getBoolean("presets", true);
            for (String k : PunishCommands.KEYS) {
                String v = pc.getString(k, "");
                if (v != null && !v.trim().isEmpty()) punish.put(k, v.trim());
            }
        }
        return new PluginConfig(
                url,
                c.getString("server-token", "").trim(),
                c.getString("server-name", "").trim(),
                flush,
                c.getBoolean("enforce", true),
                c.getBoolean("mitigate", true),
                c.getString("ban-command", "").trim(),
                c.getString("unban-command", "").trim(),
                c.getString("alert-format", "&8[&cThorium&8] &f%player% &7failed &e%check% &7(VL %vl%, %confidence%%)"),
                c.getString("dev.session-token", "").trim(),
                Math.max(4, Math.min(32, c.getInt("entity-radius", 12))),
                TakeOver.parse(c.getString("commands.take-over", "auto")),
                Collections.unmodifiableMap(punish),
                presets,
                Messages.from(c.getConfigurationSection("messages")),
                new ac.thorium.mc.plugin.enforce.MutedCommands(c.isList("mute-blocked-commands")
                        ? c.getStringList("mute-blocked-commands") : ac.thorium.mc.plugin.enforce.MutedCommands.DEFAULTS));
    }

    public boolean isConfigured() { return !serverToken.isEmpty() || !devSessionToken.isEmpty(); }

    public boolean usesNetworkToken() { return serverToken.startsWith("org_"); }

    public boolean needsServerName() { return usesNetworkToken() && serverName.isEmpty(); }
    public boolean useBanCommand() { return !banCommand.isEmpty() || punishCommands.containsKey("ban"); }
    public boolean useUnbanCommand() { return !unbanCommand.isEmpty() || punishCommands.containsKey("unban"); }

    public PunishCommands resolvePunishCommands(String bridge) {
        return PunishCommands.resolve(punishCommands, punishPresets ? PunishCommands.presets(bridge) : null, bridge, banCommand, unbanCommand);
    }
}
