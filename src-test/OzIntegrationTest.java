import static org.junit.Assert.*;
import static de.omegazirkel.risingworld.template.integration.OzIntegration.Result.*;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.After;
import org.junit.Test;

import de.omegazirkel.risingworld.MavenTemplate;
import de.omegazirkel.risingworld.template.integration.OzIntegration;
import de.omegazirkel.risingworld.tools.bridge.AuditEvent;
import de.omegazirkel.risingworld.tools.bridge.EventBridge;
import de.omegazirkel.risingworld.tools.ui.PluginMenuManager;
import net.jiw.unity.runtime.PluginManager;

public class OzIntegrationTest {
    private final OzIntegration oz = new OzIntegration(new MavenTemplate());

    @After
    public void cleanup() {
        oz.close();
        PluginManager.tools = PluginManager.wallet = null;
    }

    @Test
    public void providerWithNoVisibleContractsIsIsolated() throws Exception {
        var isolated = new ClassLoader(getClass().getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.startsWith("de.omegazirkel.risingworld.tools.")) throw new ClassNotFoundException(name);
                if (!name.equals(MavenTemplate.class.getName())) return super.loadClass(name, resolve);
                try (var stream = getResourceAsStream(name.replace('.', '/') + ".class")) {
                    byte[] bytes = stream.readAllBytes();
                    return defineClass(name, bytes, 0, bytes.length);
                } catch (java.io.IOException ex) {
                    throw new ClassNotFoundException(name, ex);
                }
            }
        };
        PluginManager.tools = (net.risingworld.api.Plugin) isolated.loadClass(MavenTemplate.class.getName())
                .getConstructor().newInstance();
        assertTrue(oz.toolsAvailable());
        assertFalse(oz.shortcutAvailable());
        assertFalse(oz.eventsAvailable());
        assertEquals(UNAVAILABLE, transfer());
        PluginManager.tools = new MavenTemplate();
        assertTrue(oz.shortcutAvailable());
    }

    @Test
    public void eventsAreLazyAndOnlyConfirmHandoff() throws Exception {
        PluginManager.tools = new MavenTemplate();
        assertFalse(oz.eventsAvailable());
        assertEquals(UNAVAILABLE, oz.publish(null, "start", "", () -> { throw new AssertionError(); }));
        var captured = new AtomicReference<AuditEvent>();
        try (var registration = EventBridge.register(captured::set)) {
            assertTrue(oz.eventsAvailable());
            assertNull(captured.get());
            assertEquals(SUCCESS, oz.publish(null, "start", "", () -> "hello"));
            assertEquals("hello", captured.get().message().resolve("en"));
            assertEquals("Example", captured.get().plugin());
            assertEquals("default", captured.get().channel());
            assertEquals(FAILED, oz.publish(null, "start", "", () -> { throw new IllegalStateException(); }));
        }
        try (var registration = EventBridge.register(event -> { throw new IllegalStateException(); })) {
            assertEquals(FAILED, oz.publish(null, "start", "", () -> "hello"));
        }
        assertFalse(oz.eventsAvailable());
    }

    @Test
    public void scopedShortcutFollowsToolsLifetime() throws Exception {
        assertEquals(UNAVAILABLE, oz.registerShortcut("key", "label", p -> {}));
        PluginManager.tools = new MavenTemplate();
        assertTrue(oz.shortcutAvailable());
        var field = PluginMenuManager.class.getDeclaredField("scopedMenus");
        field.setAccessible(true);
        var menus = (java.util.Map<?, ?>) field.get(null);
        for (int i = 0; i < 2; i++) {
            assertEquals(SUCCESS, oz.registerShortcut("key", "label", p -> {}));
            assertEquals(1, menus.size());
        }
        PluginManager.tools = null;
        assertFalse(oz.shortcutAvailable());
        assertTrue(menus.isEmpty());
        PluginManager.tools = new MavenTemplate();
        assertEquals(SUCCESS, oz.registerShortcut("key", "label", p -> {}));
        oz.close();
        assertTrue(menus.isEmpty());
        assertFalse(oz.toolsAvailable());
    }

    public static final class Reply {
        public boolean success;
    }

    public static final class Wallet extends MavenTemplate {
        int calls;
        Reply reply;
        public Reply transferIdempotent(int from, int to, long value, String reason, String currency,
                String origin, String id) {
            calls++;
            if (!"Example".equals(origin) || !"order-1".equals(id)) throw new IllegalArgumentException();
            return reply;
        }
    }

    private OzIntegration.Result transfer() {
        return oz.transfer(1, 2, 10, "order", "coins", "order-1");
    }

    @Test
    public void onlyExplicitWalletConfirmationSucceeds() {
        assertEquals(UNAVAILABLE, transfer());
        PluginManager.tools = new MavenTemplate();
        assertEquals(UNAVAILABLE, transfer());
        PluginManager.wallet = new MavenTemplate();
        assertEquals(UNAVAILABLE, transfer());
        var wallet = new Wallet();
        PluginManager.wallet = wallet;
        assertEquals(FAILED, transfer());
        wallet.reply = new Reply();
        assertEquals(FAILED, transfer());
        wallet.reply.success = true;
        assertEquals(SUCCESS, transfer());
        assertEquals(3, wallet.calls);
        PluginManager.wallet = null;
        assertEquals(UNAVAILABLE, transfer());
        assertEquals(3, wallet.calls);
    }
}
