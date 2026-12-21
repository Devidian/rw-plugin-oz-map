package de.omegazirkel.risingworld.ozmap.runtime;

import de.omegazirkel.risingworld.ozmap.map.MapService;
import java.util.ArrayList;
import java.util.List;

import de.omegazirkel.risingworld.OZMap;
import de.omegazirkel.risingworld.ozmap.PluginGUI;
import de.omegazirkel.risingworld.ozmap.PluginSettings;
import de.omegazirkel.risingworld.ozmap.ui.MapPlayerPluginData;
import de.omegazirkel.risingworld.ozmap.ui.MapPlayerPluginSettings;
import de.omegazirkel.risingworld.ozmap.ui.MapPluginInfoStatusProvider;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.tools.OZLogger;
import de.omegazirkel.risingworld.tools.settings.PlayerPluginAdminSettings;
import de.omegazirkel.risingworld.tools.ui.InventoryOverlayButtons;
import de.omegazirkel.risingworld.tools.ui.PlayerPluginSettingsOverlay;
import de.omegazirkel.risingworld.tools.ui.PluginInfoStatusProviders;
import de.omegazirkel.risingworld.tools.ui.PluginShortcutVisibility;
import de.omegazirkel.risingworld.tools.ui.SharedIndicatorProvider;
import de.omegazirkel.risingworld.tools.ui.SharedIndicators;
import net.risingworld.api.objects.Player;

public final class MapPluginRuntime {
    public static final String COMMAND = "ozmap";

    final MapService maps;
    private final OZMap plugin;
    private final String pluginName;
    private final PluginSettings settings;
    private final I18n i18n;
    private final PluginGUI gui;
    private final MapPlayerEventHandler events;
    private final List<Runnable> uiRegistrations = new ArrayList<>();

    public MapPluginRuntime(OZMap plugin) {
        this.plugin = plugin;
        pluginName = plugin.getDescription("name");
        settings = PluginSettings.getInstance(plugin);
        i18n = I18n.getInstance(plugin);
        maps = new MapService(plugin, settings, i18n, OZLogger.getInstance(pluginName));
        gui = PluginGUI.getInstance(plugin);
        events = new MapPlayerEventHandler(plugin, pluginName, settings, i18n, gui);
    }

    public void enable() {
        settings.initSettings();
        uiRegistrations.add(maps::stop);
        maps.start();
        gui.openMap = maps::open;
        uiRegistrations.add(() -> gui.openMap = player -> {});
        uiRegistrations.add(() -> PluginShortcutVisibility.unregister(pluginName));
        PluginShortcutVisibility.register(pluginName, player -> MapPlayerPluginSettings.shortcutVisible(pluginName, player));
        uiRegistrations.add(() -> InventoryOverlayButtons.unregisterButtons(pluginName));
        InventoryOverlayButtons.registerButton(pluginName, pluginName, "oz-map",
                event -> gui.openMainMenu(event.getPlayer()));
        uiRegistrations.add(() -> SharedIndicators.unregisterProvider(pluginName));
        SharedIndicators.registerProvider(pluginName, new SharedIndicatorProvider() {
            @Override
            public boolean showIndicator(Player player) {
                return false;
            }

            @Override
            public String getIcon(Player player) {
                return "oz-map";
            }
        });
        String version = plugin.getDescription("version");
        uiRegistrations.add(() -> PluginInfoStatusProviders.unregisterProvider(pluginName));
        PluginInfoStatusProviders.registerProvider(new MapPluginInfoStatusProvider(pluginName, version, COMMAND));
        uiRegistrations.add(PlayerPluginSettingsOverlay.registerScopedPlayerPluginSettings(
                new MapPlayerPluginSettings(pluginName, version)));
        uiRegistrations.add(PlayerPluginSettingsOverlay.registerScopedPlayerPluginData(
                new MapPlayerPluginData(pluginName, version)));
        uiRegistrations.add(PlayerPluginSettingsOverlay.registerScopedPlayerPluginAdminSettings(
                new PlayerPluginAdminSettings(pluginName, version, settings::adminSettingsEntries, settings::initSettings)));
        OZLogger.getInstance(pluginName).info("✅ " + plugin.getName() + " Plugin is enabled version:" + version);
    }

    public void disable() {
        for (Runnable cleanup : uiRegistrations.reversed()) {
            try {
                cleanup.run();
            } catch (RuntimeException | LinkageError ex) {
                System.err.println(pluginName + " UI cleanup failed: " + ex);
            }
        }
        uiRegistrations.clear();
    }

    public void open(Player player) {
        gui.openMainMenu(player);
    }

    public MapPlayerEventHandler events() {
        return events;
    }
}
