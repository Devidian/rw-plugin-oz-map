package de.omegazirkel.risingworld.ozmap.runtime;

import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import java.nio.file.attribute.FileTime;

import de.omegazirkel.risingworld.OZMap;
import de.omegazirkel.risingworld.ozmap.PluginSettings;
import de.omegazirkel.risingworld.ozmap.integration.OzIntegration;
import net.risingworld.api.events.player.PlayerCommandEvent;
import net.risingworld.api.events.player.PlayerSpawnEvent;
import net.risingworld.api.objects.Player;
import net.risingworld.api.Timer;

/** Keeps the optional Tools UI off the entry class's linkage path. */
public final class MapRuntime {
    private final OZMap plugin;
    private final PluginSettings settings;
    private final OzIntegration oz;
    private MapPluginRuntime ui;
    private StandaloneCommands standalone;
    private boolean running;
    private Path file;
    private FileTime modified;
    private final Timer watcher = new Timer(2, 2, -1, this::checkSettings);

    public MapRuntime(OZMap plugin) {
        this.plugin = plugin;
        settings = PluginSettings.getInstance(plugin);
        oz = new OzIntegration(plugin);
    }

    public void enable() {
        running = true;
        if (oz.toolsAvailable()) {
            try {
                ui = new MapPluginRuntime(plugin);
                ui.enable();
            } catch (RuntimeException | LinkageError incompatible) {
                fallback(incompatible);
            }
        } else {
            fallback(null);
        }
        var shortcut = oz.registerShortcut("oz-map", plugin.getName(), this::open);
        System.out.println(plugin.getName() + " enabled: shared UI=" + (ui != null) + ", shortcut=" + shortcut
                + ", Wallet=" + oz.walletAvailable() + ", events=" + oz.eventsAvailable());
        file = settings.worldFile();
        modified = modificationTime();
        watcher.start();
    }

    // The entry class cannot implement Tools' FileChangeListener on a standalone server.
    private FileTime modificationTime() {
        try {
            return Files.getLastModifiedTime(file);
        } catch (IOException missing) {
            return null;
        }
    }

    private void checkSettings() {
        if (!running) return;
        FileTime current = modificationTime();
        if (!java.util.Objects.equals(current, modified)) {
            modified = current;
            if (ui == null) settings.loadStandalone();
            else {
                try {
                    settings.initSettings(file.toString());
                } catch (RuntimeException | LinkageError ex) {
                    fallback(ex);
                }
            }
        }
    }

    private void fallback(Throwable cause) {
        if (cause != null) System.err.println(plugin.getName() + " using standalone commands: " + cause);
        if (ui != null) ui.disable();
        ui = null;
        settings.loadStandalone();
        standalone = new StandaloneCommands(plugin, settings);
    }

    public void disable() {
        running = false;
        watcher.kill();
        oz.close();
        if (ui != null) ui.disable();
    }

    private void open(Player player) {
        if (!running) return;
        if (ui != null) {
            try {
                ui.open(player);
                return;
            } catch (RuntimeException | LinkageError ex) {
                fallback(ex);
            }
        }
        standalone.open(player);
    }

    public void onPlayerCommand(PlayerCommandEvent event) {
        if (ui != null) {
            try {
                ui.events().onPlayerCommand(event);
                return;
            } catch (LinkageError incompatible) {
                fallback(incompatible);
            }
        }
        standalone.command(event);
    }

    public void onPlayerSpawn(PlayerSpawnEvent event) {
        if (ui != null) {
            try {
                ui.maps.track(event.getPlayer());
                ui.events().onPlayerSpawn(event);
                return;
            } catch (LinkageError incompatible) {
                fallback(incompatible);
            }
        }
        standalone.spawn(event);
    }

    public void disconnect(net.risingworld.api.events.player.PlayerDisconnectEvent event) {
        if (ui != null) ui.maps.disconnect(event.getPlayer());
    }

    public void enter(net.risingworld.api.events.player.PlayerEnterChunkEvent event) {
        if (ui != null && !event.isCancelled()
                && (event.getOldChunkCoordinates().x != event.getNewChunkCoordinates().x
                || event.getOldChunkCoordinates().z != event.getNewChunkCoordinates().z))
            ui.maps.track(event.getPlayer(), event.getNewChunkCoordinates());
    }

    public void zoom(net.risingworld.api.events.player.ui.PlayerUIZoomViewChangeEvent event) {
        if (ui != null) ui.maps.change(event);
    }

    public void permissionsChanged(net.risingworld.api.events.player.PlayerPermissionGroupChangeEvent event) {
        if (ui != null && !event.isCancelled()) ui.maps.permissionsChanged(event.getPlayer().getDbID());
    }

    public void adminRemoved(net.risingworld.api.events.general.RemoveAdminEvent event) {
        if (ui != null && !event.isCancelled()) ui.maps.adminRemoved(event.getPlayerUID());
    }
}
