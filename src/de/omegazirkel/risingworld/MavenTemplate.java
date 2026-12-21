package de.omegazirkel.risingworld;

import de.omegazirkel.risingworld.template.runtime.TemplateRuntime;

import net.risingworld.api.Plugin;
import net.risingworld.api.events.EventMethod;
import net.risingworld.api.events.Listener;
import net.risingworld.api.events.player.PlayerCommandEvent;
import net.risingworld.api.events.player.PlayerSpawnEvent;

/**
 * Rising World entry point. This is intentionally the plugin's only event
 * listener; all runtime and feature logic is delegated below {@code template}.
 */
public class MavenTemplate extends Plugin implements Listener {
    private TemplateRuntime runtime;

    @Override
    public void onEnable() {
        runtime = new TemplateRuntime(this);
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
}
