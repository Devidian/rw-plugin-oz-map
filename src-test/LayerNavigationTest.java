package de.omegazirkel.risingworld.ozmap.map;

import static org.junit.Assert.*;
import org.junit.Test;
import de.omegazirkel.risingworld.tools.ui.AdvancedBaseButton.State;

public class LayerNavigationTest {
    @Test public void providerNamesPreserveAcronyms() {
        assertEquals("GPS", LayerNavigation.title("gps"));
        assertEquals("Land Claim", LayerNavigation.title("land-claim"));
        assertEquals("Service NPC", LayerNavigation.title("service-npc"));
        assertEquals("Marketplace", LayerNavigation.title("marketplace"));
        assertEquals("Custom Layer", LayerNavigation.title("custom_layer"));
    }

    @Test public void selectionChangesAppearanceOnly() {
        var states = LayerNavigation.states("Private Marker", event -> {});
        assertEquals(State.DEFAULT, states[0].state());
        assertNotEquals(states[0].state(), states[1].state());
        assertEquals("Private Marker", states[0].label());
        assertEquals(states[0].label(), states[1].label());
        assertSame(states[0].callback(), states[1].callback());
        assertNotEquals(states[0].backgroundColor(), states[1].backgroundColor());
        assertNotEquals(states[0].textColor(), states[1].textColor());
        assertNotEquals(states[0].borderColor(), states[1].borderColor());
    }
}
