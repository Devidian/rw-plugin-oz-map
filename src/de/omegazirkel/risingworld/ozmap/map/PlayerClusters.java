package de.omegazirkel.risingworld.ozmap.map;

import java.util.*;
import de.omegazirkel.risingworld.ozmap.map.PlayerPositions.Point;

/** Input has already passed the viewer's live permission checks. */
final class PlayerClusters {
    static final int RADIUS = 35;

    static final class Group {
        final Point anchor;
        final List<Point> members = new ArrayList<>();
        int online;
        long newest;

        Group(Point anchor) { this.anchor = anchor; }

        void add(Point point) {
            members.add(point);
            if (point.seen() == 0) online++;
            newest = Math.max(newest, point.seen());
        }

        int color(long now) {
            return PlayerPositions.color(online > 0 ? 0 : newest, now);
        }

        String tooltip(String onlineLabel, String last, String summary) {
            if (members.size() == 1) return anchor.tooltip(onlineLabel, last);
            var text = new StringBuilder(summary.formatted(online, members.size() - online));
            for (Point member : members.subList(0, Math.min(12, members.size()))) {
                text.append("\n").append(member.name().replace("<", "‹").replace(">", "›"));
                if (member.seen() == 0) text.append(" · ").append(onlineLabel);
            }
            if (members.size() > 12) text.append("\n+").append(members.size() - 12);
            return text.toString();
        }
    }

    static List<Group> group(List<Point> authorized, Exploration visited, PositionCache.Window viewport,
            float zoom) {
        var groups = new ArrayList<Group>();
        double radius = RADIUS / (double)zoom;
        // A stable member anchors each group inside a known chunk, even near fog boundaries.
        var candidates = authorized.stream().filter(viewport::contains)
                .filter(p -> visited.explored(p.x(), p.z()))
                .sorted(Comparator.comparingInt(Point::id)).toList();
        for (Point p : candidates) {
            Group nearest = null;
            double best = radius * radius;
            for (Group group : groups) {
                double dx = group.anchor.x() - p.x(), dz = group.anchor.z() - p.z();
                double distance = dx * dx + dz * dz;
                if (distance <= best) {
                    best = distance;
                    nearest = group;
                }
            }
            if (nearest == null) {
                nearest = new Group(p);
                groups.add(nearest);
            }
            nearest.add(p);
        }
        groups.sort(Comparator.comparingInt((Group g) -> g.online).reversed()
                .thenComparing(Comparator.comparingInt((Group g) -> g.members.size()).reversed()));
        return groups;
    }
}
