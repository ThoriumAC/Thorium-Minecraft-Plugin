package ac.thorium.mc.plugin.command;

import org.junit.jupiter.api.Test;

import static ac.thorium.mc.plugin.command.DurationParser.*;
import static org.junit.jupiter.api.Assertions.*;

class DurationParserTest {
    @Test
    void parsesUnitsAndCompounds() {
        assertEquals(30 * MINUTE, parse("30m"));
        assertEquals(DAY + 2 * HOUR, parse("1d2h"));
        assertEquals(WEEK, parse("1w"));
        assertEquals(MONTH, parse("1mo"));
        assertEquals(YEAR, parse("1y"));
        assertEquals(45 * SECOND, parse("45s"));
        assertEquals(2 * HOUR + 30 * MINUTE, parse("2H30M"));
    }

    @Test
    void permanentIsZero() {
        assertEquals(0, parse("perm"));
        assertEquals(0, parse("permanent"));
    }

    @Test
    void rejectsJunk() {
        for (String s : new String[]{null, "", "abc", "10", "m", "1x", "0m", "-5m", "1d-2h", "99999999999d", "1000y"}) {
            assertEquals(INVALID, parse(s), s);
            assertFalse(isDuration(s));
        }
    }

    @Test
    void printsHumanAndCompact() {
        assertEquals("2h 30m", human(2 * HOUR + 30 * MINUTE));
        assertEquals("1d", human(DAY + 5 * MINUTE));
        assertEquals("permanent", human(0));
        assertEquals("2h30m", compact(2 * HOUR + 30 * MINUTE));
        assertEquals("7d", compact(7 * DAY - 2 * SECOND));
        assertEquals("1d2h3m", compact(DAY + 2 * HOUR + 3 * MINUTE));
        assertEquals("", compact(0));
        assertEquals("30s", compact(30 * SECOND));
        assertEquals("0s", elapsed(10));
    }
}
