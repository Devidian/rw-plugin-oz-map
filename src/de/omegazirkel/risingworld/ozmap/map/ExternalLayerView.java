package de.omegazirkel.risingworld.ozmap.map;

import java.util.*;
import java.util.function.Consumer;
import de.omegazirkel.risingworld.tools.bridge.MapLayers;
import de.omegazirkel.risingworld.tools.bridge.MapLayers.Viewport;
import de.omegazirkel.risingworld.tools.ui.*;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.*;
import net.risingworld.api.ui.style.*;
import static de.omegazirkel.risingworld.ozmap.map.LayerSession.*;

/** The overlay owns these controls, native glyphs and hit targets for one open map. */
final class ExternalLayerView {
    private final Player player;
    private final LayerSession session;
    private final UIElement sidebar;
    private final UIElement shapes = new UIElement(), targets = new UIElement();
    private final UIZoomView view;
    private final Consumer<Mark> zoomTo;
    private final Runnable close;
    private final MapOverlay.Layout layout;
    private List<Control> controls = List.of();
    private final List<UIElement> rows = new ArrayList<>();
    private final Map<Mark, Symbol> symbols = new LinkedHashMap<>();
    private long revision = -1;
    private Viewport viewport;
    private boolean dirty, closed;

    ExternalLayerView(Player player, MapVisibility visibility, Set<String> restricted, Consumer<String> warning,
            UIZoomView view, UIElement root, UIElement sidebar, MapOverlay.Layout layout, Runnable close, Consumer<Mark> zoomTo) {
        this.zoomTo = zoomTo;
        this.player = player;
        this.view = view;
        this.sidebar = sidebar;
        this.close = close;
        this.layout = layout;
        session = new LayerSession(player, visibility, restricted, warning);
        shapes.setPickable(false);
        shapes.setPivot(Pivot.UpperLeft);
        shapes.setPosition(0, 0, false);
        shapes.setSize(2 * MapOverlay.ORIGIN, 2 * MapOverlay.ORIGIN, false);
        view.addChild(shapes);
        targets.setPickable(false);
        targets.setPivot(Pivot.UpperLeft);
        targets.setPosition(0, 0, true);
        targets.setSize(100, 100, true);
        root.addChild(targets);
    }

    void moved(PositionCache.Window window, float zoom) {
        if (!(window.width() > 0 && window.height() > 0)) return;
        viewport = new Viewport(window.x() - window.width()/2, window.z() - window.height()/2,
                window.x() + window.width()/2, window.z() + window.height()/2, zoom);
        dirty = true;
        symbols.values().forEach(Symbol::project);
    }

    void refresh(boolean periodic) {
        if (closed || viewport == null || (!periodic && !dirty && revision == MapLayers.revision())) return;
        dirty = false;
        revision = MapLayers.revision();
        Frame frame = session.refresh(viewport);
        if (!controls.equals(frame.controls())) rebuildNavigation(frame.controls());
        var keep = new HashSet<>(frame.marks());
        symbols.entrySet().removeIf(entry -> {
            if (keep.contains(entry.getKey())) return false;
            entry.getValue().detach();
            return true;
        });
        for (Mark mark : frame.marks()) symbols.computeIfAbsent(mark, Symbol::new);
    }

    private void rebuildNavigation(List<Control> next) {
        rows.forEach(sidebar::removeChild);
        rows.clear();
        controls = next;
        // LayerSession emits each provider's visible controls together, in registration order.
        MapLayers.Source previous = null;
        for (Control control : next) {
            if (previous != control.source()) {
                previous = control.source();
                rows.add(LayerNavigation.heading(previous.id(), layout));
            }
            var button = LayerNavigation.button(control.layer().label(), e -> {
                if (closed || e.getPlayer() != player || controls != next) return;
                session.toggle(control);
                dirty = true;
                if (!session.enabled(control)) refresh(false);
                if (controls == next) updateSelection();
            });
            LayerNavigation.row(button, layout);
            LayerNavigation.active(button, session.enabled(control));
            rows.add(button);
        }
        rows.forEach(sidebar::addChild);
    }

    private void updateSelection() {
        int index = 0;
        for (UIElement row : rows) {
            if (row instanceof AdvancedButton button)
                LayerNavigation.active(button, session.enabled(controls.get(index++)));
        }
    }

    void visibilityChanged() {
        symbols.values().forEach(Symbol::detach);
        symbols.clear();
        dirty = true;
    }

    void revoke() {
        visibilityChanged();
        rebuildNavigation(List.of());
    }

    void close() {
        closed = true;
        symbols.clear();
        rows.clear();
        controls = List.of();
    }

    private final class Symbol {
        final Mark mark;
        final UIElement fill;
        final UILabel glyph = new UILabel("");
        final OZUIElement hit = new OZUIElement();

        Symbol(Mark mark) {
            this.mark = mark;
            var box = mark.box();
            if (box != null) {
                fill = new UIElement();
                fill.setPivot(Pivot.UpperLeft);
                fill.setPickable(false);
                fill.setPosition((float)(MapOverlay.ORIGIN + box.left()), (float)(MapOverlay.ORIGIN - box.north()), false);
                fill.setSize((float)box.width(), (float)box.height(), false);
                fill.setBackgroundColor(mark.color());
                shapes.addChild(fill);
            } else fill = null;
            var icon = mark.icon() == null || mark.icon().isBlank() ? null : AssetManager.getIcon(player, mark.icon());
            glyph.setPivot(Pivot.MiddleCenter);
            glyph.setTextAlign(TextAnchor.MiddleCenter);
            glyph.setPosition((float)(MapOverlay.ORIGIN + mark.x()), (float)(MapOverlay.ORIGIN - mark.z()), false);
            if (mark.count() > 1) {
                glyph.setText(Integer.toString(mark.count()));
                glyph.setBackgroundColor(mark.color());
                glyph.setFontColor(0x101010FF);
                glyph.setBorderEdgeRadius(17, false);
                glyph.setBorder(1);
            } else if (icon != null) {
                glyph.style.backgroundImage.set(icon);
                glyph.style.backgroundImageScaleMode.set(ScaleMode.ScaleToFit);
                glyph.setBackgroundColor(mark.color());
            } else {
                glyph.setText(box == null ? "●" : "i");
                glyph.setFontColor(box == null ? mark.color() : 0xFFFFFFFF);
                if (box != null) glyph.setBackgroundColor(0x10232BED);
            }
            MapOverlay.attachMarker(view, glyph);
            hit.setPivot(Pivot.MiddleCenter);
            hit.setPickable(true);
            hit.setClickable(true);
            hit.setTextTooltip(mark.tooltip());
            hit.setClickAction(e -> {
                if (closed || e.getPlayer() != player || symbols.get(mark) != this || dirty) return;
                if (mark.count() > 1) zoomTo.accept(mark);
                else session.activate(mark, viewport, close);
            });
            targets.addChild(hit);
            project();
        }

        void project() {
            double w = viewport.maxX() - viewport.minX(), h = viewport.maxZ() - viewport.minZ();
            var point = MapOverlay.projectHover(mark.x() - viewport.minX() - w/2, mark.z() - viewport.minZ() - h/2, w, h);
            boolean pointMarker = mark.box() == null;
            float size = mark.count() > 1 ? 34 : pointMarker ? 24 : (float)Math.min(20,
                    Math.min(mark.box().width(), mark.box().height()) * viewport.zoom());
            boolean details = mark.interactive() || !mark.tooltip().isBlank();
            glyph.setVisible(size >= 8 && (pointMarker || details || mark.icon() != null));
            glyph.setSize(size, size, false);
            glyph.setFontSize(mark.count() > 1 ? (mark.count() >= 100 ? 12 : 15) : pointMarker ? 20 : (int)Math.max(7, size * .7));
            hit.setSize(size, size, false);
            hit.setVisible(details && point != null);
            if (point != null) hit.setPosition(point.x(), point.y(), true);
        }

        void detach() {
            if (fill != null) shapes.removeChild(fill);
            targets.removeChild(hit);
            view.removeChild(glyph);
        }
    }
}
