# Optional OZ integrations

Use one `OzIntegration` per enabled plugin on the server thread. The template already creates it in `TemplateRuntime`. Adapt that instance when adding features. The example below is a separate minimal plugin entry point.

## Build and installation

Use JDK 25 and the bundled Rising World PluginAPI 0.9.4. The retained UI and compatibility examples compile against `com.github.devidian:rw-plugin-oz-tools:0.31.3` (provided, optional). Resolve it from GitHub Packages or install the matching Tools tag locally as in CI. A running server, Wallet, and Events are unnecessary for compilation. Maven relocates only Gson into the plugin namespace so the original JSON catalogs and settings work standalone.

Run `mvn -B clean package` and `scripts/verify-optional-oz.sh`. Install the distribution folder in Plugins. Rename **all** template packages including the Gson relocation, classes, metadata and icons in a derived plugin. Rising World shares the plugin loader, so duplicate classes can shadow another plugin.

For shared UI install compatible OZ Tools before the plugin. Add OZ Wallet for transfers and an EventBridge provider such as OZ Events for reporting. Use a full plugin reload after changing installations.

## Example

```java
import de.omegazirkel.risingworld.template.integration.OzIntegration;
import de.omegazirkel.risingworld.template.integration.OzIntegration.Result;
import net.risingworld.api.Plugin;
import net.risingworld.api.objects.Player;

class Example extends Plugin {
    private OzIntegration oz;

    @Override public void onEnable() {
        oz = new OzIntegration(this);
        if (oz.shortcutAvailable()) {
            oz.registerShortcut("info-status", getName(), this::showInfo);
        }
    }

    // Also call this from the normal command handler without Tools.
    void showInfo(Player player) {
        player.sendTextMessage(getName() + " " + getDescription("version"));
    }

    Result pay(int payer, int payee, String currency, String orderId) {
        if (!oz.walletAvailable()) return Result.UNAVAILABLE;
        return oz.transfer(payer, payee, 10L, "order", currency, orderId);
    }

    Result report(Player player, String userText) {
        return oz.publish(player, "note", "default", () -> userText);
    }

    @Override public void onDisable() {
        if (oz != null) oz.close();
    }
}
```

## Contracts and fallback

- `toolsAvailable()` checks the plugin registry. Capabilities are independent snapshots. Each call checks Tools identity and discards old handles on change. Discovery uses public signatures from the Tools loader once per instance. After `close()` the facade stays unavailable. Create a fresh instance on enable.
- `shortcutAvailable()` requires the scoped menu API. Registration replaces the previous entry by plugin name. `SUCCESS` confirms a cleanup handle. Call `unregisterShortcut()` to remove it early. Keep commands available even if a player hides the bar.
- `walletAvailable()` checks the Wallet bridge's player transfer API. Pass database IDs, a positive integer amount in the provider's units, currency identifier and a durable unique correlation ID. Only explicit bridge confirmation yields `SUCCESS`. `UNAVAILABLE` means the capability check prevented dispatch. `FAILED` includes rejection, invalid input and uncertain outcomes. Withhold fulfillment, retain the order ID and reconcile with Wallet before retrying. Never invent a new ID to replay a payment. The facade stores no balances or orders.
- `eventsAvailable()` probes the lazy supplier overload with a null result. This checks provider presence without sending an event. Prefer calling `publish` directly. Text is evaluated only with a provider and passed as a literal. Pass null for a server occurrence. Tools snapshots the player, timestamp and origin. `SUCCESS` confirms normal callback return only. Persistence and forwarding are best effort. No provider yields `UNAVAILABLE`, construction or callback failure yields `FAILED`. Keep gameplay independent of reporting.
- Without compatible shared UI, `/mt`, `open`, `info` and `status` show translated text. Help, unknown commands and the welcome setting use the shipped JSON files. The entry class cannot implement Tools' FileChangeListener without a hard link. A lifecycle-owned Rising World timer checks the active settings file every two seconds. Tools-specific dialogs, admin metadata and indicators require shared UI.
- Keep Tools types out of entry signatures, standalone paths and static initializers. The old Mail, Discord and Wallet subclasses are Tools-only examples. To extend the facade, inspect the provider's public contract, add an independently resolved adapter and typed result, release registrations on close, and test missing, incompatible and replaced providers. Never copy a bridge, bundle Tools, add a required OZ descriptor dependency or implement provider business logic here.
