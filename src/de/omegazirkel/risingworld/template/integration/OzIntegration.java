package de.omegazirkel.risingworld.template.integration;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.risingworld.api.Plugin;
import net.risingworld.api.callbacks.Callback;
import net.risingworld.api.objects.Player;

/** One instance per enabled plugin, used on the server thread. */
public final class OzIntegration implements AutoCloseable {
    public enum Result { UNAVAILABLE, FAILED, SUCCESS }

    private static final String ROOT = "de.omegazirkel.risingworld.tools.";
    private final Plugin owner;
    private Plugin tools;
    private Shortcut shortcut;
    private Events events;
    private Wallet wallet;
    private Plugin checkedWallet;
    private boolean transferSupported;
    private Runnable remove;
    private boolean closed;

    public OzIntegration(Plugin owner) {
        this.owner = Objects.requireNonNull(owner);
    }

    private interface Lookup<T> {
        T resolve() throws ReflectiveOperationException;
    }

    private static <T> T optional(Lookup<T> lookup) {
        try {
            return lookup.resolve();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            return null;
        }
    }

    private Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(ROOT + name, false, tools.getClass().getClassLoader());
    }

    public boolean toolsAvailable() {
        Plugin current = closed ? null : optional(() -> owner.getPluginByName("OZ - Tools"));
        if (tools != current) {
            unregisterShortcut();
            tools = current;
            checkedWallet = null;
            transferSupported = false;
            shortcut = current == null ? null : optional(this::resolveShortcut);
            events = current == null ? null : optional(this::resolveEvents);
            wallet = current == null ? null : optional(this::resolveWallet);
        }
        return current != null;
    }

    private record Shortcut(Constructor<?> item, Method register) {}

    private Shortcut resolveShortcut() throws ReflectiveOperationException {
        Class<?> item = type("ui.MenuItem");
        Method register = type("ui.PluginMenuManager").getMethod("registerScopedPluginMenu", item);
        if (register.getReturnType() != Runnable.class) return null;
        return new Shortcut(item.getConstructor(String.class, String.class, String.class, Callback.class), register);
    }

    public boolean shortcutAvailable() {
        return toolsAvailable() && shortcut != null;
    }

    public Result registerShortcut(String iconKey, String label, Consumer<Player> action) {
        if (!shortcutAvailable()) return Result.UNAVAILABLE;
        if (action == null) return Result.FAILED;
        Runnable handle = optional(() -> {
            Object item = shortcut.item.newInstance(owner.getName(), iconKey, label, (Callback<Player>) action::accept);
            return (Runnable) shortcut.register.invoke(null, item);
        });
        if (handle == null) return Result.FAILED;
        unregisterShortcut();
        remove = handle;
        return Result.SUCCESS;
    }

    public void unregisterShortcut() {
        Runnable handle = remove;
        remove = null;
        if (handle != null) optional(() -> {
            handle.run();
            return true;
        });
    }

    private record Events(Method publish, Method create, Method literal) {}

    private Events resolveEvents() throws ReflectiveOperationException {
        Class<?> message = type("bridge.EventMessage");
        Method publish = type("bridge.EventBridge").getMethod("publish", Supplier.class);
        if (publish.getReturnType() != boolean.class) return null;
        return new Events(publish, type("bridge.AuditEvent").getMethod("create", Player.class, message,
                String.class, String.class, String.class), message.getMethod("literal", String.class));
    }

    public boolean eventsAvailable() {
        if (!toolsAvailable() || events == null) return false;
        // The bridge only evaluates a supplier with a live provider. Null never reaches its callback.
        boolean[] active = { false };
        optional(() -> events.publish.invoke(null, (Supplier<Object>) () -> {
            active[0] = true;
            return null;
        }));
        return active[0];
    }

    public Result publish(Player player, String code, String channel, Supplier<String> text) {
        if (!toolsAvailable() || events == null) return Result.UNAVAILABLE;
        Events api = events;
        boolean[] attempted = { false };
        Object accepted = optional(() -> api.publish.invoke(null, (Supplier<Object>) () -> {
            attempted[0] = true;
            return optional(() -> api.create.invoke(null, player, api.literal.invoke(null, text.get()),
                    code, owner.getName(), channel));
        }));
        if (Boolean.TRUE.equals(accepted)) return Result.SUCCESS;
        return attempted[0] || accepted == null ? Result.FAILED : Result.UNAVAILABLE;
    }

    private record Wallet(Object bridge, Method supported, Method transfer, Method success) {}

    private Wallet resolveWallet() throws ReflectiveOperationException {
        Class<?> bridge = type("bridge.WalletBridge");
        Method transfer = bridge.getMethod("transferIdempotent", int.class, int.class, long.class,
                String.class, String.class, String.class, String.class);
        Method success = transfer.getReturnType().getMethod("success");
        if (success.getReturnType() != boolean.class) return null;
        return new Wallet(bridge.getConstructor(Plugin.class).newInstance(owner),
                bridge.getMethod("hasPlayerTransferApi"), transfer, success);
    }

    public boolean walletAvailable() {
        if (!toolsAvailable() || wallet == null) return false;
        Plugin current = optional(() -> owner.getPluginByName("OZ - Wallet"));
        if (checkedWallet != current) {
            checkedWallet = current;
            transferSupported = current != null
                    && Boolean.TRUE.equals(optional(() -> wallet.supported.invoke(wallet.bridge)));
        }
        return transferSupported;
    }

    public Result transfer(int payer, int payee, long amount, String reason, String currency, String correlationId) {
        if (!walletAvailable()) return Result.UNAVAILABLE;
        if (correlationId == null || correlationId.isBlank() || amount <= 0) return Result.FAILED;
        Object confirmed = optional(() -> {
            Object response = wallet.transfer.invoke(wallet.bridge, payer, payee, amount, reason,
                    currency, owner.getName(), correlationId);
            return wallet.success.invoke(response);
        });
        return Boolean.TRUE.equals(confirmed) ? Result.SUCCESS : Result.FAILED;
    }

    @Override
    public void close() {
        closed = true;
        toolsAvailable();
    }
}
