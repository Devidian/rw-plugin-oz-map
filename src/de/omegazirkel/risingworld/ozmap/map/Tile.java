package de.omegazirkel.risingworld.ozmap.map;

import java.util.*;

/** Content units are blocks. Positive world Z points up. */
record Tile(int level, int x, int z) {
    static final int SIZE = 256;
    static final int LIMIT = 80;

    int chunks() { return 2 << (8 - level); }
    int span() { return 32 * chunks(); }
    int left() { return x * span(); }
    int top() { return -(z + 1) * span(); }

    static List<Tile> visible(double left, double top, double right, double bottom, float zoom, int min) {
        if (!(left < right && top < bottom && zoom > 0) ||
                Math.max(Math.max(Math.abs(left), Math.abs(right)), Math.max(Math.abs(top), Math.abs(bottom))) > 100_000_000)
            return List.of();
        int level = Math.clamp((int)Math.round(8 + Math.log(zoom / 4) / Math.log(2)), min, 8);
        for (; level >= min; level--) {
            int span = new Tile(level, 0, 0).span();
            int x0 = (int)Math.floor(left / span), x1 = (int)Math.ceil(right / span);
            int y0 = (int)Math.floor(top / span), y1 = (int)Math.ceil(bottom / span);
            if ((long)(x1 - x0) * (y1 - y0) > LIMIT) continue;
            List<Tile> tiles = new ArrayList<>();
            for (int y = y0; y < y1; y++)
                for (int x = x0; x < x1; x++) tiles.add(new Tile(level, x, -y - 1));
            return tiles;
        }
        return List.of();
    }
}
