# Lifecycle, player events, configuration and UI examples
<!-- codemap-id: rw-plugin-oz-map/runtime -->

## Responsibility

OZ Map owns exploration and the native viewport. See [terrain](terrain.md) for tile delivery and visibility rules. The descriptor entry class is the sole Rising World Listener and delegates to focused classes.

[MapRuntime](../../src/de/omegazirkel/risingworld/ozmap/runtime/MapRuntime.java) owns the settings timer and optional integrations. [StandaloneCommands](../../src/de/omegazirkel/risingworld/ozmap/runtime/StandaloneCommands.java) supplies text fallback. Run the [packaged smoke test](../../scripts/verify-optional-oz.sh) after packaging.

## Source and tests

- [`OZMap`](../../src/de/omegazirkel/risingworld/OZMap.java)
- [`MapPluginRuntime`](../../src/de/omegazirkel/risingworld/ozmap/runtime/MapPluginRuntime.java)
- [`MapPlayerEventHandler`](../../src/de/omegazirkel/risingworld/ozmap/runtime/MapPlayerEventHandler.java)
- [`PluginSettings`](../../src/de/omegazirkel/risingworld/ozmap/PluginSettings.java)
- [`PluginGUI`](../../src/de/omegazirkel/risingworld/ozmap/PluginGUI.java)

See the [repository index](../README.md) for lifecycle, build and cross-repository dependencies.
