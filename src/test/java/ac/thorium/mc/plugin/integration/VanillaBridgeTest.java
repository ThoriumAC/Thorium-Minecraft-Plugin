package ac.thorium.mc.plugin.integration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VanillaBridgeTest {
    @Test
    void stripsSectionAndAmpersandCodes() {
        assertEquals("Hacking bad", VanillaBridge.stripColours("§cHacking &l&4bad"));
        assertEquals("hex", VanillaBridge.stripColours("&#FF00AAhex"));
        assertEquals("Tom & Jerry", VanillaBridge.stripColours("Tom & Jerry"));
        assertEquals("", VanillaBridge.stripColours(null));
    }

    @Test
    void issuerIsCleanedAndConsoleNamed() {
        assertEquals("Mod", VanillaBridge.issuer("§aMod"));
        assertEquals("Console", VanillaBridge.issuer("&7CONSOLE"));
        assertEquals("Console", VanillaBridge.issuer("Server"));
        assertEquals("", VanillaBridge.issuer("(Unknown)"));
        assertEquals("", VanillaBridge.issuer(null));
    }

}
