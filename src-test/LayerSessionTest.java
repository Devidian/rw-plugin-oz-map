package de.omegazirkel.risingworld.ozmap.map;

import static org.junit.Assert.*;
import static de.omegazirkel.risingworld.tools.bridge.MapLayers.*;
import de.omegazirkel.risingworld.ozmap.PluginSettings;
import java.util.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import net.risingworld.api.Plugin;
import net.risingworld.api.objects.Player;

public class LayerSessionTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();
    private final Viewport view = new Viewport(-50, -50, 50, 50, 2);
    private final List<String> events = new ArrayList<>();
    private boolean denied, failed;
    private String label = "Mine";
    private Exploration visited;
    private final Plugin plugin = new Plugin() {
        @Override public String getPath() { return tmp.getRoot().toString(); }
        public void onEnable() {}
        public void onDisable() {}
    };
    private final Provider fixture = new Provider() {
        public List<Layer> layers(Player viewer) {
            return denied ? List.of() : List.of(new Layer("mine", label, Visibility.ALWAYS_VISIBLE),
                    new Layer("other", "Other", null));
        }
        public List<Element> elements(Player viewer, String layer, Viewport viewport) {
            assertEquals(view, viewport);
            if (failed && layer.equals("mine")) throw new IllegalStateException();
            return List.of(new Element("gps", new Point(20, 20), 0x112233FF, "map", "GPS", true),
                    new Element("claim", new Chunk(-1, -1), 0x12345670, null, "Claim", false),
                    new Element("region", new Rectangle(70, 5, -12, -9), 0xFF, null, "Details", false),
                    new Element("outside", new Point(50, 0), 0xFF, null, "", false));
        }
        public void activate(Player viewer, String layer, String element) { events.add(layer + "/" + element); }
    };

    @Before public void setup() throws Exception {
        visited = new Exploration(tmp.getRoot().toPath(), 1);
        visited.visit(-1, -1, 0);
    }
    @After public void cleanup() { clear(); }
    private LayerSession session(Set<String> restricted) {
        return new LayerSession(null, new MapVisibility(visited, false), restricted, ignored -> events.add("error"));
    }

    @Test public void lateRegistrationIndependentTogglesAndFog() {
        var session = session(Set.of());
        assertTrue(session.refresh(view).controls().isEmpty());
        try (var source = register(plugin, "test", fixture)) {
            var frame = session.refresh(view);
            assertEquals(2, frame.controls().size());
            assertTrue(frame.marks().isEmpty());
            session.toggle(frame.controls().getLast());
            var masked = session.refresh(view).marks();
            assertEquals(2, masked.size());
            assertEquals(new AreaProjection.Box(-32, -32, 0, 0), masked.getFirst().box());
            assertEquals(new AreaProjection.Box(-12, -9, 0, 0), masked.getLast().box());
            session.toggle(frame.controls().getFirst());
            var both = session.refresh(view).marks();
            assertEquals(5, both.size());
            assertEquals("map", both.getFirst().icon());
            assertEquals(new AreaProjection.Box(-12, -9, 50, 5), both.get(2).box());
            failed = true;
            assertEquals(masked, session.refresh(view).marks());
            assertEquals(List.of("error"), events);
        }
        assertTrue(session.refresh(view).marks().isEmpty());
        register(plugin, "test", fixture);
        assertTrue(session.refresh(view).marks().isEmpty());
    }

    @Test public void overrideCanOnlyRestrictAndMalformedSettingsFailClosed() {
        register(plugin, "test", fixture);
        assertTrue(PluginSettings.restrictions("").isEmpty());
        for (String value : List.of("test:mine, other:layer", "bad input", "test:mine,")) {
            var session = session(PluginSettings.restrictions(value));
            session.toggle(session.refresh(view).controls().getFirst());
            assertEquals(2, session.refresh(view).marks().size());
        }
    }

    @Test public void revalidateOnClickAndCloseBeforeAction() {
        var source = register(plugin, "test", fixture);
        var session = session(Set.of());
        session.toggle(session.refresh(view).controls().getFirst());
        var frame = session.refresh(view);
        Runnable close = () -> events.add("close");
        session.activate(frame.marks().get(1), view, close);
        var point = frame.marks().getFirst();
        denied = true;
        session.activate(point, view, close);
        denied = false;
        source.invalidate();
        session.activate(point, view, close);
        assertTrue(events.isEmpty());
        var current = session.refresh(view).marks().getFirst();
        session.activate(current, view, close);
        assertEquals(List.of("close", "mine/gps"), events);
        register(plugin, "test", fixture);
        session.activate(current, view, close);
        assertEquals(2, events.size());
    }

    @Test public void stableSelectionSurvivesRelabelButNotRevocation() {
        var source = register(plugin, "test", fixture);
        var session = session(Set.of());
        session.toggle(session.refresh(view).controls().getFirst());
        label = "Eigene";
        source.invalidate();
        assertEquals(3, session.refresh(view).marks().size());
        denied = true;
        assertTrue(session.refresh(view).controls().isEmpty());
        denied = false;
        assertTrue(session.refresh(view).marks().isEmpty());
    }

    @Test public void providerRemovedDuringCloseCannotReceiveAction() {
        var source = register(plugin, "test", fixture);
        var session = session(Set.of());
        session.toggle(session.refresh(view).controls().getFirst());
        session.activate(session.refresh(view).marks().getFirst(), view, source::close);
        assertTrue(events.isEmpty());
    }

    @Test public void personalModeRemasksSelectedLayersAndRejectsOldClicks() {
        register(plugin, "test", fixture);
        var mode = new MapVisibility(visited, true);
        var session = new LayerSession(null, mode, Set.of("test:mine"), events::add);
        var controls = session.refresh(view).controls();
        controls.forEach(session::toggle);
        var full = session.refresh(view);
        assertEquals(6, full.marks().size());
        mode.update(false, true);
        var personal = session.refresh(view);
        assertEquals(4, personal.marks().size());
        assertTrue(personal.marks().stream().noneMatch(m -> m.id().equals("gps")));
        session.activate(full.marks().getFirst(), view, () -> events.add("close"));
        assertTrue(events.isEmpty());
        mode.update(false, true);
        assertEquals(full, session.refresh(view));
    }

    @Test public void tradersClusterAfterMaskAndSeparateOnZoom() {
        checkClusters("shop", "traders");
    }

    @Test public void criersClusterAfterMaskAndSeparateOnZoom() {
        checkClusters("marketplace", "criers");
    }

    @Test public void servicesClusterAfterMaskAndSeparateOnZoom() {
        checkClusters("service-npc", "services");
    }

    @Test public void gatesClusterAfterMaskAndSeparateOnZoom() {
        checkClusters("stargate", "gates");
    }

    private void checkClusters(String provider, String layerId) {
        var session = session(Set.of(provider + ":" + layerId));
        try (var source = register(plugin, provider, new Provider() {
            public List<Layer> layers(Player viewer) {
                return List.of(new Layer(layerId, "Traders", Visibility.ALWAYS_VISIBLE));
            }
            public List<Element> elements(Player viewer, String layer, Viewport viewport) {
                return List.of(new Element("b", new Point(-12, -1), 1, null, "Bob", false),
                        new Element("a", new Point(-2, -1), 1, null, "Ada", false),
                        new Element("c", new Point(1, -1), 1, null, "Hidden", false));
            }
        })) {
            session.toggle(session.refresh(view).controls().getFirst());
            var marks = session.refresh(view).marks();
            assertEquals(1, marks.size());
            var group = marks.getFirst();
            assertEquals(2, group.count());
            assertEquals("a", group.id());
            assertEquals("Traders (2)\n\nAda\n\nBob", group.tooltip());
            var split = session.refresh(new Viewport(-25, -25, 25, 25, 4)).marks();
            assertEquals(2, split.size());
            assertTrue(split.stream().allMatch(m -> m.count() == 1));
        }
    }

    @Test public void disabledLayerDropsFromOpenViewAndRejectsOldClicks() throws Exception {
        var session = session(Set.of());
        try (var source = register(plugin, "test", fixture)) {
            var control = session.refresh(view).controls().getFirst();
            session.toggle(control);
            var point = session.refresh(view).marks().getFirst();
            var settings = de.omegazirkel.risingworld.tools.settings.JsonSettingsFile.worldSettingsFile(plugin.getPath());
            java.nio.file.Files.writeString(settings, "{\"registeredMapLayers\":{\"test\":{\"mine\":false}}}");
            de.omegazirkel.risingworld.tools.bridge.MapLayerSettings.settingsChanged(settings);
            session.activate(point, view, () -> events.add("closed"));
            assertTrue(events.isEmpty());
            var hidden = session.refresh(view);
            assertEquals(1, hidden.controls().size());
            assertTrue(hidden.marks().isEmpty());
            java.nio.file.Files.writeString(settings, "{}");
            de.omegazirkel.risingworld.tools.bridge.MapLayerSettings.settingsChanged(settings);
            var restored = session.refresh(view);
            assertEquals(2, restored.controls().size());
            assertTrue(restored.marks().isEmpty());
        }
    }
}
