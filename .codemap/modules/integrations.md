# Optional integration examples for sibling plugin APIs
<!-- codemap-id: rw-plugin-oz-map/integrations -->

## Responsibility

Use [OzIntegration](../../src/de/omegazirkel/risingworld/ozmap/integration/OzIntegration.java) for optional scoped shortcuts, idempotent Wallet transfers and lazy Event handoff. See the [contract](../../docs/optional-oz.md) and [tests](../../src-test/OzIntegrationTest.java). The older bridge subclasses require Tools when loaded.

## Source and tests

- [`MailBridge`](../../src/de/omegazirkel/risingworld/ozmap/MailBridge.java)
- [`WalletBridge`](../../src/de/omegazirkel/risingworld/ozmap/WalletBridge.java)
- [`DiscordBridge`](../../src/de/omegazirkel/risingworld/ozmap/DiscordBridge.java)

See the [repository index](../README.md) for lifecycle, build and cross-repository dependencies.
