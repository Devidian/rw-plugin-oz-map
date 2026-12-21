package de.omegazirkel.risingworld.ozmap.map;

import static org.junit.Assert.*;
import static de.omegazirkel.risingworld.ozmap.map.PlayerPositions.*;
import java.sql.*;
import java.util.List;
import org.junit.*;
import org.junit.rules.TemporaryFolder;

public class PlayerPositionsTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @Test public void serverClassificationAndDemotionFailClosed() {
        for (String value : new String[]{"True", null, "", "0", "unknown"}) {
            assertTrue(allowed(true, value));
            assertFalse(allowed(false, value));
        }
        assertTrue(allowed(false, "False"));
    }

    @Test public void logoutAndRevocationRequireNewProof() {
        assertTrue(visible(false, true, true));
        assertFalse(visible(false, true, false));
        assertFalse(visible(false, true, "true"));
        assertFalse(visible(false, true, null));
        assertFalse(visible(false, false, true));
        assertTrue(visible(true, false, null));
        assertFalse(visible(false, false, null));
    }

    @Test public void markerStaysAttachedToNativePanAndKeepsScreenSize() {
        var view = new net.risingworld.api.ui.UIZoomView(4096, 4096);
        var glyph = new net.risingworld.api.ui.UIElement();
        MapOverlay.attachMarker(view, glyph);
        view.setView(1024, 512, 2);
        view.setView(512, 2048, 4);
        assertTrue(view.getChilds().contains(glyph));
        assertTrue(view.isKeepingScreenSize(glyph));
    }

    @Test public void absenceGradientAndTooltip() {
        long now = 1800000000, day = 86400;
        assertEquals(0x47E879FF, color(0, now));
        assertEquals(0xFFFF00FF, color(now, now));
        assertEquals(0xFF8000FF, color(now - 7 * day, now));
        assertEquals(0xFF0000FF, color(now - 14 * day, now));
        assertEquals(0x800000FF, color(now - 22 * day, now));
        assertEquals(0x000000FF, color(now - 30 * day, now));
        assertEquals(0x000000FF, color(now - 50 * day, now));
        assertEquals("Jo\nLast 1970-01-02 00:00 UTC", new Point(1,"Jo",0,0,day).tooltip("Online","Last"));
    }

    @Test public void projectionMatchesOwnHoverOnlyInExploredChunks() throws Exception {
        var record = new Exploration(tmp.getRoot().toPath(), 7);
        record.visit(-1, 1, 0);
        for (int width : new int[]{64, 128, 256}) {
            assertEquals(MapOverlay.projectHover(-12, 16, width, width),
                    MapOverlay.projectPlayer(record, -12, 48, 0, -32, width, width));
            assertEquals(MapOverlay.projectHover(0, 0, width, width),
                    MapOverlay.projectPlayer(record, -12, 48, -12, -48, width, width));
        }
        assertNull(MapOverlay.projectPlayer(record, 0, 48, 0, -32, 128, 128));
        assertNull(MapOverlay.projectPlayer(record, -12, 48, 90, -32, 128, 128));
    }

    @Test public void offlineQueryUsesViewportAndRejectsMissingTimestamps() throws Exception {
        String path = tmp.newFile("Player.db").getPath();
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + path); var sql = db.createStatement()) {
            sql.execute("CREATE TABLE player(id INTEGER,name TEXT,posx REAL,posz REAL,lastseen INTEGER)");
            sql.execute("INSERT INTO player VALUES(1,'Jo',-1,4,123),(2,'Out',50,4,234),(3,'Unknown',0,4,NULL)");
        }
        assertEquals(List.of(new Point(1,"Jo",-1,4,123)), read(path, 0, 4, 10, 10));
        assertThrows(SQLException.class, () -> read(path + ".missing", 0, 0, 10, 10));
    }
}
