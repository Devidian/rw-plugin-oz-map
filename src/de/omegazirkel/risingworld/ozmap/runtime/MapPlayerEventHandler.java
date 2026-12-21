package de.omegazirkel.risingworld.ozmap.runtime;

import de.omegazirkel.risingworld.OZMap;
import de.omegazirkel.risingworld.ozmap.PluginGUI;
import de.omegazirkel.risingworld.ozmap.PluginSettings;
import de.omegazirkel.risingworld.tools.Colors;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.tools.ui.PluginInfoStatusProviders;
import net.risingworld.api.events.player.PlayerCommandEvent;
import net.risingworld.api.events.player.PlayerSpawnEvent;
import net.risingworld.api.objects.Player;

/** Event workflow delegate. It is deliberately not a Rising World Listener. */
public final class MapPlayerEventHandler {
    private final OZMap plugin;
    private final String pluginName;
    private final PluginSettings settings;
    private final I18n i18n;
    private final PluginGUI gui;
    private final Colors colors = Colors.getInstance();

    MapPlayerEventHandler(OZMap plugin, String pluginName, PluginSettings settings, I18n i18n,
            PluginGUI gui) {
        this.plugin = plugin;
        this.pluginName = pluginName;
        this.settings = settings;
        this.i18n = i18n;
        this.gui = gui;
    }

    public void onPlayerCommand(PlayerCommandEvent event) {
        Player player = event.getPlayer();
        String[] commandParts = event.getCommand().split(" ", 2);
        if (!commandParts[0].equals("/" + MapPluginRuntime.COMMAND)) {
            return;
        }
        if (commandParts.length < 2) {
            gui.openMap.accept(player);
            return;
        }
        switch (commandParts[1]) {
            case "info", "status" -> PluginInfoStatusProviders.show(player, pluginName);
            case "menu" -> gui.openMainMenu(player);
            case "help" -> player.sendTextMessage(colors.okay + plugin.getName() + ":> " + colors.endTag
                    + i18n.get("tc.cmd.help", player).replace("PH_PLUGIN_CMD", MapPluginRuntime.COMMAND));
            case "open" -> gui.openMap.accept(player);
            default -> player.sendTextMessage(i18n.get("tc.err.cmd.unknown", player)
                    .replace("PH_PLUGIN_CMD", MapPluginRuntime.COMMAND));
        }
    }

    public void onPlayerSpawn(PlayerSpawnEvent event) {
        if (!settings.enableWelcomeMessage) {
            return;
        }
        Player player = event.getPlayer();
        player.sendTextMessage(i18n.get("tc.msg.plugin.welcome", player.getSystemLanguage())
                .replace("PH_PLUGIN_NAME", plugin.getDescription("name"))
                .replace("PH_PLUGIN_CMD", MapPluginRuntime.COMMAND)
                .replace("PH_PLUGIN_VERSION", plugin.getDescription("version")));
    }
}
