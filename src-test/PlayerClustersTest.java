package de.omegazirkel.risingworld.ozmap.map;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import de.omegazirkel.risingworld.ozmap.map.PlayerPositions.Point;
import de.omegazirkel.risingworld.ozmap.map.PositionCache.Window;

public class PlayerClustersTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();
    private final Window view = new Window(0, 0, 100, 100);
    private final Point first = new Point(1, "Jo", 1, 1, 100);
    private final Point second = new Point(2, "Lee", 8, 1, 0);
    private Exploration visited;

    @Before public void setup() throws Exception {
        visited = new Exploration(tmp.getRoot().toPath(), 5);
        visited.visit(0, 0, 0);
    }

    @Test public void radiusIsMeasuredInPixelsAndAnchorIsStable() {
        var points = List.of(second, first);
        var groups = PlayerClusters.group(points, visited, view, 5);
        assertEquals(1, groups.size());
        assertEquals(first, groups.getFirst().anchor);
        assertEquals(2, PlayerClusters.group(points, visited, view, 6).size());
        assertEquals(0x47E879FF, groups.getFirst().color(200));
        assertEquals("1 online · 1 offline\nJo\nLee · Online",
                groups.getFirst().tooltip("Online", "Last", "%d online · %d offline"));
    }

    @Test public void unknownAndOffscreenPlayersCannotContributeNamesCountsOrColors() {
        var unknown = new Point(3, "Private", -1, 1, 0);
        var recent = new Point(4, "Recent", 2, 1, 200);
        var groups = PlayerClusters.group(List.of(first, recent, unknown, second),
                visited, new Window(1, 1, 6, 6), 1);
        assertEquals(1, groups.size());
        var group = groups.getFirst();
        assertEquals(List.of(first, recent), group.members);
        assertEquals(0, group.online);
        assertEquals(0xFFFF00FF, group.color(200));
        assertFalse(group.tooltip("Online", "Last", "%d/%d").contains("Private"));
    }

    @Test public void adjacentReadsKeepPreviousPositionsAndReplaceMovedIds() {
        var cache = new PositionCache();
        var adjacent = new Window(100, 0, 100, 100);
        assertTrue(view.expanded().covers(new Window(50, 0, 100, 100)));
        assertFalse(view.expanded().covers(adjacent));
        cache.merge(view, List.of(first), 0);
        var other = new Point(5, "Max", 90, 1, 120);
        cache.merge(adjacent, List.of(other), 1);
        assertEquals(List.of(first, other), cache.current(2));
        var moved = new Point(1, "Jo", 98, 1, 130);
        cache.merge(adjacent, List.of(other, moved), 3);
        assertEquals(List.of(other, moved), cache.current(4));
        cache.remove(1);
        assertEquals(List.of(other), cache.current(5));
        cache.merge(adjacent, List.of(), 6);
        assertTrue(cache.current(7).isEmpty());
    }

    @Test public void staleSamplesExpireWithoutRefreshAndViewsAreIsolated() {
        var cache = new PositionCache();
        cache.merge(view, List.of(first), 0);
        assertTrue(new PositionCache().current(0).isEmpty());
        assertEquals(List.of(first), cache.current(PositionCache.TTL - 1));
        assertTrue(cache.current(PositionCache.TTL).isEmpty());
        cache.merge(view, List.of(first), 1);
        cache.clear();
        assertTrue(cache.current(2).isEmpty());
    }

    @Test public void cappedReadsRetainUnreportedPlayersButBoundMemory() {
        var cache = new PositionCache();
        for (int batch = 0; batch < 3; batch++) {
            var rows = new ArrayList<Point>();
            for (int i = 1; i <= PlayerPositions.READ_LIMIT; i++)
                rows.add(new Point(batch * PlayerPositions.READ_LIMIT + i, "Jo", 1, 1, 123));
            cache.merge(view, rows, batch);
        }
        var result = cache.current(4);
        assertEquals(PositionCache.LIMIT, result.size());
        assertEquals(PlayerPositions.READ_LIMIT + 1, result.getFirst().id());
    }
}
