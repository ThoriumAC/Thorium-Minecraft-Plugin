package ac.thorium.mc.plugin.enforce;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class MutedCommandsTest {
    @Test
    void matchesBaseLabelIncludingNamespaces() {
        MutedCommands m = MutedCommands.defaults();
        assertTrue(m.blocks("/msg Bob hi"));
        assertTrue(m.blocks("/TELL Bob hi"));
        assertTrue(m.blocks("/minecraft:tell Bob hi"));
        assertTrue(m.blocks("/essentials:msg Bob hi"));
        assertTrue(m.blocks("/me waves"));
        assertTrue(m.blocks("/r"));
        assertTrue(m.blocks("msg Bob"));
        assertFalse(m.blocks("/msgtoggle"));
        assertFalse(m.blocks("/help msg"));
        assertFalse(m.blocks("/"));
        assertFalse(m.blocks(""));
        assertFalse(m.blocks(null));
    }

    @Test
    void configuredLabelsAreNormalised() {
        MutedCommands m = new MutedCommands(Arrays.asList("/Mail", "essentials:tpa", "", null));
        assertTrue(m.blocks("/mail read"));
        assertTrue(m.blocks("/tpa Bob"));
        assertFalse(m.blocks("/msg Bob"));
        assertEquals(2, m.labels().size());
        assertTrue(new MutedCommands(null).labels().isEmpty());
    }
}
