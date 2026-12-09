package ac.thorium.mc.plugin.config;

import org.bukkit.configuration.ConfigurationSection;

public final class Messages {
    public static final String DEFAULT_OFFLINE = "&cThorium is offline. Try again shortly.";
    public static final String DEFAULT_TIMEOUT = "&cThorium did not respond. Try again.";
    public static final String DEFAULT_NO_PERMISSION = "&cNo permission.";
    public static final String DEFAULT_USAGE = "&7Usage: &f/%command% %usage%";
    public static final String DEFAULT_BAD_DURATION = "&cInvalid duration '&f%input%&c'. Examples: 30m, 1d2h, 1w, 1mo, perm";
    public static final String DEFAULT_BAD_PAGE = "&cInvalid page '&f%input%&c'.";
    public static final String DEFAULT_DONE = "&aDone.";
    public static final String DEFAULT_FAILED = "&cThat did not work.";
    public static final String DEFAULT_UNMUTED = "&aYou can chat again.";
    public static final String DEFAULT_BAD_PLAYER = "&cInvalid player '&f%input%&c'. Use a username or UUID.";
    public static final String DEFAULT_STAFF_NOTIFY = "&8[&cThorium&8] &f%issuer% &7%action% &f%player%&7: %reason%";

    public final String offline, timeout, noPermission, usage, badDuration, badPage, done, failed, unmuted, staffNotify, badPlayer;

    private Messages(String offline, String timeout, String noPermission, String usage, String badDuration, String badPage,
                     String done, String failed, String unmuted, String staffNotify, String badPlayer) {
        this.offline = offline; this.timeout = timeout; this.noPermission = noPermission; this.usage = usage; this.badDuration = badDuration;
        this.badPage = badPage; this.done = done; this.failed = failed; this.unmuted = unmuted; this.staffNotify = staffNotify;
        this.badPlayer = badPlayer;
    }

    public static Messages defaults() {
        return new Messages(DEFAULT_OFFLINE, DEFAULT_TIMEOUT, DEFAULT_NO_PERMISSION, DEFAULT_USAGE, DEFAULT_BAD_DURATION, DEFAULT_BAD_PAGE,
                DEFAULT_DONE, DEFAULT_FAILED, DEFAULT_UNMUTED, DEFAULT_STAFF_NOTIFY, DEFAULT_BAD_PLAYER);
    }

    public static Messages from(ConfigurationSection s) {
        if (s == null) return defaults();
        return new Messages(
                s.getString("offline", DEFAULT_OFFLINE),
                s.getString("timeout", DEFAULT_TIMEOUT),
                s.getString("no-permission", DEFAULT_NO_PERMISSION),
                s.getString("usage", DEFAULT_USAGE),
                s.getString("invalid-duration", DEFAULT_BAD_DURATION),
                s.getString("invalid-page", DEFAULT_BAD_PAGE),
                s.getString("done", DEFAULT_DONE),
                s.getString("failed", DEFAULT_FAILED),
                s.getString("unmuted", DEFAULT_UNMUTED),
                s.getString("staff-notify", DEFAULT_STAFF_NOTIFY),
                s.getString("invalid-player", DEFAULT_BAD_PLAYER));
    }
}
