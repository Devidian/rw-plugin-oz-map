package de.omegazirkel.risingworld.ozmap.map;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import de.omegazirkel.risingworld.tools.bridge.MapSetupBridge;
import de.omegazirkel.risingworld.tools.bridge.MapTileBridge;
import java.util.concurrent.*;
import de.omegazirkel.risingworld.ozmap.PluginSettings;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.tools.OZLogger;
import de.omegazirkel.risingworld.tools.privacy.PlayerErasureService;
import net.risingworld.api.Server;
import net.risingworld.api.assets.TextureAsset;
import net.risingworld.api.World;
import net.risingworld.api.Timer;
import net.risingworld.api.objects.*;
import net.risingworld.api.events.player.ui.PlayerUIZoomViewChangeEvent;

public final class MapService {
    private final net.risingworld.api.Plugin plugin;
    private final PluginSettings settings;
    private final I18n language;
    private final OZLogger log;
    private final Path directory = World.getWorldFolder().toPath().resolve("oz-map/exploration");
    private final Map<Integer, MapVisibility> visibility = new HashMap<>();
    private final Map<Integer, Exploration> records = new HashMap<>();
    // 256 idle 256² RGBA textures across all players (64 MiB uncompressed pixel data).
    private final TileCache<TextureAsset> cache = new TileCache<>(256, System::nanoTime, TextureAsset::dispose);
    private final Map<Player, MapOverlay> views = new HashMap<>();
    private final Map<Player, Future<TileSource>> opening = new HashMap<>();
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(32), Thread.ofPlatform().daemon().name("oz-map-", 0).factory());
    private final Timer timer = new Timer(.075f, .075f, -1, this::tick);
    private PlayerErasureService.Registration erasure;
    private int ticks;
    private Future<TileSource> probe;
    private String checkedUrl;
    private Runnable unregister = () -> {};
    private Object generation;
    private String playerDatabase;

    public MapService(net.risingworld.api.Plugin plugin, PluginSettings settings, I18n language, OZLogger log) {
        this.plugin = plugin;
        this.settings = settings;
        this.language = language;
        this.log = log;
    }

    public void start() {
        erasure = PlayerErasureService.register("map", request -> {
            int id = request.playerDbId();
            for (Player viewer : List.copyOf(views.keySet()))
                if (viewer.getDbID() == id) close(viewer);
            visibility.remove(id);
            cache.forget(id);
            views.values().forEach(MapOverlay::forgetPlayers);
            records.remove(id);
            Exploration.erase(directory, id);
            return true;
        });
        settings.onChange = this::closeAll;
        unregister = MapSetupBridge.register("map", () -> Map.of("version", plugin.getDescription("version"),
                "mode", settings.sourceMode,
                "url", Boolean.toString(!settings.mapTileUrl.isBlank()),
                "local", Boolean.toString(settings.localSource() && MapTileBridge.identity() != null)),
                (player, action) -> player.isAdmin() && switch (action) {
                    case LOCAL -> settings.selectSource("local");
                    case DISABLED -> settings.selectSource("disabled");
                    default -> false;
                });
        timer.start();
        for (Player p : Server.getAllPlayers()) track(p);
    }

    private static boolean hasMap(Player player) {
        for (var type : Inventory.SlotType.values()) {
            var items = player.getInventory().getItems(type);
            if (items == null) continue;
            for (var item : items)
                if (item != null && "map".equals(item.getName())) return true;
        }
        return false;
    }

    public void track(Player player) {
        track(player, player.getChunkPosition());
    }

    public void track(Player player, net.risingworld.api.utils.Vector3i chunk) {
        int id = player.getDbID();
        if (id <= 0) return;
        try {
            Exploration record = records.get(id);
            if (record == null) {
                if (PlayerErasureService.isPending(id)) return;
                record = new Exploration(directory, id);
                records.put(id, record);
            }
            if (record.visit(chunk.x, chunk.z, settings.explorationRadius)) {
                var view = views.get(player);
                if (view != null) view.explorationChanged();
            }
        } catch (IOException ex) {
            log.error("Exploration read failed: " + ex);
        }
    }

    private void warn(Player player, String key) {
        player.sendTextMessage(language.get("tc.ozmap." + key, player));
    }

    public void open(Player player) {
        if (erasure == null || opening.containsKey(player)) return;
        if (!hasMap(player)) {
            warn(player, "missing");
            return;
        }
        close(player);
        if (!settings.localSource() && settings.externalSource().isBlank()) {
            warn(player, player.isAdmin() ? "nosource" : "unavailable");
            return;
        }
        try {
            checkGeneration();
            if (settings.localSource()) {
                Object current = generation;
                if (current == null) {
                    warn(player, player.isAdmin() ? "renderer" : "unavailable");
                    return;
                }
                opening.put(player, workers.submit(() -> TileSource.local(current)));
                return;
            }
            var base = TileSource.directory(settings.externalSource());
            opening.put(player, workers.submit(() -> TileSource.open(base)));
        } catch (IllegalArgumentException | RejectedExecutionException ex) {
            warn(player, "unavailable");
        }
    }

    private void checkGeneration() {
        Object current = settings.localSource() ? MapTileBridge.identity() : null;
        if (current != generation) {
            closeAll();
            generation = current;
        }
    }

    private void checkSource() {
        checkGeneration();
        if (!settings.externalSource().equals(checkedUrl)) {
            checkedUrl = settings.externalSource();
            if (probe != null) probe.cancel(true);
            probe = null;
            if (!checkedUrl.isBlank()) {
                try {
                    var uri = TileSource.directory(checkedUrl);
                    probe = workers.submit(() -> TileSource.open(uri));
                } catch (IllegalArgumentException | RejectedExecutionException ex) {
                    log.warn("Cannot check map source: " + ex.getClass().getSimpleName());
                }
            }
        }
        if (probe != null && probe.isDone()) {
            if (probe.state() == Future.State.SUCCESS)
                log.info("OZ Map metadata verified: schema 6, satellite=" + probe.resultNow().satellite());
            else log.warn("Map metadata unavailable: " + probe.exceptionNow().getClass().getSimpleName());
            probe = null;
        }
    }

    private String playerDatabasePath() {
        if (playerDatabase == null) {
            var database = plugin.getWorldDatabase(net.risingworld.api.database.WorldDatabase.Target.Players);
            playerDatabase = database.getPath();
        }
        return playerDatabase;
    }

    private void tick() {
        if (erasure == null) return;
        ticks++;
        checkSource();
        for (Player player : List.copyOf(opening.keySet())) {
            var future = opening.get(player);
            if (!future.isDone()) continue;
            opening.remove(player);
            if (!player.isConnected()) continue;
            track(player);
            var record = records.get(player.getDbID());
            if (!hasMap(player)) warn(player, "missing");
            else if (future.state() != Future.State.SUCCESS || record == null)
                warn(player, player.isAdmin() && record != null ? "metadata" : "unavailable");
            else {
                try {
                    views.put(player, new MapOverlay(player, language, future.resultNow(), cache,
                            visibility.computeIfAbsent(player.getDbID(), id -> new MapVisibility(record, settings.completeMap)),
                            settings.exploredOnlyLayers, log, () -> close(player)));
                } catch (RuntimeException | LinkageError failure) {
                    log.error("Cannot open map: " + failure);
                    warn(player, "unavailable");
                }
            }
        }
        for (Player player : List.copyOf(views.keySet())) {
            try {
                if (!player.isConnected()) {
                    disconnect(player);
                    continue;
                }
                MapOverlay view = views.get(player);
                view.tick(workers);
                if (ticks % 8 == 0) view.updateMarker();
                if (ticks % 4 == 0) view.refreshLayers(ticks % 16 == 0);
                if (ticks % 16 == 0 || (ticks % 4 == 0 && view.needsPlayerRefresh()))
                    view.refreshPlayers(this::playerDatabasePath, workers, log);
            } catch (RuntimeException | LinkageError failure) {
                log.error("Map view failed: " + failure);
                close(player);
            }
        }
        if (ticks % 200 == 0) {
            workers.purge();
            cache.prune();
            for (Exploration record : records.values()) flush(record);
        }
    }

    public void change(PlayerUIZoomViewChangeEvent event) {
        var view = views.get(event.getPlayer());
        if (view != null) view.change(event);
    }

    private boolean flush(Exploration record) {
        try {
            record.flush();
            return true;
        } catch (IOException ex) {
            log.error("Exploration write failed: " + ex);
            return false;
        }
    }

    public void permissionsChanged(int id) {
        views.forEach((viewer, view) -> {
            view.removePlayer(id);
            if (viewer.getDbID() == id) view.revokeLayers();
        });
    }

    public void adminRemoved(String uid) {
        views.forEach((viewer, view) -> {
            if (viewer.getUID().equals(uid)) {
                view.adminRemoved();
                view.forgetPlayers();
                view.revokeLayers();
            }
        });
    }

    public void disconnect(Player player) {
        close(player);
        int id = player.getDbID();
        visibility.remove(id);
        permissionsChanged(id);
        cache.forget(id);
        var record = records.get(id);
        if (record != null && flush(record)) records.remove(id);
    }

    private void close(Player player) {
        var request = opening.remove(player);
        if (request != null) request.cancel(true);
        var view = views.remove(player);
        if (view != null) {
            try {
                view.close();
            } catch (RuntimeException | LinkageError failure) {
                log.error("Map cleanup failed: " + failure);
            }
        }
    }

    private void closeAll() {
        if (probe != null) probe.cancel(true);
        probe = null;
        checkedUrl = null;
        List.copyOf(opening.keySet()).forEach(this::close);
        List.copyOf(views.keySet()).forEach(this::close);
        visibility.clear();
        cache.clear();
    }

    public void stop() {
        settings.onChange = () -> {};
        unregister.run();
        timer.kill();
        if (erasure != null) erasure.close();
        erasure = null;
        workers.shutdownNow();
        closeAll();
        records.values().forEach(this::flush);
        records.clear();
    }
}
