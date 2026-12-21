package de.omegazirkel.risingworld;

import de.omegazirkel.risingworld.ozmap.runtime.MapRuntime;

import net.risingworld.api.Plugin;
import net.risingworld.api.events.EventMethod;
import net.risingworld.api.events.Listener;
import net.risingworld.api.events.player.PlayerCommandEvent;
import net.risingworld.api.events.player.PlayerSpawnEvent;

/**
 * Rising World entry point. This is intentionally the plugin's only event
 * listener; all runtime and feature logic is delegated below {@code ozmap}.
 */
public class OZMap extends Plugin implements Listener {
    private MapRuntime runtime;

    @Override
    public void onEnable() {
        runtime = new MapRuntime(this);
        runtime.enable();
        registerEventListener(this);
    }

    @Override
    public void onDisable() {
        if (runtime != null) {
            runtime.disable();
            runtime = null;
        }
    }

    @EventMethod
    public void onPlayerCommand(PlayerCommandEvent event) {
        runtime.onPlayerCommand(event);
    }

    @EventMethod
    public void onPlayerSpawnEvent(PlayerSpawnEvent event) {
        runtime.onPlayerSpawn(event);
    }

    @EventMethod
    public void disconnect(net.risingworld.api.events.player.PlayerDisconnectEvent event) {
        runtime.disconnect(event);
    }

    @EventMethod
    public void enter(net.risingworld.api.events.player.PlayerEnterChunkEvent event) {
        runtime.enter(event);
    }

    @EventMethod
    public void zoom(net.risingworld.api.events.player.ui.PlayerUIZoomViewChangeEvent event) {
        runtime.zoom(event);
    }

    @EventMethod
    public void permissionsChanged(net.risingworld.api.events.player.PlayerPermissionGroupChangeEvent event) {
        runtime.permissionsChanged(event);
    }

    @EventMethod
    public void adminRemoved(net.risingworld.api.events.general.RemoveAdminEvent event) {
        runtime.adminRemoved(event);
    }
}
