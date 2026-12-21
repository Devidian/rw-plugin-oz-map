package de.omegazirkel.risingworld.ozmap.ui;

import de.omegazirkel.risingworld.tools.ui.BasePlayerPluginSettingsPanel;
import de.omegazirkel.risingworld.tools.ui.PlayerPluginSettings;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.OZTools;
import de.omegazirkel.risingworld.tools.ui.InventoryOverlayPanel;
import de.omegazirkel.risingworld.tools.ui.PluginShortcutVisibility;
import net.risingworld.api.objects.Player;


public class MapPlayerPluginSettings extends PlayerPluginSettings {

    public MapPlayerPluginSettings(String pluginLabel, String pluginVersion) {
        this.pluginLabel = pluginLabel;
        this.pluginVersion = pluginVersion;
    }

    public static boolean shortcutVisible(String pluginName, Player player) {
        var settings = OZTools.playerSettings();
        return player != null && settings != null && settings.getBoolean(
                player.getDbID(), PluginShortcutVisibility.playerSettingKey(pluginName)).orElse(true);
    }

    @Override
    public BasePlayerPluginSettingsPanel createPlayerPluginSettingsUIElement(Player uiPlayer) {
        return new BasePlayerPluginSettingsPanel(uiPlayer, pluginLabel) {

            @Override
            protected void redrawContent() {
                flexWrapper.removeAllChilds();
                var shortcut = defaultSettingsContainer();
                shortcut.addChild(defaultSettingsLabel(I18n.getInstance(pluginLabel).get("tc.shortcut.visible", uiPlayer)));
                shortcut.addChild(switchButtons(uiPlayer, shortcutVisible(pluginLabel, uiPlayer), event -> {
                    var preferences = OZTools.playerSettings();
                    if (!uiPlayer.equals(event.getPlayer()) || preferences == null) return;
                    preferences.setBoolean(uiPlayer.getDbID(), PluginShortcutVisibility.playerSettingKey(pluginLabel),
                            !shortcutVisible(pluginLabel, uiPlayer));
                    InventoryOverlayPanel.refreshAllVisible();
                    redrawContent();
                }));
                flexWrapper.addChild(shortcut);
            }

        };
    }

}
