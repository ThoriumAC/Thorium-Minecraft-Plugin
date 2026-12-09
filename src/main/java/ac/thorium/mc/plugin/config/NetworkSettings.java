package ac.thorium.mc.plugin.config;

import ac.thorium.mc.proto.NetworkConfig;

public final class NetworkSettings {
    private volatile NetworkConfig current;

    public void apply(NetworkConfig c) { current = c; }

    public boolean sendIps() { NetworkConfig c = current; return c != null && c.getSendIps(); }

    public boolean advancedAnalytics() { NetworkConfig c = current; return c != null && c.getAdvancedAnalytics(); }

    public boolean reportsEnabled() { NetworkConfig c = current; return c != null && c.getReportsEnabled(); }

    public boolean storeChat() { NetworkConfig c = current; return c != null && c.getStoreChat(); }

    public static final String DEFAULT_KICK_MESSAGE = "&cKicked by Thorium anti-cheat\n&7%reason%";
    public static final String DEFAULT_MUTE_MESSAGE = "&cYou are muted.\n&7%reason%";
    public static final String DEFAULT_TEMPBAN_MESSAGE = "&cDetected by Thorium Anti-Cheat\n&7%reason%\n&7Expires: %expires%";
    public static final String DEFAULT_WARN_MESSAGE = "&eWarning: &f%reason%";

    public String kickMessage() { NetworkConfig c = current; return c == null || c.getKickMessage().isEmpty() ? DEFAULT_KICK_MESSAGE : c.getKickMessage(); }

    public String banMessage(String fallback) { NetworkConfig c = current; return c == null || c.getBanMessage().isEmpty() ? fallback : c.getBanMessage(); }

    public String tempbanMessage() {
        NetworkConfig c = current;
        if (c != null && !c.getTempbanMessage().isEmpty()) return c.getTempbanMessage();
        if (c != null && !c.getBanMessage().isEmpty()) return c.getBanMessage() + "\n&7Expires: %expires%";
        return DEFAULT_TEMPBAN_MESSAGE;
    }

    public String muteMessage() { NetworkConfig c = current; return c == null || c.getMuteMessage().isEmpty() ? DEFAULT_MUTE_MESSAGE : c.getMuteMessage(); }

    public String warnMessage() { NetworkConfig c = current; return c == null || c.getWarnMessage().isEmpty() ? DEFAULT_WARN_MESSAGE : c.getWarnMessage(); }
}
