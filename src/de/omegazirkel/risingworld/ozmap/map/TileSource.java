package de.omegazirkel.risingworld.ozmap.map;

import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.BitSet;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Schema 6 publication. Metadata cannot redirect requests outside the configured server directory. */
record TileSource(URI root, boolean satellite, Object generation) {
    TileSource(URI root, boolean satellite) { this(root, satellite, null); }

    static TileSource local(Object generation) throws IOException {
        if (generation == null) throw new IOException("Missing local renderer");
        return open(URI.create("local:" + NATIVE_ROOT), generation);
    }
    private static final String NATIVE_ROOT = "/plugins/oz---map-renderer/";
    private static final String PATTERN = "{z}/{x}/{y}.png";

    static URI directory(String value) {
        String url = value.strip();
        for (String suffix : new String[]{"/metadata.json", "/" + PATTERN})
            if (url.endsWith(suffix)) url = url.substring(0, url.length() - suffix.length());
        URI base = URI.create(url.endsWith("/") ? url : url + "/");
        if (!("https".equalsIgnoreCase(base.getScheme()) || "http".equalsIgnoreCase(base.getScheme()))
                || base.getHost() == null || base.getUserInfo() != null || base.getQuery() != null
                || base.getFragment() != null || !base.normalize().equals(base))
            throw new IllegalArgumentException("Invalid map URL");
        return base;
    }

    static TileSource open(URI base) throws IOException {
        return open(base, null);
    }

    private static TileSource open(URI base, Object generation) throws IOException {
        byte[] metadata = generation == null ? read(base.resolve("metadata.json"), 65536)
                : de.omegazirkel.risingworld.tools.bridge.MapTileBridge.read(generation, "metadata.json");
        var json = JsonParser.parseString(new String(metadata,
                StandardCharsets.UTF_8)).getAsJsonObject();
        String id = json.get("serverId").getAsString();
        boolean nativeRoute = NATIVE_ROOT.equals(base.getPath());
        String prefix = nativeRoute ? NATIVE_ROOT + "tile?path=" : "/" + id + "/";
        if (json.get("schemaVersion").getAsInt() != 6 || json.get("chunkSize").getAsInt() != 32
                || json.get("tileSize").getAsInt() != Tile.SIZE || json.get("nativeTileSizeChunks").getAsInt() != 2
                || json.get("pixelsPerBlock").getAsInt() != 4 || json.get("nativeZoom").getAsInt() != 8
                || json.get("minZoom").getAsInt() != 0 || (!nativeRoute && !base.getPath().endsWith(prefix))
                || !(prefix + PATTERN).equals(json.get("tileUrl").getAsString()))
            throw new IOException("Unsupported renderer metadata");
        return new TileSource(base, json.has("satelliteTileUrl")
                && (prefix + "satellite/" + PATTERN).equals(json.get("satelliteTileUrl").getAsString()), generation);
    }

    private static byte[] read(URI uri, int limit) throws IOException {
        HttpURLConnection connection = (HttpURLConnection)uri.toURL().openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(2500);
        connection.setReadTimeout(3500);
        long deadline = System.nanoTime() + 6_000_000_000L;
        try {
            if (connection.getResponseCode() != 200 || connection.getContentLengthLong() > limit)
                throw new IOException("Missing or oversized resource");
            try (InputStream input = connection.getInputStream()) {
                var out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                for (int n; (n = input.read(buffer)) != -1;) {
                    if (out.size() + n > limit || System.nanoTime() > deadline || Thread.currentThread().isInterrupted())
                        throw new IOException("Request budget exceeded");
                    out.write(buffer, 0, n);
                }
                return out.toByteArray();
            }
        } finally {
            connection.disconnect();
        }
    }

    private BufferedImage image(String path) throws IOException {
        byte[] bytes = generation != null
                ? de.omegazirkel.risingworld.tools.bridge.MapTileBridge.read(generation, path)
                : read(root.resolve(NATIVE_ROOT.equals(root.getPath()) ? "tile?path=" + path : path), 512 * 1024);
        var reader = ImageIO.getImageReadersByFormatName("png").next();
        try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            reader.setInput(stream);
            if (reader.getWidth(0) != Tile.SIZE || reader.getHeight(0) != Tile.SIZE)
                throw new IOException("Wrong tile dimensions");
            return reader.read(0);
        } finally {
            reader.dispose();
        }
    }

    byte[] render(Tile tile, boolean useSatellite, BitSet mask) throws IOException {
        String path = tile.level() + "/" + tile.x() + "/" + tile.z() + ".png";
        BufferedImage lod = null, photo = null;
        if (useSatellite && satellite) {
            try { photo = image("satellite/" + path); }
            catch (IOException missing) { /* Fall back to terrain. */ }
        }
        try { lod = image(path); }
        catch (IOException missing) { if (photo == null) throw missing; }
        BufferedImage result = new BufferedImage(Tile.SIZE, Tile.SIZE, BufferedImage.TYPE_INT_ARGB);
        var g = result.createGraphics();
        try {
            if (lod != null) g.drawImage(lod, 0, 0, null);
            if (photo != null) g.drawImage(photo, 0, 0, null);
        } finally {
            g.dispose();
        }
        if (mask != null) conceal(result, tile.chunks(), mask);
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(result, "png", bytes);
        return bytes.toByteArray();
    }

    static void conceal(BufferedImage image, int chunks, BitSet known) {
        // At level zero a pixel covers four chunks. Clear all channels if any is unknown.
        for (int y = 0; y < Tile.SIZE; y++) {
            int z = (Tile.SIZE - 1 - y) * chunks / Tile.SIZE;
            for (int x = 0; x < Tile.SIZE; x++) {
                int bit = z * chunks + x * chunks / Tile.SIZE;
                if (!known.get(bit) || (chunks > Tile.SIZE && (!known.get(bit + 1)
                        || !known.get(bit + chunks) || !known.get(bit + chunks + 1))))
                    image.setRGB(x, y, 0);
            }
        }
    }
}
