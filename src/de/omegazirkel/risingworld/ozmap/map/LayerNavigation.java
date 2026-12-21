package de.omegazirkel.risingworld.ozmap.map;

import java.util.Locale;
import de.omegazirkel.risingworld.tools.ui.*;
import de.omegazirkel.risingworld.tools.ui.AdvancedBaseButton.State;
import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import net.risingworld.api.callbacks.Callback;
import net.risingworld.api.events.player.ui.PlayerUIElementClickEvent;
import net.risingworld.api.ui.*;
import net.risingworld.api.ui.style.*;

/** Sidebar rows use the Tools navigation palette and keep their labels on selection. */
final class LayerNavigation {
    private LayerNavigation() {}

    static AdvancedButton button(String label, Callback<PlayerUIElementClickEvent> action) {
        return AdvancedButtonFactory.custom(states(label, action));
    }

    static AdvancedButtonState[] states(String label, Callback<PlayerUIElementClickEvent> action) {
        int accent = UITheme.color("navigation.activeBorder", 0xD7AE55FF);
        int selected = UITheme.color("navigation.activeBackground", 0x3A2D18D8);
        return new AdvancedButtonState[] {
                new AdvancedButtonState(State.DEFAULT, UITheme.color("separator.secondary", 0x5E4A25FF),
                        UITheme.color("navigation.background", 0x181713C8), UITheme.color("text.primary", 0xF4F0E6FF),
                        accent, UITheme.color("navigation.hover", 0x2A2419E8), label, action),
                new AdvancedButtonState(State.EXTRA_1, accent, selected, UITheme.color("text.accent", 0xF2C766FF),
                        accent, selected, label, action) };
    }

    static void active(AdvancedButton button, boolean enabled) {
        State state = enabled ? State.EXTRA_1 : State.DEFAULT;
        if (button.getState() == state) return;
        button.setState(state);
        button.setBorder(enabled ? 2 : 1);
        button.setHoverBorderWidth(enabled ? 2 : 1);
    }

    static void row(UIElement element, MapOverlay.Layout layout) {
        element.setPivot(Pivot.UpperLeft);
        element.style.flexShrink.set(0);
        element.style.position.set(Position.Relative);
        element.style.width.set(96, Unit.Percent);
        element.style.height.set(layout.buttonHeight(), Unit.Pixel);
        element.style.marginBottom.set(5, Unit.Pixel);
    }

    static String title(String id) {
        return switch (id) {
            case "gps" -> "GPS";
            case "service-npc" -> "Service NPC";
            default -> {
                var name = new StringBuilder();
                for (String word : id.split("[-_.]+")) {
                    if (word.isEmpty()) continue;
                    if (!name.isEmpty()) name.append(' ');
                    name.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
                }
                yield name.toString();
            }
        };
    }

    static UIElement heading(String provider, MapOverlay.Layout layout) {
        var row = new UIElement();
        row(row, layout);
        row.setPickable(false);
        row.style.marginBottom.set(1, Unit.Pixel);
        row.style.marginTop.set(4, Unit.Pixel);
        row.style.flexDirection.set(FlexDirection.Row);
        row.style.alignItems.set(Align.Center);
        var label = new UILabel(title(provider));
        label.setPickable(false);
        label.setPivot(Pivot.UpperLeft);
        label.style.position.set(Position.Relative);
        label.style.marginLeft.set(8, Unit.Pixel);
        label.style.marginRight.set(8, Unit.Pixel);
        label.setFont(Font.DefaultBold);
        label.setFontSize(Math.clamp(layout.buttonHeight() * .52f, 12, 16));
        label.setFontColor(UITheme.color("text.accent", 0xF2C766FF));
        label.setTextAlign(TextAnchor.MiddleCenter);
        label.setTextWrap(false);
        row.addChild(rule());
        row.addChild(label);
        row.addChild(rule());
        return row;
    }

    private static UIElement rule() {
        var line = new UIElement();
        line.setPickable(false);
        line.setPivot(Pivot.UpperLeft);
        line.style.position.set(Position.Relative);
        line.style.flexGrow.set(1);
        line.style.height.set(1, Unit.Pixel);
        line.setBackgroundColor(UITheme.color("separator.secondary", 0x5E4A25FF));
        return line;
    }
}
