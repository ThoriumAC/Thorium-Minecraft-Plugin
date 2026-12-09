package ac.thorium.mc.plugin.enforce;

public enum Outcome {
    LOG_ONLY, STAFF_ALERT,
    KICK, KICK_COMMAND,
    BAN_KICK, BAN_COMMAND,
    UNBAN_LOCAL, UNBAN_COMMAND,
    MUTE, UNMUTE,
    WARN_PLAYER, WARN_COMMAND
}
