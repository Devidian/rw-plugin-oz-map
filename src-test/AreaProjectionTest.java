package de.omegazirkel.risingworld.ozmap.map;

import static org.junit.Assert.*;
import static de.omegazirkel.risingworld.ozmap.map.AreaProjection.*;
import java.util.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;

public class AreaProjectionTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();
    private final Box view = new Box(-120, -120, 120, 120);
    private final Region base = new Region(1, 0, "Base", Box.between(80, 80, -80, -80));

    @Test public void accessAndHiddenNamesFailClosed() {
        assertTrue(allowed(true, null));
        assertTrue(allowed(false, true));
        assertFalse(allowed(false, false));
        assertFalse(allowed(false, null));
        assertFalse(allowed(false, "true"));
        assertEquals("Area", label(false, false, "Secret", "Area"));
        assertEquals("Secret", label(true, false, "Secret", "Area"));
        assertEquals("‹tag›", label(false, true, "<tag>", "Area"));
    }

    @Test public void signedReversedCoordinatesAndViewportEdges() {
        assertEquals(new Box(-80, -80, 80, 80), base.bounds());
        assertNull(Box.between(0, 0, Double.NaN, 1));
        assertNull(Box.between(1, 0, 1, 1));
        assertNull(base.bounds().clip(new Box(80, 0, 90, 8)));
        var cropped = new Box(-40.25, -6.75, 4, 12);
        assertEquals(cropped, project(List.of(base), cropped, null).getFirst().box());
    }

    @Test public void unexploredHolesHaveNeitherGeometryNorTooltip() throws Exception {
        var known = new Exploration(tmp.getRoot().toPath(), 3);
        assertTrue(project(List.of(base), view, known).isEmpty());
        known.visit(-1, -1, 0);
        known.visit(-1, 0, 0);
        known.visit(1, 0, 0);
        var pieces = project(List.of(base), view, known);
        assertEquals(List.of(new Piece(base, new Box(-32, -32, 0, 32)),
                new Piece(base, new Box(32, 0, 64, 32))), pieces);
        assertEquals("", tooltip(pieces, 0, 0, false, ""));
        assertEquals("Base", tooltip(pieces, -0.01, 0, false, ""));
        assertEquals("", tooltip(pieces, 64, 0, false, ""));
        assertTrue(project(List.of(base), view, new Exploration(tmp.getRoot().toPath(), 4)).isEmpty());
    }

    @Test public void overlapUsesPriorityAndReflectsChanges() {
        var top = new Region(2, 10, "Top", new Box(-5, -5, 5, 5));
        var both = project(List.of(base, top), view, null);
        assertEquals("Top\nBase", tooltip(both, 0, 0, false, ""));
        assertEquals("Top 2 10\nBase 1 0", tooltip(both, 0, 0, true, "%s %d %d"));
        var changed = new Region(2, 1, "Changed", new Box(8, 8, 10, 10));
        var updated = project(List.of(changed), view, null);
        assertEquals("", tooltip(updated, 0, 0, false, ""));
        assertEquals("Changed", tooltip(updated, 9, 9, false, ""));
        assertTrue(project(List.of(), view, null).isEmpty());
    }

    @Test public void sparseLargeAreaKeepsDistantRowsAndMergesAcrossRegions() throws Exception {
        var known = new Exploration(tmp.getRoot().toPath(), 6);
        for (int x : new int[]{-65, -64, -1, 0, 63, 64}) known.visit(x, 490, 0);
        var large = new Box(-16000, -16000, 16000, 16000);
        var pieces = project(List.of(new Region(9, 0, "Large", large)), large, known);
        assertEquals(List.of(new Box(-2080, 15680, -2016, 15712),
                new Box(-32, 15680, 32, 15712), new Box(2016, 15680, 2080, 15712)),
                pieces.stream().map(Piece::box).toList());
    }

    @Test public void limitsVisiblePieces() {
        assertEquals(LIMIT, project(Collections.nCopies(300, base), view, null).size());
    }
}
