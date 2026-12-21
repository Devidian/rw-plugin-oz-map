# Lifecycle, player events, configuration and UI examples
<!-- codemap-id: rw-plugin-maven-template/runtime -->

## Responsibility

Lifecycle, player events, configuration and UI examples. Adapt the supplied classes and PluginSettings when creating a plugin. The descriptor entry class is the sole Rising World Listener and delegates to focused classes.

[TemplateRuntime](../../src/de/omegazirkel/risingworld/template/runtime/TemplateRuntime.java) owns the settings timer and optional integrations. [StandaloneCommands](../../src/de/omegazirkel/risingworld/template/runtime/StandaloneCommands.java) supplies text fallback. Run the [packaged smoke test](../../scripts/verify-optional-oz.sh) after packaging.

## Source and tests

- [`MavenTemplate`](../../src/de/omegazirkel/risingworld/MavenTemplate.java)
- [`TemplatePluginRuntime`](../../src/de/omegazirkel/risingworld/template/runtime/TemplatePluginRuntime.java)
- [`TemplatePlayerEventHandler`](../../src/de/omegazirkel/risingworld/template/runtime/TemplatePlayerEventHandler.java)
- [`PluginSettings`](../../src/de/omegazirkel/risingworld/template/PluginSettings.java)
- [`PluginGUI`](../../src/de/omegazirkel/risingworld/template/PluginGUI.java)

See the [repository index](../README.md) for lifecycle, build and cross-repository dependencies.
