package ac.thorium.mc.plugin.command;

import ac.thorium.mc.proto.ModAction;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class ModerationArgsTest {
    private static ModerationArgs p(ModAction a, String... args) { return ModerationArgs.parse(a, args); }

    @Test
    void banTakesOptionalReason() {
        ModerationArgs a = p(ModAction.MOD_ACTION_BAN, "Steve", "x-ray", "mod");
        assertTrue(a.ok());
        assertEquals("Steve", a.target);
        assertEquals("x-ray mod", a.reason);
        assertEquals(ModerationArgs.Error.USAGE, p(ModAction.MOD_ACTION_BAN).error);
    }

    @Test
    void tempbanNeedsAPositiveDuration() {
        assertEquals(DurationParser.DAY, p(ModAction.MOD_ACTION_TEMPBAN, "S", "1d", "r").durationMs);
        assertEquals(ModerationArgs.Error.USAGE, p(ModAction.MOD_ACTION_TEMPBAN, "S").error);
        assertEquals(ModerationArgs.Error.BAD_DURATION, p(ModAction.MOD_ACTION_TEMPBAN, "S", "perm").error);
        assertEquals("soon", p(ModAction.MOD_ACTION_TEMPBAN, "S", "soon").badInput);
    }

    @Test
    void muteDurationIsOptional() {
        ModerationArgs timed = p(ModAction.MOD_ACTION_MUTE, "S", "30m", "spam");
        assertEquals(30 * DurationParser.MINUTE, timed.durationMs);
        assertEquals("spam", timed.reason);
        ModerationArgs perm = p(ModAction.MOD_ACTION_MUTE, "S", "spam", "again");
        assertEquals(0, perm.durationMs);
        assertEquals("spam again", perm.reason);
        assertEquals(0, p(ModAction.MOD_ACTION_MUTE, "S", "perm").durationMs);
    }

    @Test
    void warnNeedsAReasonAndHistoryAPage() {
        assertEquals(ModerationArgs.Error.USAGE, p(ModAction.MOD_ACTION_WARN, "S").error);
        assertEquals(3, p(ModAction.MOD_ACTION_HISTORY, "S", "3").page);
        assertEquals(ModerationArgs.Error.BAD_PAGE, p(ModAction.MOD_ACTION_HISTORY, "S", "x").error);
        assertEquals(ModerationArgs.Error.BAD_PAGE, p(ModAction.MOD_ACTION_HISTORY, "S", "0").error);
    }

    @Test
    void offlineTargetsMustBeANameOrUuid() {
        assertTrue(ModerationArgs.validOfflineTarget("Steve_01"));
        assertTrue(ModerationArgs.validOfflineTarget("069a79f4-44e9-4726-a5be-fca90e38aaf5"));
        assertTrue(ModerationArgs.validOfflineTarget("069a79f444e94726a5befca90e38aaf5"));
        assertFalse(ModerationArgs.validOfflineTarget("Steve -s"));
        assertFalse(ModerationArgs.validOfflineTarget("-s"));
        assertFalse(ModerationArgs.validOfflineTarget("Seventeen_chars_x"));
        assertFalse(ModerationArgs.validOfflineTarget("St\u00a7eve"));
        assertFalse(ModerationArgs.validOfflineTarget(""));
        assertFalse(ModerationArgs.validOfflineTarget(null));
    }

    @Test
    void tabCompletesNamesThenDurations() {
        assertEquals(Arrays.asList("alex", "Anna"), ModerationCommand.complete(ModAction.MOD_ACTION_BAN, new String[]{"a"}, Arrays.asList("Steve", "Anna", "alex")));
        assertEquals(Arrays.asList("1h", "1d", "7d", "30d", "perm"), ModerationCommand.complete(ModAction.MOD_ACTION_MUTE, new String[]{"S", ""}, Collections.<String>emptyList()));
        assertEquals(Arrays.asList("1h", "1d"), ModerationCommand.complete(ModAction.MOD_ACTION_TEMPBAN, new String[]{"S", "1"}, Collections.<String>emptyList()));
        assertFalse(ModerationCommand.complete(ModAction.MOD_ACTION_TEMPBAN, new String[]{"S", "p"}, Collections.<String>emptyList()).contains("perm"));
        assertTrue(ModerationCommand.complete(ModAction.MOD_ACTION_BAN, new String[]{"S", ""}, Collections.<String>emptyList()).isEmpty());
    }
}
