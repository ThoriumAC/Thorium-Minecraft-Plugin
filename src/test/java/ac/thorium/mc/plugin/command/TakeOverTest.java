package ac.thorium.mc.plugin.command;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TakeOverTest {
    @Test
    void autoOnlyTakesUnownedNames() {
        assertTrue(TakeOver.AUTO.shouldRegister(null, "Thorium"));
        assertTrue(TakeOver.AUTO.shouldRegister("Thorium", "Thorium"));
        assertFalse(TakeOver.AUTO.shouldRegister("LiteBans", "Thorium"));
    }

    @Test
    void alwaysAndNever() {
        assertTrue(TakeOver.ALWAYS.shouldRegister("LiteBans", "Thorium"));
        assertFalse(TakeOver.NEVER.shouldRegister(null, "Thorium"));
    }

}
