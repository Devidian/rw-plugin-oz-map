package de.omegazirkel.risingworld.ozmap.map;

import static org.junit.Assert.*;
import java.net.URI;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

public class TileCacheTest {
    private long now;
    private final List<String> disposed = new ArrayList<>();
    private final TileCache<String> cache = new TileCache<>(2, () -> now, disposed::add);
    private final TileSource source = new TileSource(URI.create("https://tiles.example/world/"), true);
    private final Tile tile = new Tile(8, -1, 0);
    private final TileCache.Key a = new TileCache.Key(1, source, tile, false, null);
    private final TileCache.Key b = new TileCache.Key(1, source, new Tile(8, 0, 0), false, null);

    @Test public void panBackReusesTextureWithoutRenewingLifetime() {
        var original = new TileCache.Entry<>("A", now);
        cache.recycle(a, original);
        now = TimeUnit.MINUTES.toNanos(5) - 1;
        cache.recycle(b, new TileCache.Entry<>("B", now));
        assertSame(original, cache.take(a));
        assertNull(cache.take(a));
        cache.recycle(a, original);
        now++;
        assertNull(cache.take(a));
        assertEquals(List.of("A"), disposed);
        assertEquals("B", cache.take(b).texture());
    }

    @Test public void separatesPlayersLayersSourcesZoomAndExploration() {
        BitSet known = BitSet.valueOf(new long[]{1});
        var key = new TileCache.Key(1, source, tile, false, known);
        cache.recycle(key, new TileCache.Entry<>("restricted", now));
        assertNull(cache.take(a));
        assertNull(cache.take(new TileCache.Key(2, source, tile, false, known)));
        assertNull(cache.take(new TileCache.Key(1, source, tile, true, known)));
        assertNull(cache.take(new TileCache.Key(1, source, new Tile(7,-1,0), false, known)));
        assertNull(cache.take(new TileCache.Key(1, new TileSource(URI.create("https://other.example/"), true),
                tile, false, known)));
        assertNull(cache.take(new TileCache.Key(1, source, tile, false, BitSet.valueOf(new long[]{3}))));
        assertEquals("restricted", cache.take(new TileCache.Key(1, source, tile, false,
                BitSet.valueOf(new long[]{1}))).texture());
    }

    @Test public void evictsOldestAndDisposesOnDisconnectExpiryAndShutdown() {
        var other = new TileCache.Key(2, source, tile, false, null);
        cache.recycle(a, new TileCache.Entry<>("A", now));
        cache.recycle(b, new TileCache.Entry<>("B", now));
        cache.recycle(a, cache.take(a));
        cache.recycle(other, new TileCache.Entry<>("other", now));
        assertNull(cache.take(b));
        cache.forget(1);
        assertEquals(List.of("B", "A"), disposed);
        now = TileCache.TTL;
        cache.prune();
        cache.recycle(a, new TileCache.Entry<>("stale", 0));
        cache.recycle(a, new TileCache.Entry<>("new", now));
        cache.clear();
        cache.clear();
        assertEquals(List.of("B", "A", "other", "stale", "new"), disposed);
    }
}
