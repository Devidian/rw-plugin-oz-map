package de.omegazirkel.risingworld.ozmap.map;

import java.util.*;

/** Visible tiles first, then one ring. Older textures may stay attached in unused slots. */
record TileWindow(List<Tile> visible, Set<Tile> requested) {
    static TileWindow plan(List<Tile> visible) {
        if (visible.isEmpty()) return new TileWindow(List.of(), Set.of());
        // Tile.visible emits the rectangle in row-major order, from north-west.
        Tile first = visible.getFirst(), last = visible.getLast();
        double cx = (first.x() + last.x()) * .5;
        double cz = (first.z() + last.z()) * .5;
        Comparator<Tile> distance = Comparator.comparingDouble(t ->
                (t.x() - cx) * (t.x() - cx) + (t.z() - cz) * (t.z() - cz));
        var order = new LinkedHashSet<Tile>();
        visible.stream().sorted(distance).forEachOrdered(order::add);
        if (order.size() < Tile.LIMIT) {
            var ring = new ArrayList<Tile>();
            for (int x = first.x() - 1; x <= last.x() + 1; x++) {
                for (int z = last.z() - 1; z <= first.z() + 1; z++) {
                    if (x < first.x() || x > last.x() || z < last.z() || z > first.z())
                        ring.add(new Tile(first.level(), x, z));
                }
            }
            ring.stream().sorted(distance).limit(Tile.LIMIT - order.size()).forEachOrdered(order::add);
        }
        return new TileWindow(visible, Collections.unmodifiableSet(order));
    }

    // Only keep already rendered textures at this exact level; never request distant tiles.
    Set<Tile> retain(Iterable<Tile> mostRecentFirst) {
        Set<Tile> keep = new HashSet<>(requested);
        if (visible.isEmpty()) return keep;
        for (Tile tile : mostRecentFirst) {
            if (keep.size() >= Tile.LIMIT) break;
            if (tile.level() == visible.getFirst().level()) keep.add(tile);
        }
        return keep;
    }
}
