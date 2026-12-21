package de.omegazirkel.risingworld.ozmap.map;

import java.util.*;
import java.util.concurrent.TimeUnit;
import de.omegazirkel.risingworld.ozmap.map.PlayerPositions.Point;

/** Per-view admin-only offline data. Failed reads never extend a sample's lifetime. */
final class PositionCache {
    static final int LIMIT = 1024;
    static final long TTL = TimeUnit.SECONDS.toNanos(30);
    record Window(double x, double z, double width, double height) {
        boolean contains(Point p) {
            return Math.abs(x - p.x()) <= width / 2 && Math.abs(z - p.z()) <= height / 2;
        }

        boolean covers(Window other) {
            return Math.abs(x - other.x) * 2 + other.width <= width
                    && Math.abs(z - other.z) * 2 + other.height <= height;
        }

        Window expanded() { return new Window(x, z, width * 2, height * 2); }
    }

    private record Sample(Point point, long readAt) {}
    private final LinkedHashMap<Integer, Sample> samples = new LinkedHashMap<>();

    void merge(Window window, List<Point> rows, long readAt) {
        // A capped query cannot prove that an omitted player has left this area.
        if (rows.size() < PlayerPositions.READ_LIMIT)
            samples.values().removeIf(sample -> window.contains(sample.point));
        for (Point row : rows) {
            samples.putLast(row.id(), new Sample(row, readAt));
            if (samples.size() > LIMIT) samples.pollFirstEntry();
        }
    }

    List<Point> current(long now) {
        samples.values().removeIf(sample -> now - sample.readAt >= TTL);
        return samples.values().stream().map(Sample::point).toList();
    }

    void remove(int id) { samples.remove(id); }
    void clear() { samples.clear(); }
}
