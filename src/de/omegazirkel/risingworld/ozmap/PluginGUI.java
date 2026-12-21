package de.omegazirkel.risingworld.ozmap;

import java.util.ArrayList;
import java.util.List;

import de.omegazirkel.risingworld.tools.ui.AssetManager;
import de.omegazirkel.risingworld.tools.ui.MenuItem;
import de.omegazirkel.risingworld.tools.ui.PluginInfoStatusProviders;
import de.omegazirkel.risingworld.tools.ui.PluginMenuManager;
import net.risingworld.api.Plugin;
import net.risingworld.api.objects.Player;

public class PluginGUI {
    private static PluginGUI instance = null;
    private String pluginName;

    private PluginGUI() {

    }

    public static PluginGUI getInstance(Plugin p) {

        AssetManager.loadIconFromPlugin(p, "oz-map");
        PluginGUI gui = getInstance();
        gui.pluginName = p.getDescription("name");
        return gui;
    }

    public static PluginGUI getInstance() {
        if (instance == null) {
            instance = new PluginGUI();
        }
        return instance;
    }

    public java.util.function.Consumer<Player> openMap = player -> {};

    public void openMainMenu(Player uiPlayer) {
        List<MenuItem> menuItems = new ArrayList<>();
        var t = de.omegazirkel.risingworld.tools.I18n.getInstance(pluginName);
        menuItems.add(new MenuItem(pluginName, "oz-map", t.get("tc.ozmap.title", uiPlayer), player -> {
            player.hideRadialMenu(true);
            openMap.accept(player);
        }));
        menuItems.add(new MenuItem(pluginName, "info-status", t.get("tc.ozmap.details", uiPlayer), player -> {
            player.hideRadialMenu(true);
            PluginInfoStatusProviders.show(player, pluginName);
        }));
        menuItems.add(MenuItem.closeMenu(uiPlayer));
        PluginMenuManager.showMenu(uiPlayer, menuItems);
    }

}
