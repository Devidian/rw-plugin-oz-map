package de.omegazirkel.risingworld.ozmap.map;

import java.sql.SQLException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import de.omegazirkel.risingworld.tools.db.ReadOnlyWorldDatabase;
import net.risingworld.api.Server;
import net.risingworld.api.objects.Player;

final class PlayerPositions {
    static final int LIMIT = 128;
    static final int READ_LIMIT = 512;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm 'UTC'")
            .withZone(ZoneOffset.UTC);

    record Point(int id, String name, double x, double z, long seen) {
        String tooltip(String online, String last) {
            return name.replace("<", "‹").replace(">", "›") + "\n" +
                    (seen == 0 ? online : last + " " + DATE.format(Instant.ofEpochSecond(seen)));
        }
    }

    static boolean allowed(boolean admin, String pvp) {
        return admin || "false".equalsIgnoreCase(pvp);
    }

    static boolean visible(boolean admin, boolean online, Object permission) {
        return admin || (online && Boolean.TRUE.equals(permission));
    }

    static int color(long seen, long now) {
        if (seen == 0) return 0x47E879FF;
        double days = Math.max(0, now - seen) / 86400.0;
        int red = (int)Math.round(255 * Math.clamp((30 - days) / 16, 0, 1));
        int green = (int)Math.round(255 * Math.max(0, 1 - days / 14));
        return red << 24 | green << 16 | 255;
    }

    static List<Point> collect(int viewer, boolean admin, List<Point> offline) {
        var result = new ArrayList<Point>();
        var connected = new HashSet<Integer>();
        for (Player target : Server.getAllPlayers()) {
            int id = target.getDbID();
            connected.add(id);
            if (id <= 0 || id == viewer || !target.isConnected()) continue;
            if (!visible(admin, true, admin ? null : target.getPermissionValue("info_showdistance", true))) continue;
            var pos = target.getPosition64();
            result.add(new Point(id, target.getName(), pos.x, pos.z, 0));
        }
        if (visible(admin, false, null)) {
            for (Point point : offline)
                if (point.id != viewer && !connected.contains(point.id)) result.add(point);
        }
        return result;
    }

    // Only the read-only SQLite access runs on a worker. No Player or UI objects cross threads.
    static List<Point> read(String path, double x, double z, double width, double height) throws SQLException {
        var points = new ArrayList<Point>();
        try (var connection = ReadOnlyWorldDatabase.open(path);
             var query = connection.prepareStatement("""
                     SELECT id,name,posx,posz,lastseen FROM player
                     WHERE posx BETWEEN ? AND ? AND posz BETWEEN ? AND ?
                     AND id > 0 AND name IS NOT NULL AND lastseen > 0
                     ORDER BY lastseen DESC,id LIMIT ?
                     """)) {
            query.setDouble(1, x - width / 2);
            query.setDouble(2, x + width / 2);
            query.setDouble(3, z - height / 2);
            query.setDouble(4, z + height / 2);
            query.setInt(5, READ_LIMIT);
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    long seen = rows.getLong(5);
                    if (seen > 0 && seen <= 253402300799L)
                        points.add(new Point(rows.getInt(1), rows.getString(2), rows.getDouble(3),
                                rows.getDouble(4), seen));
                }
            }
        }
        return points;
    }
}
