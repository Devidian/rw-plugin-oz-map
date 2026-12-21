package de.omegazirkel.risingworld.ozmap.map;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import de.omegazirkel.risingworld.tools.OZLogger;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.tools.ui.AdvancedButton;
import de.omegazirkel.risingworld.tools.ui.OZUIElement;
import de.omegazirkel.risingworld.ozmap.map.PositionCache.Window;
import de.omegazirkel.risingworld.tools.ui.AdvancedButtonFactory;
import de.omegazirkel.risingworld.tools.ui.AssetManager;
import de.omegazirkel.risingworld.tools.ui.OverlayBackPanel;
import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import net.risingworld.api.assets.TextureAsset;
import net.risingworld.api.events.player.ui.PlayerUIZoomViewChangeEvent;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.*;
import net.risingworld.api.ui.style.*;

final class MapOverlay {
    private final Player player;
    private final I18n language;
    private final TileSource source;
    private final TileCache<TextureAsset> cache;
    private final int playerId;
    private final MapVisibility visibility;
    private final AdvancedButton scope;
    private boolean canSwitch;
    private final NativeAreaLayer areas;
    private ExternalLayerView external;
    private AdvancedButton players;
    private boolean showingPlayers, playersDirty;
    private final List<PlayerDot> dots = new ArrayList<>();
    private Future<List<PlayerPositions.Point>> pending;
    private final PositionCache offline = new PositionCache();
    private Window requested;
    private long started;
    private long nextRead;
    private static final int CLOSE_SIZE = 30;
    private static final int MARGIN = 10, PANEL = 100 - 2 * MARGIN;
    private static final int VIEW_X = 19, VIEW_WIDTH = 80, VIEW_Y = 6;
    private static final float STATUS_HEIGHT = 3.5f, VIEW_HEIGHT = 100 - VIEW_Y - STATUS_HEIGHT;
    private final AdvancedButton mode;
    private double viewportWidth, viewportHeight;
    private final OverlayBackPanel backdrop;
    private final UIElement playerLayer = new UIElement();
    private final UIElement markerHover = new UIElement();
    private double visibleWidth, visibleHeight;
    private final UIElement root = new UIElement();
    private final UIZoomView view = new UIZoomView(2 * ORIGIN, 2 * ORIGIN);
    private final UILabel status = new UILabel("");
    private final UILabel marker = new UILabel("●");
    private final LinkedHashMap<Tile, Slot> active = new LinkedHashMap<>();
    private final Deque<Slot> pool = new ArrayDeque<>();
    private TileWindow window = TileWindow.plan(List.of());
    private boolean windowChanged;
    private boolean satellite, closed;
    private float zoom = 4;
    private double centerX, centerY;
    static final int ORIGIN = 32768;

    private final class Slot extends UIElement {
        TileCache.Key key;
        TileCache.Entry<TextureAsset> displayed;
        Future<byte[]> request;
        boolean done;

        void show(TileCache.Entry<TextureAsset> entry) {
            displayed = entry;
            style.backgroundImage.set(entry.texture());
            setVisible(true);
            done = true;
        }

        void clear() {
            setVisible(false);
            if (request != null) request.cancel(true);
            request = null;
            if (displayed != null) {
                style.backgroundImage.set((TextureAsset)null);
                cache.recycle(key, displayed);
                displayed = null;
            }
            key = null;
            done = false;
        }
    }

    MapOverlay(Player player, I18n language, TileSource source, TileCache<TextureAsset> cache,
            MapVisibility visibility, Set<String> restricted, OZLogger log, Runnable close) {
        this.player = player;
        this.language = language;
        this.source = source;
        this.cache = cache;
        playerId = player.getDbID();
        this.visibility = visibility;
        boolean admin = player.isAdmin();
        visibility.update(admin, false);
        canSwitch = visibility.allowed(admin);
        backdrop = new OverlayBackPanel(player) {};
        position(root, MARGIN, MARGIN, PANEL, PANEL);
        UITheme.applyBackground(root, "panel.background", 0x000000DB);
        root.setBorderColor(UITheme.color("panel.border", 0xF2BF4099));
        root.setBorder(1);
        root.setBorderEdgeRadius(6, false);
        backdrop.addChild(root);
        var layout = Layout.measure(player.getScreenResolutionX(), player.getScreenResolutionY());
        viewportWidth = layout.viewportWidth();
        viewportHeight = layout.viewportHeight();
        areas = new NativeAreaLayer(player, visibility, this::text);
        var layers = sidebar(layout);
        mode = AdvancedButtonFactory.defaultButton(text("lod"), e -> toggleMode());
        mode.setClickable(source.satellite());
        scope = AdvancedButtonFactory.defaultButton(text(visibility.full() ? "full" : "personal"), event -> {
            if (!closed && event.getPlayer() == player) updateVisibility(player.isAdmin(), true);
        });
        scope.setVisible(canSwitch);
        scope.setTextTooltip(text("switchView"));
        toolbar(layout);
        status.setPivot(Pivot.MiddleLeft);
        status.setPosition(VIEW_X, 100 - STATUS_HEIGHT / 2, true);
        status.setSize(VIEW_WIDTH, STATUS_HEIGHT, true);
        status.setTextAlign(TextAnchor.MiddleLeft);
        status.setFontSize(13);
        status.setTextWrap(false);
        root.addChild(status);

        UITheme.applyBackground(view, "container.background", 0x1414148C);
        view.setBorderColor(UITheme.color("container.border", 0xF2BF407A));
        view.setBorder(1);
        view.setBorderEdgeRadius(4, false);
        view.style.overflow.set(Overflow.Hidden);
        view.setClampToContent(false);
        view.setPanEnabled(true);
        view.setZoomEnabled(true);
        view.setZoomLimits(1f / 16, 8);
        add(root, view, VIEW_X, VIEW_Y, VIEW_WIDTH, VIEW_HEIGHT);
        for (int i = 0; i < Tile.LIMIT; i++) {
            Slot slot = new Slot();
            slot.setPivot(Pivot.UpperLeft);
            slot.setPickable(false);
            slot.style.backgroundImageScaleMode.set(ScaleMode.StretchToFill);
            slot.setVisible(false);
            view.addChild(slot);
            pool.add(slot);
        }
        areas.attach(view, root);
        try {
            Class.forName("de.omegazirkel.risingworld.tools.bridge.MapLayers", false, getClass().getClassLoader());
            external = new ExternalLayerView(player, visibility, restricted, log::warn, view, root, layers,
                    layout, close, mark -> zoomTo(mark.x(), mark.z()));
        } catch (ClassNotFoundException | LinkageError unavailable) {
            log.warn("External layers require OZ Tools with MapLayers");
        }
        marker.setPivot(Pivot.MiddleCenter);
        marker.setSize(32, 32, false);
        marker.setFontSize(26);
        marker.setFontColor(0x47E879FF);
        marker.setTextAlign(TextAnchor.MiddleCenter);
        attachMarker(view, marker);
        // Keep the glyph attached to native pan. Its hover target sits above the zoom view.
        playerLayer.setPickable(false);
        add(root, playerLayer, 0, 0, 100, 100);
        markerHover.setPivot(Pivot.MiddleCenter);
        markerHover.setSize(24, 24, false);
        markerHover.setPickable(true);
        markerHover.setClickable(true);
        markerHover.setTextTooltip(text("position"));
        root.addChild(markerHover);
        // A sibling of the panel can receive clicks on both sides of its corner.
        var dismiss = AdvancedButtonFactory.defaultButton("", e -> { if (!closed) close.run(); });
        dismiss.setSurfaceIcon(AssetManager.getIcon(player, "close"));
        dismiss.setTextTooltip(text("close"));
        dismiss.setPivot(Pivot.MiddleCenter);
        dismiss.setPosition(100 - MARGIN, MARGIN, true);
        dismiss.setSize(CLOSE_SIZE, CLOSE_SIZE, false);
        dismiss.setBorderColor(UITheme.color("close.border", 0xF2BF408A));
        dismiss.setBackgroundColor(UITheme.color("close.background", 0x1F1A14E6));
        dismiss.setHoverBackgroundColor(UITheme.color("close.hover", 0x611F1AF2));
        backdrop.addChild(dismiss);
        recenter();
        player.addUIElement(backdrop, UITarget.Modal);
    }

    record Layout(float panelWidth, float panelHeight) {
        static Layout measure(int width, int height) {
            // Same initial scale estimate as Tools inventory. Native view events take precedence.
            if (width <= 0 || height <= 0) return measure(1280, 720);
            float scale = Math.min(1f, 1080f / height) * PANEL / 100;
            return new Layout(width * scale, height * scale);
        }

        float viewportWidth() { return panelWidth * VIEW_WIDTH / 100; }
        float viewportHeight() { return panelHeight * VIEW_HEIGHT / 100; }
        float buttonWidth() { return Math.max(96, panelWidth * .09f); }
        float scopeWidth() { return Math.max(154, buttonWidth()); }
        float buttonHeight() { return Math.max(24, panelHeight * .035f); }
        float cornerGap() { return Math.max(0, CLOSE_SIZE / 2f + 3 - panelWidth * .01f); }
        float titleSize() { return Math.clamp(panelWidth * .021f, 13, 26); }
    }

    private UIScrollView sidebar(Layout layout) {
        var header = new UIElement();
        add(root, header, 1, 0, 17, VIEW_Y);
        var icon = new UIElement();
        icon.style.backgroundImage.set(AssetManager.getIcon(player, "oz-map"));
        icon.style.backgroundImageScaleMode.set(ScaleMode.ScaleToFit);
        add(header, icon, 0, 9, 22, 82);
        var title = new UILabel(text("title"));
        title.setPivot(Pivot.MiddleLeft);
        title.setPosition(25, 50, true);
        title.setSize(75, 100, true);
        title.setFont(Font.DefaultBold);
        title.setFontSize(layout.titleSize());
        title.setTextAlign(TextAnchor.MiddleLeft);
        title.setTextWrap(false);
        header.addChild(title);
        var layers = new UIScrollView(UIScrollView.ScrollViewMode.Vertical);
        add(root, layers, 1, VIEW_Y, 17, VIEW_HEIGHT);
        players = LayerNavigation.button(text("players"), e -> {
            if (closed) return;
            if (showingPlayers) disablePlayers();
            else if (canViewPlayers(player.isAdmin())) {
                showingPlayers = true;
                playersDirty = true;
                LayerNavigation.active(players, true);
            }
        });
        players.setVisible(canViewPlayers(player.isAdmin()));
        for (var button : List.of(areas.button(), players)) {
            LayerNavigation.row(button, layout);
            layers.addChild(button);
        }
        return layers;
    }

    void refreshLayers(boolean periodic) {
        if (external != null) external.refresh(periodic);
        if (periodic || areas.needsUpdate()) areas.refresh(viewport(), zoom);
    }

    void revokeLayers() {
        if (external != null) external.revoke();
        areas.revoke();
    }

    private boolean canViewPlayers(boolean admin) {
        return PlayerPositions.allowed(admin, admin ? null : net.risingworld.api.Server.getOption("Settings_PvP"));
    }

    private void clearOffline() {
        if (pending != null) pending.cancel(true);
        pending = null;
        offline.clear();
        requested = null;
        nextRead = 0;
    }

    void forgetPlayers() {
        clearOffline();
        hideFrom(0);
    }

    void removePlayer(int id) {
        if (!showingPlayers) return;
        playersDirty = true;
        offline.remove(id);
        if (pending != null) pending.cancel(true);
        pending = null;
        nextRead = 0;
        for (var dot : dots) {
            if (dot.group != null && dot.group.members.stream().anyMatch(p -> p.id() == id))
                dot.hide();
        }
    }

    private void disablePlayers() {
        showingPlayers = false;
        LayerNavigation.active(players, false);
        forgetPlayers();
    }

    static void attachMarker(UIZoomView view, UIElement glyph) {
        glyph.setPickable(false);
        view.addChild(glyph);
        view.setKeepScreenSize(glyph, true);
    }

    private static void placeMarker(UIElement glyph, double x, double z) {
        glyph.setPosition((float)(ORIGIN + x), (float)(ORIGIN - z), false);
    }

    private final class PlayerDot {
        final UILabel glyph = new UILabel("●");
        final OZUIElement hover = new OZUIElement();
        double x, z;
        PlayerClusters.Group group;
        int lastColor;

        PlayerDot() {
            glyph.setPivot(Pivot.MiddleCenter);
            glyph.setSize(22, 22, false);
            glyph.setFontSize(20);
            glyph.setTextAlign(TextAnchor.MiddleCenter);
            glyph.setVisible(false);
            attachMarker(view, glyph);
            hover.setPivot(Pivot.MiddleCenter);
            hover.setSize(22, 22, false);
            hover.setPickable(true);
            hover.setClickable(true);
            hover.setVisible(false);
            hover.setClickAction(event -> {
                if (closed || event.getPlayer() != player || !showingPlayers || group == null
                        || group.members.size() < 2 || !canViewPlayers(player.isAdmin())) return;
                zoomTo(x, z);
            });
            playerLayer.addChild(hover);
        }

        void show(PlayerClusters.Group next, long now) {
            int color = next.color(now);
            if (group != null && color == lastColor && group.members.equals(next.members)) return;
            lastColor = color;
            boolean clustered = next.members.size() > 1;
            if (group == null || group.members.size() != next.members.size()) {
                int size = clustered ? 34 : 22;
                glyph.setSize(size, size, false);
                hover.setSize(size, size, false);
                glyph.setFontSize(clustered ? (next.members.size() >= 100 ? 12 : 15) : 20);
                glyph.setText(clustered ? Integer.toString(next.members.size()) : "●");
                glyph.setBorderEdgeRadius(clustered ? 17 : 0, false);
                glyph.setBorder(clustered ? 1 : 0);
                glyph.setBorderColor(0xFFFFFFFF);
            }
            glyph.setBackgroundColor(clustered ? color : 0x00000000);
            glyph.setFontColor(clustered ? ((color >>> 16 & 255) > 120 ? 0x101010FF : 0xFFFFFFFF) : color);
            group = next;
            x = next.anchor.x();
            z = next.anchor.z();
            placeMarker(glyph, x, z);
            glyph.setVisible(true);
            hover.setTextTooltip(next.tooltip(text("online"), text("lastOnline"), text("cluster")));
            project(projectHover(x - centerX, z + centerY, visibleWidth, visibleHeight));
        }

        void hide() {
            group = null;
            glyph.setVisible(false);
            hover.setVisible(false);
        }

        void project(HoverPoint point) {
            hover.setVisible(point != null);
            if (point != null) hover.setPosition(point.x(), point.y(), true);
        }
    }

    private void moveHoverTargets() {
        for (var dot : dots) {
            if (dot.group != null) dot.project(projectHover(dot.x - centerX, dot.z + centerY, visibleWidth, visibleHeight));
        }
    }

    private void hideFrom(int start) {
        for (int i = start; i < dots.size(); i++) {
            var dot = dots.get(i);
            if (dot.group != null) dot.hide();
        }
    }

    boolean needsPlayerRefresh() {
        return showingPlayers && (playersDirty || (pending != null && pending.isDone()));
    }

    void refreshPlayers(Supplier<String> database, ExecutorService workers, OZLogger log) {
        playersDirty = false;
        boolean admin = player.isAdmin();
        boolean allowed = canViewPlayers(admin);
        players.setVisible(allowed);
        if (!allowed && showingPlayers) disablePlayers();
        if (!showingPlayers) return;
        if (!admin) clearOffline();
        else refreshOffline(database, workers, log);
        renderPlayers(admin);
    }

    private Window viewport() {
        return new Window(centerX, -centerY, visibleWidth, visibleHeight);
    }

    private void renderPlayers(boolean admin) {
        var authorized = PlayerPositions.collect(playerId, admin, offline.current(System.nanoTime()));
        var groups = PlayerClusters.group(authorized, visibility.visited, viewport(), zoom);
        int count = 0;
        long now = java.time.Instant.now().getEpochSecond();
        for (var group : groups) {
            if (count == dots.size()) dots.add(new PlayerDot());
            dots.get(count++).show(group, now);
            if (count == PlayerPositions.LIMIT) break;
        }
        hideFrom(count);
    }

    static HoverPoint projectPlayer(Exploration record, double x, double z, double cx, double cy,
            double width, double height) {
        return record.explored(x, z) ? projectHover(x - cx, z + cy, width, height) : null;
    }

    private void refreshOffline(Supplier<String> database, ExecutorService workers, OZLogger log) {
        if (pending != null && pending.isDone()) {
            if (pending.state() == Future.State.SUCCESS) offline.merge(requested, pending.resultNow(), started);
            else {
                log.warn("Cannot read offline positions: " + pending.exceptionNow());
            }
            pending = null;
        }
        long now = System.nanoTime();
        if (pending != null) return;
        if (nextRead != 0 && now - nextRead < 0
                && (now - started < TimeUnit.SECONDS.toNanos(1) || requested.covers(viewport()))) return;
        nextRead = now + TimeUnit.SECONDS.toNanos(6);
        started = now;
        var area = viewport().expanded();
        requested = area;
        try {
            String path = database.get();
            pending = workers.submit(() -> PlayerPositions.read(path, area.x(), area.z(), area.width(), area.height()));
        } catch (RuntimeException failure) {
            log.warn("Cannot request offline positions: " + failure);
        }
    }

    private void toolbar(Layout layout) {
        var bar = new UIElement();
        add(root, bar, VIEW_X, 0, VIEW_WIDTH, VIEW_Y);
        bar.style.flexDirection.set(FlexDirection.Row);
        bar.style.paddingRight.set(layout.cornerGap(), Unit.Pixel);
        bar.style.justifyContent.set(Justify.FlexEnd);
        bar.style.alignItems.set(Align.Center);
        var center = AdvancedButtonFactory.defaultButton(text("center"), e -> recenter());
        scope.style.marginRight.set(8, Unit.Pixel);
        mode.style.marginRight.set(8, Unit.Pixel);
        for (var button : List.of(scope, mode, center)) {
            button.setPivot(Pivot.UpperLeft);
            button.style.position.set(Position.Relative);
            button.setSize(button == scope ? layout.scopeWidth() : layout.buttonWidth(), layout.buttonHeight(), false);
            button.style.flexShrink.set(0);
            bar.addChild(button);
        }
    }

    private String text(String key) { return language.get("tc.ozmap." + key, player); }

    private static void position(UIElement el, float x, float y, float w, float h) {
        el.setPivot(Pivot.UpperLeft);
        el.setPosition(x, y, true);
        el.setSize(w, h, true);
    }

    private static void add(UIElement parent, UIElement child, float x, float y, float w, float h) {
        position(child, x, y, w, h);
        parent.addChild(child);
    }

    void explorationChanged() {
        if (!visibility.full()) invalidate();
    }

    void adminRemoved() {
        updateVisibility(false, false);
    }

    private void updateVisibility(boolean admin, boolean toggle) {
        boolean previous = visibility.full();
        visibility.update(admin, toggle);
        if (canSwitch != visibility.allowed(admin)) {
            canSwitch = visibility.allowed(admin);
            scope.setVisible(canSwitch);
        }
        if (previous == visibility.full()) return;
        // Detach pending tile jobs and every old hover/click target before serving the new mask.
        invalidate();
        areas.visibilityChanged();
        if (external != null) external.visibilityChanged();
        scope.setText(text(visibility.full() ? "full" : "personal"));
    }

    private void toggleMode() {
        if (closed || !source.satellite()) return;
        satellite = !satellite;
        mode.setText(text(satellite ? "sat" : "lod"));
        invalidate();
        updateMarker();
    }

    private void recenter() {
        if (closed) return;
        var pos = player.getPosition64();
        focus(pos.x, pos.z);
    }

    private void zoomTo(double x, double z) {
        zoom = Math.min(8, zoom * 2);
        focus(x, z);
    }

    private void focus(double x, double z) {
        centerX = x;
        centerY = -z;
        view.setView((float)(ORIGIN + centerX), (float)(ORIGIN + centerY), zoom);
        double w = viewportWidth / (2 * zoom);
        double h = viewportHeight / (2 * zoom);
        visibleWidth = 2 * w;
        visibleHeight = 2 * h;
        areas.moved(viewport());
        if (external != null) external.moved(viewport(), zoom);
        moveHoverTargets();
        playersDirty = true;
        select(Tile.visible(centerX - w, centerY - h, centerX + w, centerY + h, zoom, 0));
        updateMarker();
    }

    void change(PlayerUIZoomViewChangeEvent e) {
        if (e.getUIElement() != view || !Float.isFinite(e.getZoom()) || e.getZoom() < 1f / 16 || e.getZoom() > 8)
            return;
        var tiles = Tile.visible(e.getVisibleMinX() - ORIGIN, e.getVisibleMinY() - ORIGIN,
                e.getVisibleMaxX() - ORIGIN, e.getVisibleMaxY() - ORIGIN, e.getZoom(), 0);
        if (tiles.isEmpty()) return;
        select(tiles);
        centerX = e.getCenterX() - ORIGIN;
        centerY = e.getCenterY() - ORIGIN;
        zoom = e.getZoom();
        viewportWidth = e.getViewportWidth();
        viewportHeight = e.getViewportHeight();
        visibleWidth = viewportWidth / zoom;
        visibleHeight = viewportHeight / zoom;
        playersDirty = true;
        areas.moved(viewport());
        if (external != null) external.moved(viewport(), zoom);
        moveHoverTargets();
        var pos = player.getPosition64();
        placeHover(pos.x, pos.z);
    }

    record HoverPoint(float x, float y) {}

    static HoverPoint projectHover(double dx, double dz, double width, double height) {
        double x = .5 + dx / width;
        double y = .5 - dz / height;
        if (!(x >= 0 && x <= 1 && y >= 0 && y <= 1)) return null;
        return new HoverPoint((float)(VIEW_X + VIEW_WIDTH * x), (float)(VIEW_Y + VIEW_HEIGHT * y));
    }

    private void placeHover(double x, double z) {
        HoverPoint point = projectHover(x - centerX, z + centerY, visibleWidth, visibleHeight);
        markerHover.setVisible(point != null);
        if (point != null) markerHover.setPosition(point.x(), point.y(), true);
    }

    void updateMarker() {
        var pos = player.getPosition64();
        placeHover(pos.x, pos.z);
        placeMarker(marker, pos.x, pos.z);
        status.setText(text("scale").formatted(Math.round(centerX), Math.round(-centerY),
                Math.round(100 / zoom), player.getCardinalDirection(), text(satellite ? "sat" : "lod")));
    }

    private void select(List<Tile> tiles) {
        if (window.visible().equals(tiles)) return;
        window = TileWindow.plan(tiles);
        windowChanged = true;
    }

    void invalidate() {
        active.values().forEach(slot -> {
            slot.clear();
            pool.add(slot);
        });
        active.clear();
    }

    // Poll on the game thread. A detached future has no callback or reference to UI state.
    void tick(ExecutorService workers) {
        updateVisibility(player.isAdmin(), false);
        Exploration exploration = visibility.mask();
        if (windowChanged) {
            long now = System.nanoTime();
            var recent = active.reversed().entrySet().stream()
                    .filter(e -> e.getValue().displayed != null)
                    .map(Map.Entry::getKey).toList();
            var keep = window.retain(recent);
            active.entrySet().removeIf(entry -> {
                Slot slot = entry.getValue();
                if (keep.contains(entry.getKey()) && (slot.displayed == null
                        || now - slot.displayed.loaded() < TileCache.TTL)) return false;
                slot.clear();
                pool.add(slot);
                return true;
            });

        }
        int pending = 0;
        for (Slot slot : active.values()) {
            if (slot.request == null) continue;
            if (!slot.request.isDone()) {
                pending++;
                continue;
            }
            if (slot.request.state() == Future.State.SUCCESS) {
                TextureAsset texture = TextureAsset.load(slot.request.resultNow());
                if (texture != null) slot.show(new TileCache.Entry<>(texture, System.nanoTime()));
            }
            slot.request = null;
            slot.done = true;
        }
        int index = 0;
        for (Tile tile : window.requested()) {
            boolean prefetch = index++ >= window.visible().size();
            Slot slot = active.computeIfAbsent(tile, key -> pool.remove());
            if (slot.done || slot.request != null) continue;
            if (slot.key == null) {
                BitSet known = exploration == null ? null : exploration.mask(tile);
                if (known != null && known.isEmpty()) {
                    slot.done = true;
                    continue;
                }
                slot.setPosition(ORIGIN + tile.left(), ORIGIN + tile.top(), false);
                slot.setSize(tile.span(), tile.span(), false);
                slot.key = new TileCache.Key(playerId, source, tile, satellite, known);
                var cached = cache.take(slot.key);
                if (cached != null) {
                    slot.show(cached);
                    continue;
                }
            }
            // A full worker queue must never delay a hit later in the viewport.
            // Reserve capacity for visible work when the player starts panning again.
            if (pending >= (prefetch ? 1 : 4)) continue;
            BitSet mask = slot.key.mask();
            boolean photo = satellite;
            TileSource provider = source;
            try {
                slot.request = workers.submit(() -> provider.render(tile, photo, mask));
                pending++;
            } catch (RejectedExecutionException busy) {
                pending = 4;
            }
        }
        if (windowChanged) {
            // Evict old prefetches before tiles the player has actually viewed.
            for (Tile tile : window.visible()) active.putLast(tile, active.get(tile));
            windowChanged = false;
        }
    }

    void close() {
        if (closed) return;
        closed = true;
        if (external != null) external.close();
        clearOffline();
        try {
            if (player.isConnected()) {
                player.removeUIElement(backdrop);
                player.closeAllActiveUIWindows();
            }
        } finally {
            invalidate();
        }
    }
}
