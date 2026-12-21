package de.omegazirkel.risingworld.template.runtime;

import java.util.ArrayList;
import java.util.List;

import de.omegazirkel.risingworld.MavenTemplate;
import de.omegazirkel.risingworld.template.PluginGUI;
import de.omegazirkel.risingworld.template.PluginSettings;
import de.omegazirkel.risingworld.template.ui.TemplatePlayerPluginData;
import de.omegazirkel.risingworld.template.ui.TemplatePlayerPluginSettings;
import de.omegazirkel.risingworld.template.ui.TemplatePluginInfoStatusProvider;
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

public final class TemplatePluginRuntime {
    public static final String COMMAND = "mt";

    private final MavenTemplate plugin;
    private final String pluginName;
    private final PluginSettings settings;
    private final I18n i18n;
    private final PluginGUI gui;
    private final TemplatePlayerEventHandler events;
    private final List<Runnable> uiRegistrations = new ArrayList<>();

    public TemplatePluginRuntime(MavenTemplate plugin) {
        this.plugin = plugin;
        pluginName = plugin.getDescription("name");
        settings = PluginSettings.getInstance(plugin);
        i18n = I18n.getInstance(plugin);
        gui = PluginGUI.getInstance(plugin);
        events = new TemplatePlayerEventHandler(plugin, pluginName, settings, i18n, gui);
    }

    public void enable() {
        settings.initSettings();
        uiRegistrations.add(() -> PluginShortcutVisibility.unregister(pluginName));
        PluginShortcutVisibility.register(pluginName, player -> true);
        uiRegistrations.add(() -> InventoryOverlayButtons.unregisterButtons(pluginName));
        InventoryOverlayButtons.registerButton(pluginName, "Open", "maven-template",
                event -> gui.openMainMenu(event.getPlayer()));
        uiRegistrations.add(() -> SharedIndicators.unregisterProvider(pluginName));
        SharedIndicators.registerProvider(pluginName, new SharedIndicatorProvider() {
            @Override
            public boolean showIndicator(Player player) {
                return false;
            }

            @Override
            public String getIcon(Player player) {
                return "maven-template";
            }
        });
        String version = plugin.getDescription("version");
        uiRegistrations.add(() -> PluginInfoStatusProviders.unregisterProvider(pluginName));
        PluginInfoStatusProviders.registerProvider(new TemplatePluginInfoStatusProvider(pluginName, version, COMMAND));
        uiRegistrations.add(PlayerPluginSettingsOverlay.registerScopedPlayerPluginSettings(
                new TemplatePlayerPluginSettings(pluginName, version)));
        uiRegistrations.add(PlayerPluginSettingsOverlay.registerScopedPlayerPluginData(
                new TemplatePlayerPluginData(pluginName, version)));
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

    public TemplatePlayerEventHandler events() {
        return events;
    }
}
