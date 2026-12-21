package de.omegazirkel.risingworld.ozmap.map;

import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** Game-thread only. Ownership moves between a visible slot and this bounded pool. */
final class TileCache<T> {
    static final long TTL = TimeUnit.MINUTES.toNanos(5);

    // mask is the immutable snapshot used to render this tile. Null means full visibility.
    record Key(int player, TileSource source, Tile tile, boolean satellite, BitSet mask) {}
    record Entry<T>(T texture, long loaded) {}

    private final LinkedHashMap<Key, Entry<T>> idle = new LinkedHashMap<>();
    private final int limit;
    private final LongSupplier clock;
    private final Consumer<T> dispose;

    TileCache(int limit, LongSupplier clock, Consumer<T> dispose) {
        this.limit = limit;
        this.clock = clock;
        this.dispose = dispose;
    }

    Entry<T> take(Key key) {
        Entry<T> entry = idle.remove(key);
        if (entry == null || clock.getAsLong() - entry.loaded() < TTL) return entry;
        dispose.accept(entry.texture());
        return null;
    }

    void recycle(Key key, Entry<T> entry) {
        if (clock.getAsLong() - entry.loaded() >= TTL) {
            dispose.accept(entry.texture());
            return;
        }
        Entry<T> previous = idle.putLast(key, entry);
        if (previous != null) dispose.accept(previous.texture());
        if (idle.size() > limit) dispose.accept(idle.pollFirstEntry().getValue().texture());
    }

    void prune() {
        long now = clock.getAsLong();
        removeWhere((key, entry) -> now - entry.loaded() >= TTL);
    }

    void forget(int player) {
        removeWhere((key, entry) -> key.player() == player);
    }

    void clear() {
        removeWhere((key, entry) -> true);
    }

    private void removeWhere(java.util.function.BiPredicate<Key, Entry<T>> remove) {
        var iterator = idle.entrySet().iterator();
        while (iterator.hasNext()) {
            var item = iterator.next();
            if (remove.test(item.getKey(), item.getValue())) {
                iterator.remove();
                dispose.accept(item.getValue().texture());
            }
        }
    }
}
