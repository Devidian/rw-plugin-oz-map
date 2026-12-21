package net.jiw.unity.runtime;

import net.risingworld.api.ui.UIZoomView;

/** Native transport boundary for testing the actual API view state. */
public final class PluginUIManager {
    public static void unregisterUIElementForAllPlayers(net.risingworld.api.ui.UIElement element, boolean destroy) {}
    public static void updateHierarchy(net.risingworld.api.ui.UIElement parent, net.risingworld.api.ui.UIElement child) {}
    public static void updateUIElementPickable(net.risingworld.api.ui.UIElement element, int id, boolean pickable) {
        if (element.getID() != id) throw new AssertionError("Wrong marker");
    }

    public static void updateUIZoomView(UIZoomView view, int id) {
        if (view.getID() != id) throw new AssertionError("Wrong zoom view");
    }
}
