package de.omegazirkel.risingworld.ozmap.map;

import java.util.*;

/** World rectangles are half-open in X/Z. Only clipped pieces may reach the UI. */
final class AreaProjection {
    static final int LIMIT = 128;

    record Box(double left, double south, double right, double north) {
        static Box between(double x, double z, double x2, double z2) {
            if (!Double.isFinite(x) || !Double.isFinite(z) || !Double.isFinite(x2) || !Double.isFinite(z2))
                return null;
            if (x == x2 || z == z2) return null;
            return new Box(Math.min(x, x2), Math.min(z, z2), Math.max(x, x2), Math.max(z, z2));
        }

        Box clip(Box other) {
            double l = Math.max(left, other.left), r = Math.min(right, other.right);
            double s = Math.max(south, other.south), n = Math.min(north, other.north);
            return l < r && s < n ? new Box(l, s, r, n) : null;
        }

        boolean contains(double x, double z) {
            return left <= x && x < right && south <= z && z < north;
        }

        double width() { return right - left; }
        double height() { return north - south; }
    }

    record Region(long id, int priority, String label, Box bounds) {}
    record Piece(Region region, Box box) {}

    static boolean allowed(boolean admin, Object permission) {
        return admin || Boolean.TRUE.equals(permission);
    }

    static String label(boolean admin, boolean visible, String name, String fallback) {
        if ((!admin && !visible) || name == null || name.isBlank()) return fallback;
        return name.replace("<", "‹").replace(">", "›").replace('\n', ' ').replace('\r', ' ');
    }

    static List<Piece> project(List<Region> regions, Box viewport, Exploration exploration) {
        var result = new ArrayList<Piece>();
        var candidates = regions.stream().filter(r -> r.bounds.clip(viewport) != null)
                .sorted(Comparator.comparingInt(Region::priority).reversed().thenComparingLong(Region::id))
                .toList();
        // Bound 64-chunk row lookups even when many large areas cover a mostly unknown world.
        int budget = 65536;
        for (Region region : candidates) {
            Box box = region.bounds.clip(viewport);
            if (exploration == null) result.add(new Piece(region, box));
            else {
                int x0 = (int)Math.floor(box.left / 32), x1 = (int)Math.ceil(box.right / 32);
                int z0 = (int)Math.floor(box.south / 32), z1 = (int)Math.ceil(box.north / 32);
                Map<Span, Integer> previous = Map.of();
                for (int z = z0; z < z1; z++) {
                    budget -= ((x1 - 1) >> 6) - (x0 >> 6) + 1;
                    if (budget < 0) return result;
                    BitSet row = exploration.exploredRow(x0, x1, z);
                    if (row.isEmpty()) {
                        previous = Map.of();
                        continue;
                    }
                    var current = new HashMap<Span, Integer>();
                    for (int bit = row.nextSetBit(0); bit >= 0;) {
                        int end = row.nextClearBit(bit);
                        Span run = new Span(x0 + bit, x0 + end);
                        Integer index = previous.get(run);
                        double south = index == null ? z * 32.0 : result.get(index).box.south;
                        Box strip = new Box(run.start * 32.0, south, run.end * 32.0, (z + 1) * 32.0);
                        var piece = new Piece(region, box.clip(strip));
                        if (index == null) {
                            if (result.size() == LIMIT) return result;
                            index = result.size();
                            result.add(piece);
                        } else result.set(index, piece);
                        current.put(run, index);
                        bit = row.nextSetBit(end);
                    }
                    previous = current;
                }
            }
            if (result.size() == LIMIT) break;
        }
        return result;
    }

    private record Span(int start, int end) {}

    static String tooltip(List<Piece> pieces, double x, double z, boolean admin, String format) {
        var lines = new ArrayList<String>();
        for (Piece piece : pieces) {
            if (!piece.box.contains(x, z)) continue;
            Region region = piece.region;
            lines.add(admin ? format.formatted(region.label, region.id, region.priority) : region.label);
            if (lines.size() == 12) break;
        }
        return String.join("\n", lines);
    }
}
