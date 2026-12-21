package de.omegazirkel.risingworld.ozmap.map;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public class TileWindowTest {
    @Test public void visibleCenterThenOneRingAcrossNegativeCoordinates() {
        var visible = Tile.visible(-64, -64, 128, 128, 4, 0);
        var plan = TileWindow.plan(visible);
        var ordered = new ArrayList<>(plan.requested());
        assertEquals(new Tile(8, 0, -1), ordered.getFirst());
        assertEquals(new HashSet<>(visible), new HashSet<>(ordered.subList(0, 9)));
        assertEquals(25, ordered.size());
        assertEquals(new HashSet<>(Tile.visible(-128, -128, 192, 192, 4, 0)), plan.requested());
    }

    @Test public void returningToAUsesAttachedTilesWithoutRequestingThemAtB() {
        var a = TileWindow.plan(Tile.visible(-140,-90,140,90,4,0));
        var b = TileWindow.plan(Tile.visible(900,600,1180,780,4,0));
        assertTrue(Collections.disjoint(a.visible(), b.requested()));
        var attachedAtB = b.retain(a.visible());
        assertTrue(attachedAtB.containsAll(a.visible()));
        assertTrue(attachedAtB.containsAll(b.visible()));
        assertTrue(attachedAtB.size() <= Tile.LIMIT);
        assertEquals(a.requested(), a.retain(List.of(new Tile(7, 0, 0))));
    }

    @Test public void extendedNavigationBoundsRetainedAndPrefetchedElements() {
        Set<Tile> old = Set.of();
        for (int x = -3000; x < 3000; x += 7) {
            var visible = Tile.visible(x, -100, x + 510, 300, 4, 0);
            var plan = TileWindow.plan(visible);
            old = plan.retain(old);
            assertTrue(old.size() <= Tile.LIMIT);
            assertTrue(old.containsAll(visible));
            assertTrue(old.containsAll(plan.requested()));
        }
        assertTrue(TileWindow.plan(List.of()).retain(old).isEmpty());
    }
}
