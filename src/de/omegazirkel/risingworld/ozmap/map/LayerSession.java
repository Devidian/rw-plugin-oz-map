package de.omegazirkel.risingworld.ozmap.map;

import java.util.*;
import java.util.function.Consumer;
import de.omegazirkel.risingworld.tools.bridge.MapLayers;
import de.omegazirkel.risingworld.tools.bridge.MapLayers.*;
import net.risingworld.api.objects.Player;
import static de.omegazirkel.risingworld.ozmap.map.AreaProjection.*;

/** One viewer. No cross-player content cache. Only visible geometry leaves this adapter. */
final class LayerSession {
    private static final Set<String> CLUSTERED_LAYERS = Set.of(
            "shop:traders", "marketplace:criers", "service-npc:services", "stargate:gates");
    private record Selection(Source source, String layerId) {}
    record Control(Source source, Layer layer) {
        Selection selection() { return new Selection(source, layer.id()); }
        String key() { return source.id() + ":" + layer.id(); }
    }
    record Mark(Control control, long version, String id, Box box, double x, double z,
            int color, String icon, String tooltip, boolean interactive, int count) {}
    record Frame(List<Control> controls, List<Mark> marks) {}

    private final Player viewer;
    private final MapVisibility visibility;
    private final Set<String> restricted;
    private final Consumer<String> warning;
    private final Set<Selection> enabled = new HashSet<>();
    private final Set<String> failures = new HashSet<>();

    LayerSession(Player viewer, MapVisibility visibility, Set<String> restricted, Consumer<String> warning) {
        this.viewer = viewer;
        this.visibility = visibility;
        this.restricted = restricted;
        this.warning = warning;
    }

    boolean enabled(Control control) { return enabled.contains(control.selection()); }
    void toggle(Control control) {
        if (!enabled.remove(control.selection())) enabled.add(control.selection());
    }

    private void failed(String key, Throwable failure) {
        if (failures.add(key)) warning.accept("Map provider " + key + " failed: " + failure.getClass().getSimpleName());
    }

    private List<Control> controls(Source source) {
        var result = new LinkedHashMap<String, Control>();
        for (Layer layer : source.provider().layers(viewer)) {
            if (result.put(layer.id(), new Control(source, layer)) != null)
                throw new IllegalArgumentException("Duplicate layer");
        }
        return List.copyOf(result.values());
    }

    Frame refresh(Viewport viewport) {
        var controls = new ArrayList<Control>();
        var marks = new ArrayList<Mark>();
        for (Source source : MapLayers.sources()) {
            long version = source.version();
            try {
                var entries = controls(source);
                if (!source.current(version)) continue;
                controls.addAll(entries);
                for (Control control : entries) {
                    if (!enabled(control) || marks.size() >= LIMIT) continue;
                    try {
                        List<Mark> next = query(control, version, viewport, LIMIT - marks.size());
                        if (source.current(version)) marks.addAll(next);
                        failures.remove(control.key());
                    } catch (RuntimeException | LinkageError failure) {
                        failed(control.key(), failure);
                    }
                }
                failures.remove(source.id());
            } catch (RuntimeException | LinkageError failure) {
                failed(source.id(), failure);
            }
        }
        controls.removeIf(c -> !c.source.current(c.source.version()));
        marks.removeIf(m -> !m.control.source.current(m.version));
        enabled.retainAll(controls.stream().map(Control::selection).toList());
        return new Frame(List.copyOf(controls), List.copyOf(marks));
    }

    private List<Mark> query(Control control, long version, Viewport viewport, int limit) {
        var result = new ArrayList<Mark>();
        var ids = new HashSet<String>();
        var bounds = new Box(viewport.minX(), viewport.minZ(), viewport.maxX(), viewport.maxZ());
        Exploration mask = control.layer.visibility() == Visibility.EXPLORED_ONLY
                || restricted.contains(control.key()) || restricted.contains("*") ? visibility.mask() : null;
        var elements = control.source.provider().elements(viewer, control.layer.id(), viewport);
        boolean clusterPoints = CLUSTERED_LAYERS.contains(control.key());
        var candidates = new ArrayList<Mark>();
        for (Element element : elements) {
            if (!ids.add(element.id())) throw new IllegalArgumentException("Duplicate element");
            if (result.size() >= limit) continue;
            Box box = switch (element.geometry()) {
                case Chunk c -> new Box(c.x() * 32d, c.z() * 32d, c.x() * 32d + 32, c.z() * 32d + 32);
                case Rectangle r -> Box.between(r.x(), r.z(), r.oppositeX(), r.oppositeZ());
                case Point p -> {
                    if (bounds.contains(p.x(), p.z()) && (mask == null || mask.explored(p.x(), p.z())))
                        (clusterPoints && !element.interactive() ? candidates : result)
                                .add(mark(control, version, element, null, p.x(), p.z()));
                    yield null;
                }
            };
            if (box == null) continue;
            for (Piece piece : project(List.of(new Region(0, 0, "", box)), bounds, mask)) {
                Box b = piece.box();
                result.add(mark(control, version, element, b, b.left() + b.width()/2, b.south() + b.height()/2));
                if (result.size() == limit) break;
            }
        }
        if (!candidates.isEmpty()) result.addAll(cluster(candidates, viewport.zoom(), limit - result.size()));
        return result;
    }

    // Only group visible points. Anchor on a real NPC so a cluster never moves into fog.
    private static List<Mark> cluster(List<Mark> points, float zoom, int limit) {
        points.sort(Comparator.comparing(Mark::id));
        var groups = new ArrayList<List<Mark>>();
        double radius = PlayerClusters.RADIUS / (double) zoom;
        for (Mark point : points) {
            List<Mark> nearest = null;
            double best = radius * radius;
            for (var group : groups) {
                Mark anchor = group.getFirst();
                double dx = point.x - anchor.x, dz = point.z - anchor.z;
                double distance = dx * dx + dz * dz;
                if (distance <= best) {
                    nearest = group;
                    best = distance;
                }
            }
            if (nearest == null) {
                if (groups.size() >= limit) continue;
                nearest = new ArrayList<>();
                groups.add(nearest);
            }
            nearest.add(point);
        }
        return groups.stream().map(group -> {
            Mark anchor = group.getFirst();
            if (group.size() == 1) return anchor;
            var text = new StringBuilder(anchor.control.layer.label()).append(" (").append(group.size()).append(")");
            for (Mark member : group.subList(0, Math.min(6, group.size())))
                text.append("\n\n").append(member.tooltip);
            if (group.size() > 6) text.append("\n+").append(group.size() - 6);
            return new Mark(anchor.control, anchor.version, anchor.id, null, anchor.x, anchor.z,
                    anchor.color, null, text.toString(), false, group.size());
        }).toList();
    }

    private static Mark mark(Control control, long version, Element element, Box box, double x, double z) {
        return new Mark(control, version, element.id(), box, x, z, element.rgba(), element.icon(),
                element.tooltip(), element.interactive(), 1);
    }

    void activate(Mark mark, Viewport viewport, Runnable close) {
        Control control = mark.control;
        Source source = control.source;
        if (!mark.interactive || !enabled(control) || !source.current(mark.version)) return;
        try {
            if (!controls(source).contains(control) || !query(control, mark.version, viewport, LIMIT).contains(mark)
                    || !source.current(mark.version)) return;
            close.run();
            if (source.current(mark.version)) source.provider().activate(viewer, control.layer.id(), mark.id);
        } catch (RuntimeException | LinkageError failure) {
            failed(control.key(), failure);
        }
    }
}
