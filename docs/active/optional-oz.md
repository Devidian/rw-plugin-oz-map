# Optional OZ runtime

The template owns lifecycle, typed adapters and standalone commands. Tools owns menu registrations and bridge semantics. Wallet owns transaction outcomes. Keep the existing Maven coordinates and UI examples.

- [x] Inspect descriptor, class linkage, scoped handles, watcher and bridge contracts.
- [x] Isolate optional classes and preserve settings, translations and commands.
- [x] Test absent, partial, replaced and failing providers. Never replay a transfer or infer success.
- [x] Compile guide examples and inspect ZIP/JAR for bundled providers.

Rollback by restoring the previous plugin distribution with matching Tools. Preserve world settings. No ledger or schema migration.

## Validation

- [x] Java 25 package, four bridge tests, guide compilation and two isolated lifecycle cycles. Wallet uses a test provider with the real Tools bridge. Event tests cover absent and throwing callbacks.
- [x] Dedicated server ready in all three configurations. Standalone reports no capabilities, Tools alone registers the shortcut, and adding Wallet and Events enables both bridges.
- [ ] With one player, check standalone help, info and welcome after editing the active JSON file. With Tools, check that exactly one shortcut opens the radial menu before and after reload and that Info opens the shared dialog.
- [ ] Consumer acceptance for a paid feature requires two test accounts. Transfer 10 units once, repeat with the same correlation ID and verify just one debit and one credit. With Wallet absent expect UNAVAILABLE and no fulfillment. The template does not initiate payments on startup.
- [x] Full plugin reload completed and shortcut registration succeeded again. Events enabled after the template on reload. Its initial availability was false. Late registration is covered by the bridge test, with no live post-reload event dispatched.
