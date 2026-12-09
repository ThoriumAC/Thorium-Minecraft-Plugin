package ac.thorium.mc.plugin.enforce;

import ac.thorium.mc.proto.Verdict;

public final class EnforcementDecision {
    private EnforcementDecision() {}

    public static Outcome decide(Verdict v, boolean enforce, boolean pushCommand) {
        if (v.getShadow()) return Outcome.LOG_ONLY;
        boolean staff = v.getStaff();
        if (staff) enforce = true;
        switch (v.getAction()) {
            case ACTION_FLAG: return Outcome.STAFF_ALERT;
            case ACTION_KICK: return enforce ? (pushCommand ? Outcome.KICK_COMMAND : Outcome.KICK) : Outcome.STAFF_ALERT;
            case ACTION_BAN: return enforce ? (pushCommand ? Outcome.BAN_COMMAND : Outcome.BAN_KICK) : Outcome.STAFF_ALERT;
            case ACTION_UNBAN:
                if (!staff) return Outcome.LOG_ONLY;
                return pushCommand ? Outcome.UNBAN_COMMAND : Outcome.UNBAN_LOCAL;
            case ACTION_MUTE: return staff ? Outcome.MUTE : Outcome.LOG_ONLY;
            case ACTION_UNMUTE: return staff ? Outcome.UNMUTE : Outcome.LOG_ONLY;
            case ACTION_WARN:
                if (!staff) return Outcome.LOG_ONLY;
                return pushCommand ? Outcome.WARN_COMMAND : Outcome.WARN_PLAYER;
            case UNRECOGNIZED:
            default: return Outcome.LOG_ONLY;
        }
    }

    public static boolean notifiesStaff(Outcome o) { return o != Outcome.LOG_ONLY; }

    public static boolean isPunishment(Outcome o) { return o != Outcome.LOG_ONLY && o != Outcome.STAFF_ALERT; }
}
