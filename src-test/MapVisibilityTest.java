package de.omegazirkel.risingworld.ozmap.map;

import static org.junit.Assert.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;

public class MapVisibilityTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();
    private Exploration visited;

    @Before public void setup() throws Exception {
        visited = new Exploration(tmp.getRoot().toPath(), 1);
    }

    @Test public void restrictedPlayerCannotForceFullEvenWithForgedClick() {
        var mode = new MapVisibility(visited, false);
        assertFalse(mode.allowed(false));
        mode.update(false, true);
        assertSame(visited, mode.mask());
    }

    @Test public void adminCanInspectFullTerrainWithoutDiscoveringIt() {
        var mode = new MapVisibility(visited, false);
        assertTrue(mode.allowed(true));
        assertFalse(mode.full());
        mode.update(true, true);
        assertNull(mode.mask());
        visited.visit(-1, 0, 0);
        mode.update(false, false);
        assertSame(visited, mode.mask());
        assertTrue(mode.mask().explored(-1, 0));
        assertFalse(mode.mask().explored(0, 0));
        mode.update(true, false);
        assertFalse(mode.full());
    }

    @Test public void fullServerAllowsPersonalModeAndIsolatesSessions() {
        var mode = new MapVisibility(visited, true);
        assertTrue(mode.allowed(false));
        assertTrue(mode.full());
        mode.update(false, true);
        mode.update(true, false);
        mode.update(false, false);
        assertSame(visited, mode.mask());
        assertTrue(new MapVisibility(visited, true).full());
        mode.update(false, true);
        assertTrue(mode.full());
    }
}
