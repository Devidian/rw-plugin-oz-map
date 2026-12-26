package de.omegazirkel.risingworld.ozmap.map;

import static org.junit.Assert.*;
import java.util.*;
import de.omegazirkel.risingworld.tools.bridge.MapTileBridge;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import com.sun.net.httpserver.HttpServer;
import org.junit.*;
import org.junit.rules.TemporaryFolder;

public class MapFoundationTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void localRequiresApprovalAndRetainsManualUrl() throws Exception {
        var settings = de.omegazirkel.risingworld.ozmap.PluginSettings.getInstance(new de.omegazirkel.risingworld.OZMap());
        Path path = temp.newFile("settings.world.json").toPath();
        Files.writeString(path, "{\"mapTileUrl\":\"\"}");
        settings.initSettings(path.toString());
        assertFalse(settings.localSource());
        assertTrue(settings.selectSource("local"));
        assertTrue(settings.selectSource("automatic"));
        assertTrue(settings.localSource());
        Files.writeString(path, "{\"mapTileUrl\":\"https://tiles.example/world/\"}");
        settings.initSettings(path.toString());
        assertEquals("https://tiles.example/world/", settings.externalSource());
        assertTrue(settings.selectSource("local"));
        assertTrue(settings.externalSource().isEmpty());
        assertTrue(settings.selectSource("automatic"));
        assertEquals("https://tiles.example/world/", settings.externalSource());
        assertFalse(settings.localSource());
        assertFalse(settings.selectSource("bogus"));
    }

    @Test public void nativeZoomKeepsCenterAndClampsScale() {
        int origin = MapOverlay.ORIGIN;
        var view = new net.risingworld.api.ui.UIZoomView(2 * origin, 2 * origin);
        view.setClampToContent(false);
        view.setZoomLimits(1f / 16, 8);
        for (int i = 0; i < 100; i++) {
            view.setView(origin - 64.5f, origin + 32.25f, 20);
            assertEquals(8, view.getZoom(), 0);
            view.setZoom(.001f);
            assertEquals(1f / 16, view.getZoom(), 0);
            assertEquals(-64.5, view.getCenterX() - origin, 0);
            assertEquals(-32.25, origin - view.getCenterY(), 0);
        }
    }

    @Test public void markerHoverTracksZoomAndInvertedWorldZ() {
        assertEquals(new MapOverlay.HoverPoint(59, 51.25f), MapOverlay.projectHover(0, 0, 100, 50));
        assertEquals(new MapOverlay.HoverPoint(39, 28.625f), MapOverlay.projectHover(-25, 12.5, 100, 50));
        assertEquals(new MapOverlay.HoverPoint(19, 6), MapOverlay.projectHover(-25, 12.5, 50, 25));
        assertNull(MapOverlay.projectHover(51, 0, 100, 50));
        assertNull(MapOverlay.projectHover(0, -26, 100, 50));
        assertNull(MapOverlay.projectHover(0, 0, 0, 0));
    }

    @Test public void revisedViewportKeepsCenterAndToolbarClearAtCommonResolutions() {
        for (int[] screen : new int[][]{{1024,768},{1280,720},{1920,1080},{2560,1440},{3440,1440},{3840,2160}}) {
            var layout = MapOverlay.Layout.measure(screen[0], screen[1]);
            assertEquals(layout.panelWidth() * .8, layout.viewportWidth(), .01);
            assertEquals(layout.panelHeight() * .905, layout.viewportHeight(), .01);
            assertTrue(2 * layout.buttonWidth() + layout.scopeWidth() + 16 + layout.cornerGap() < layout.viewportWidth());
            assertTrue(layout.panelWidth() * .01f + layout.cornerGap() >= 17.99f);
            assertTrue(layout.buttonHeight() <= .06 * layout.panelHeight());
            assertTrue(layout.panelHeight() * .035 >= 19);
            for (float zoom : new float[]{.0625f, 1, 4, 8}) {
                double w = layout.viewportWidth() / zoom, h = layout.viewportHeight() / zoom;
                assertEquals(new MapOverlay.HoverPoint(99, 96.5f), MapOverlay.projectHover(w/2, -h/2, w, h));
                var tiles = Tile.visible(-64-w/2, 32-h/2, -64+w/2, 32+h/2, zoom, 0);
                assertTrue(tiles.getFirst().left() <= -64-w/2 && tiles.getFirst().top() <= 32-h/2);
                assertTrue(tiles.getLast().left() + tiles.getLast().span() >= -64+w/2);
                assertTrue(tiles.getLast().top() + tiles.getLast().span() >= 32+h/2);
            }
        }
    }

    @Test public void signedBoundariesAndPan() {
        assertEquals(List.of(new Tile(8, -1, 0)), Tile.visible(-64, -64, 0, 0, 4, 0));
        assertEquals(List.of(new Tile(8, 0, -1)), Tile.visible(0, 0, 64, 64, 4, 0));
        assertEquals(4, Tile.visible(-.1, -.1, .1, .1, 4, 0).size());
        for (int i = -5000; i <= 5000; i++) {
            var tiles = Tile.visible(i, -i, i + 3840, -i + 2160, 1, 0);
            assertTrue(tiles.size() <= Tile.LIMIT && !tiles.isEmpty());
            assertTrue(tiles.getFirst().left() <= i && tiles.getFirst().top() <= -i);
            assertTrue(tiles.getLast().left() + tiles.getLast().span() >= i + 3840);
        }
        assertTrue(Tile.visible(-1e20, 0, 1, 1, 1, 0).isEmpty());
    }

    @Test public void squareScansCrossRegionAndWorldBoundaries() throws Exception {
        Path dir = temp.newFolder().toPath();
        for (int radius = 0; radius <= 5; radius++) {
            int id = radius + 1;
            var progress = new Exploration(dir, id);
            assertTrue(progress.visit(-64, 0, radius));
            assertFalse(progress.visit(-64, 0, radius));
            progress.flush();
            var restored = new Exploration(dir, id);
            int count = 0;
            for (int x = -2; x <= -1; x++)
                for (int z = -1; z <= 0; z++) count += restored.mask(new Tile(3, x, z)).cardinality();
            assertEquals((2 * radius + 1) * (2 * radius + 1), count);
            assertTrue(new Exploration(dir.resolve("other"), id).mask(new Tile(8, -32, 0)).isEmpty());
            assertTrue(new Exploration(dir, 99).mask(new Tile(8, -32, 0)).isEmpty());
        }
        Exploration.erase(dir, 1);
        Exploration.erase(dir, 1);
        assertTrue(new Exploration(dir, 1).mask(new Tile(8, -32, 0)).isEmpty());
        assertFalse(new Exploration(dir, 2).mask(new Tile(8, -32, 0)).isEmpty());
    }

    @Test public void failedPersistenceCanRetryAndCorruptionFailsClosed() throws Exception {
        Path dir = temp.newFolder().toPath();
        Exploration progress = new Exploration(dir, 1);
        progress.visit(-1, -1, 0);
        Path conflict = Files.createDirectory(dir.resolve("1.bin.tmp"));
        assertThrows(IOException.class, progress::flush);
        Files.delete(conflict);
        progress.flush();
        assertTrue(new Exploration(dir, 1).mask(new Tile(8, -1, -1)).get(3));
        Files.writeString(dir.resolve("1.bin"), "bad");
        assertThrows(IOException.class, () -> new Exploration(dir, 1));
    }

    @Test public void coarsePixelsRequireEveryChunk() {
        var image = new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0,255,-1);
        image.setRGB(1,255,-1);
        BitSet known = new BitSet();
        for (int i : new int[]{0,1,512,513,2,3,514}) known.set(i);
        TileSource.conceal(image, 512, known);
        assertEquals(-1, image.getRGB(0,255));
        assertEquals(0, image.getRGB(1,255));
    }

    @Test public void metadataAndSatelliteGaps() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var responses = new java.util.concurrent.ConcurrentHashMap<String,byte[]>();
        server.createContext("/", exchange -> {
            try (exchange) {
                byte[] bytes = responses.get(exchange.getRequestURI().toString());
                if (bytes == null) exchange.sendResponseHeaders(404,-1);
                else {
                    exchange.sendResponseHeaders(200,bytes.length);
                    exchange.getResponseBody().write(bytes);
                }
            }
        });
        server.start();
        try {
            var uri = TileSource.directory("http://127.0.0.1:" + server.getAddress().getPort() + "/test/{z}/{x}/{y}.png");
            assertThrows(IOException.class, () -> TileSource.open(uri));
            responses.put("/test/metadata.json", """
                {"schemaVersion":6,"serverId":"test","tileSize":256,"chunkSize":32,"pixelsPerBlock":4,
                "nativeTileSizeChunks":2,"nativeZoom":8,"minZoom":0,"tileUrl":"/test/{z}/{x}/{y}.png",
                "satelliteTileUrl":"/test/satellite/{z}/{x}/{y}.png"}
                """.getBytes());
            TileSource source = TileSource.open(uri);
            Tile tile = new Tile(8,-1,0);
            assertTrue(source.satellite());
            assertThrows(IOException.class, () -> source.render(tile,true,null));
            BufferedImage image = new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
            image.setRGB(0,255,-1);
            image.setRGB(0,0,-1);
            responses.put("/test/8/-1/0.png", png(image));
            String nativeRoot = "/plugins/oz---map-renderer/";
            responses.put(nativeRoot + "metadata.json", new String(responses.get("/test/metadata.json"))
                    .replace("/test/", nativeRoot + "tile?path=").getBytes());
            responses.put(nativeRoot + "tile?path=8/-1/0.png", png(image));
            var local = TileSource.open(uri.resolve(nativeRoot));
            assertTrue(local.satellite());
            assertNotNull(local.render(tile, true, null));
            BitSet mask = new BitSet();
            mask.set(0);
            Runnable unregister = MapTileBridge.register(path -> {
                byte[] result = responses.get(nativeRoot + (path.equals("metadata.json") ? path : "tile?path=" + path));
                if (result == null) throw new FileNotFoundException(path);
                return result;
            }, () -> false);
            TileSource internal;
            try {
                internal = TileSource.local(MapTileBridge.identity());
                assertArrayEquals(local.render(tile, true, mask), internal.render(tile, true, mask));
                assertArrayEquals(local.render(tile, false, null), internal.render(tile, false, null));
            } finally { unregister.run(); }
            assertThrows(IOException.class, () -> internal.render(tile, false, null));
            var fallback = ImageIO.read(new ByteArrayInputStream(source.render(tile,true,mask)));
            assertEquals(-1, fallback.getRGB(0,255));
            assertEquals(0, fallback.getRGB(0,0));
            image.setRGB(0,255,0xff00ff00);
            image.setRGB(0,0,0);
            responses.put("/test/satellite/8/-1/0.png", png(image));
            var composite = ImageIO.read(new ByteArrayInputStream(source.render(tile,true,null)));
            assertEquals(0xff00ff00,composite.getRGB(0,255));
            assertEquals(-1,composite.getRGB(0,0));
            assertThrows(IllegalArgumentException.class, () -> TileSource.directory("file:///etc/"));
        } finally {
            server.stop(0);
        }
    }

    private static byte[] png(BufferedImage image) throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(image,"png",out);
        return out.toByteArray();
    }
}
