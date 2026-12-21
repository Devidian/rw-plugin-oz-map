package de.omegazirkel.risingworld.ozmap.map;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** One world folder, one atomic file per player, 64x64 chunks per sparse region. */
final class Exploration {
    private static final int MAGIC = 0x4f5a4d01;
    private record Region(int x, int z) {}
    private final Map<Region, BitSet> regions = new HashMap<>();
    private final Path file;
    private boolean dirty;

    Exploration(Path directory, int id) throws IOException {
        if (id <= 0) throw new IllegalArgumentException("Invalid player id");
        file = directory.resolve(id + ".bin");
        if (Files.notExists(file)) return;
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            if (in.readInt() != MAGIC) throw new IOException("Unknown map format");
            int count = in.readInt();
            if (count < 0 || Files.size(file) != 8L + count * 520L) throw new IOException("Invalid region count");
            for (int i = 0; i < count; i++) {
                Region region = new Region(in.readInt(), in.readInt());
                byte[] bytes = new byte[512];
                in.readFully(bytes);
                regions.put(region, BitSet.valueOf(bytes));
            }
        }
    }

    private static int index(int x, int z) {
        return (z & 63) * 64 + (x & 63);
    }

    boolean visit(int x, int z, int radius) {
        if (radius < 0 || radius > 5) throw new IllegalArgumentException("Radius outside 0..5");
        boolean changed = false;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int cx = x + dx, cz = z + dz;
                Region region = new Region(cx >> 6, cz >> 6);
                BitSet bits = regions.computeIfAbsent(region, ignored -> new BitSet());
                int bit = index(cx, cz);
                if (!bits.get(bit)) {
                    bits.set(bit);
                    dirty = changed = true;
                }
            }
        }
        return changed;
    }

    boolean explored(double x, double z) {
        int cx = (int)Math.floor(x / 32), cz = (int)Math.floor(z / 32);
        BitSet bits = regions.get(new Region(cx >> 6, cz >> 6));
        return bits != null && bits.get(index(cx, cz));
    }

    // Row offsets are relative to the requested left edge, including across X zero.
    BitSet exploredRow(int left, int right, int z) {
        BitSet row = new BitSet();
        for (int x = left; x < right;) {
            int width = Math.min(right - x, 64 - (x & 63));
            BitSet region = regions.get(new Region(x >> 6, z >> 6));
            if (region != null) {
                int start = index(x, z);
                for (int bit = region.nextSetBit(start); bit >= 0 && bit < start + width;) {
                    int end = Math.min(region.nextClearBit(bit), start + width);
                    row.set(x - left + bit - start, x - left + end - start);
                    bit = region.nextSetBit(end);
                }
            }
            x += width;
        }
        return row;
    }

    // Snapshot only intersecting rows. Worker threads never access mutable player state.
    BitSet mask(Tile tile) {
        int n = tile.chunks(), x = tile.x() * n, z = tile.z() * n;
        BitSet mask = new BitSet();
        for (int dz = 0; dz < n; dz += 64) {
            for (int dx = 0; dx < n; dx += 64) {
                BitSet region = regions.get(new Region((x + dx) >> 6, (z + dz) >> 6));
                if (region == null) continue;
                int width = Math.min(64, n);
                for (int row = 0; row < width; row++) {
                    int start = index(x + dx, z + dz + row);
                    for (int bit = region.nextSetBit(start); bit >= 0 && bit < start + width;
                            bit = region.nextSetBit(bit + 1)) {
                        mask.set((dz + row) * n + dx + bit - start);
                    }
                }
            }
        }
        return mask;
    }

    void flush() throws IOException {
        if (!dirty) return;
        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
            out.writeInt(MAGIC);
            out.writeInt(regions.size());
            for (var entry : regions.entrySet()) {
                out.writeInt(entry.getKey().x());
                out.writeInt(entry.getKey().z());
                out.write(Arrays.copyOf(entry.getValue().toByteArray(), 512));
            }
        }
        Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        dirty = false;
    }

    static void erase(Path directory, int id) throws IOException {
        Files.deleteIfExists(directory.resolve(id + ".bin.tmp"));
        Files.deleteIfExists(directory.resolve(id + ".bin"));
    }
}
