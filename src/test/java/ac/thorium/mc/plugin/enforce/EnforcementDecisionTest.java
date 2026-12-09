package ac.thorium.mc.plugin.enforce;

import ac.thorium.mc.proto.Action;
import ac.thorium.mc.proto.Verdict;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnforcementDecisionTest {
    private static Verdict v(Action a, boolean staff) {
        return Verdict.newBuilder().setAction(a).setStaff(staff).build();
    }

    @Test
    void automaticVerdictsOnlyAlertWhenEnforcementIsOff() {
        assertEquals(Outcome.STAFF_ALERT, EnforcementDecision.decide(v(Action.ACTION_KICK, false), false, false));
        assertEquals(Outcome.STAFF_ALERT, EnforcementDecision.decide(v(Action.ACTION_BAN, false), false, true));
    }

    @Test
    void staffVerdictsEnforceRegardless() {
        assertEquals(Outcome.KICK, EnforcementDecision.decide(v(Action.ACTION_KICK, true), false, false));
        assertEquals(Outcome.KICK_COMMAND, EnforcementDecision.decide(v(Action.ACTION_KICK, true), false, true));
        assertEquals(Outcome.BAN_KICK, EnforcementDecision.decide(v(Action.ACTION_BAN, true), false, false));
        assertEquals(Outcome.BAN_COMMAND, EnforcementDecision.decide(v(Action.ACTION_BAN, true), false, true));
    }

    @Test
    void unbansAreStaffOnlyAndPreferTheCommand() {
        assertEquals(Outcome.UNBAN_LOCAL, EnforcementDecision.decide(v(Action.ACTION_UNBAN, true), false, false));
        assertEquals(Outcome.UNBAN_COMMAND, EnforcementDecision.decide(v(Action.ACTION_UNBAN, true), false, true));
        assertEquals(Outcome.LOG_ONLY, EnforcementDecision.decide(v(Action.ACTION_UNBAN, false), true, false));
    }

    @Test
    void muteAndUnmuteAreStaffOnly() {
        assertEquals(Outcome.MUTE, EnforcementDecision.decide(v(Action.ACTION_MUTE, true), false, false));
        assertEquals(Outcome.MUTE, EnforcementDecision.decide(v(Action.ACTION_MUTE, true), false, true));
        assertEquals(Outcome.UNMUTE, EnforcementDecision.decide(v(Action.ACTION_UNMUTE, true), false, false));
        assertEquals(Outcome.LOG_ONLY, EnforcementDecision.decide(v(Action.ACTION_MUTE, false), true, false));
        assertEquals(Outcome.LOG_ONLY, EnforcementDecision.decide(v(Action.ACTION_UNMUTE, false), true, false));
    }

    @Test
    void staffWarnIsShownToThePlayerAutomaticWarnIsNot() {
        assertEquals(Outcome.WARN_PLAYER, EnforcementDecision.decide(v(Action.ACTION_WARN, true), false, false));
        assertEquals(Outcome.WARN_COMMAND, EnforcementDecision.decide(v(Action.ACTION_WARN, true), false, true));
        assertEquals(Outcome.LOG_ONLY, EnforcementDecision.decide(v(Action.ACTION_WARN, false), true, false));
    }

    @Test
    void unrecognizedActionIsLogOnly() {
        Verdict future = Verdict.newBuilder().setActionValue(99).setStaff(true).build();
        assertEquals(Action.UNRECOGNIZED, future.getAction());
        assertEquals(Outcome.LOG_ONLY, EnforcementDecision.decide(future, true, true));
        assertFalse(EnforcementDecision.isPunishment(Outcome.LOG_ONLY));
        assertFalse(EnforcementDecision.isPunishment(Outcome.STAFF_ALERT));
        assertTrue(EnforcementDecision.isPunishment(Outcome.MUTE));
    }

    @Test
    void shadowStillWins() {
        Verdict shadow = Verdict.newBuilder().setAction(Action.ACTION_BAN).setStaff(true).setShadow(true).build();
        assertEquals(Outcome.LOG_ONLY, EnforcementDecision.decide(shadow, true, false));
    }
}
