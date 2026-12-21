package de.omegazirkel.risingworld.ozmap.map;

import java.util.*;
import java.util.function.Function;
import de.omegazirkel.risingworld.tools.ui.AdvancedButton;
import net.risingworld.api.Server;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.*;
import net.risingworld.api.ui.style.*;
import static de.omegazirkel.risingworld.ozmap.map.AreaProjection.*;

/** All native calls and UI updates run on the game thread. */
final class NativeAreaLayer {
    private static final int[] COLORS = {0x45CFFFFF, 0xFFBB55FF, 0xC69AFFFF, 0x58E0B4FF};
    private final Player player;
    private final MapVisibility visibility;
    private final Function<String, String> text;
    private final UIElement shapes = new UIElement();
    private final UIElement targets = new UIElement();
    private final List<Slot> slots = new ArrayList<>();
    private final AdvancedButton toggle;
    private UIZoomView view;
    private boolean enabled, dirty;
    private List<Piece> displayed = List.of();
    private boolean wasAdmin;
    private float lastZoom;

    NativeAreaLayer(Player player, MapVisibility visibility, Function<String, String> text) {
        this.player = player;
        this.visibility = visibility;
        this.text = text;
        toggle = LayerNavigation.button(text.apply("areas"), e -> toggle());
        toggle.setVisible(authorized());
    }

    AdvancedButton button() { return toggle; }

    void attach(UIZoomView view, UIElement root) {
        this.view = view;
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

    private boolean authorized() {
        boolean admin = player.isAdmin();
        return allowed(admin, admin ? null : player.getPermissionValue("command_showareas", true));
    }

    private void toggle() {
        if (enabled || !authorized()) {
            revoke();
            return;
        }
        enabled = dirty = true;
        LayerNavigation.active(toggle, true);
    }

    void visibilityChanged() {
        clear();
        dirty = enabled;
    }

    void revoke() {
        enabled = dirty = false;
        LayerNavigation.active(toggle, false);
        clear();
    }

    private void clear() {
        for (int i = 0; i < displayed.size(); i++) slots.get(i).hide();
        displayed = List.of();
    }

    void moved(PositionCache.Window viewport) {
        if (!enabled) return;
        dirty = true;
        for (int i = 0; i < displayed.size(); i++) slots.get(i).moveTarget(viewport);
    }

    boolean needsUpdate() { return enabled && dirty; }

    void refresh(PositionCache.Window viewport, float zoom) {
        boolean access = authorized();
        toggle.setVisible(access);
        if (!access && enabled) revoke();
        if (!enabled) return;
        dirty = false;
        boolean admin = player.isAdmin();
        Box bounds = Box.between(viewport.x() - viewport.width()/2, viewport.z() - viewport.height()/2,
                viewport.x() + viewport.width()/2, viewport.z() + viewport.height()/2);
        if (bounds == null) {
            clear();
            return;
        }
        var pieces = project(read(bounds, admin), bounds, visibility.mask());
        if (wasAdmin == admin && zoom == lastZoom && displayed.equals(pieces)) return;
        for (int i = 0; i < pieces.size(); i++) {
            if (i == slots.size()) slots.add(new Slot());
            slots.get(i).show(pieces.get(i), pieces, viewport, zoom, admin);
        }
        for (int i = pieces.size(); i < displayed.size(); i++) slots.get(i).hide();
        displayed = pieces;
        wasAdmin = admin;
        lastZoom = zoom;
    }

    private List<Region> read(Box bounds, boolean admin) {
        var regions = new ArrayList<Region>();
        var areas = Server.getAllAreas();
        if (areas == null) return regions;
        for (var area : areas) {
            if (area == null || !area.isValid()) continue;
            var a = area.getStartPosition64();
            var b = area.getEndPosition64();
            Box box = Box.between(a.x, a.z, b.x, b.z);
            if (box == null || bounds.clip(box) == null) continue;
            boolean visible = area.isNameVisible();
            String name = admin || visible ? area.getName() : null;
            regions.add(new Region(area.getID(), area.getPriority(),
                    label(admin, visible, name, text.apply("area")), box));
        }
        return regions;
    }

    private final class Slot {
        final UIElement shape = new UIElement();
        final UILabel info = new UILabel("i");
        final UIElement target = new UIElement();
        double x, z;

        Slot() {
            shape.setPivot(Pivot.UpperLeft);
            shape.setPickable(false);
            shape.setVisible(false);
            shapes.addChild(shape);
            info.setPivot(Pivot.MiddleCenter);
            info.setTextAlign(TextAnchor.MiddleCenter);
            info.setFont(Font.DefaultBold);
            info.setFontSize(13);
            info.setSize(18, 18, false);
            info.setBorderEdgeRadius(9, false);
            info.setBackgroundColor(0x10232BED);
            info.setVisible(false);
            MapOverlay.attachMarker(view, info);
            target.setPivot(Pivot.MiddleCenter);
            target.setPickable(true);
            target.setClickable(true);
            target.setVisible(false);
            targets.addChild(target);
        }

        void show(Piece piece, List<Piece> pieces, PositionCache.Window viewport, float zoom, boolean admin) {
            Box box = piece.box();
            int color = COLORS[Math.floorMod(piece.region().id(), COLORS.length)];
            shape.setPosition((float)(MapOverlay.ORIGIN + box.left()), (float)(MapOverlay.ORIGIN - box.north()), false);
            shape.setSize((float)box.width(), (float)box.height(), false);
            shape.setBackgroundColor((color & 0xFFFFFF00) | 0x38);
            shape.setBorderColor(color);
            shape.setBorder((float)Math.min(1.5 / zoom, Math.min(box.width(), box.height()) / 2));
            shape.setVisible(true);
            // A small hit target leaves the rest of the map available for drag and zoom.
            x = box.left() + Math.min(13 / zoom, box.width() / 2);
            z = box.north() - Math.min(13 / zoom, box.height() / 2);
            info.setPosition((float)(MapOverlay.ORIGIN + x), (float)(MapOverlay.ORIGIN - z), false);
            info.setFontColor(color);
            info.setVisible(box.width() * zoom >= 18 && box.height() * zoom >= 18);
            target.setSize((float)Math.min(20, box.width() * zoom), (float)Math.min(20, box.height() * zoom), false);
            target.setTextTooltip(tooltip(pieces, x, z, admin, text.apply("areaDetail")));
            moveTarget(viewport);
        }

        void moveTarget(PositionCache.Window viewport) {
            var point = MapOverlay.projectHover(x - viewport.x(), z - viewport.z(), viewport.width(), viewport.height());
            target.setVisible(point != null);
            if (point != null) target.setPosition(point.x(), point.y(), true);
        }

        void hide() {
            shape.setVisible(false);
            info.setVisible(false);
            target.setVisible(false);
            target.setTextTooltip("");
        }
    }
}
