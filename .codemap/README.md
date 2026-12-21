# rw-plugin-oz-map
<!-- codemap-id: rw-plugin-oz-map -->

## Purpose

In-game terrain map and exploration. The [plugin descriptor](../src/resources/plugin.yml) names [OZMap](../src/de/omegazirkel/risingworld/OZMap.java) as its lifecycle entry.

## Modules

- [Terrain](modules/terrain.md) — native map, tile requests and persistent exploration.

- [runtime](modules/runtime.md) — Lifecycle, player events, configuration and UI examples.
- [integrations](modules/integrations.md) — Optional integration examples for sibling plugin APIs.

## Build and tests

[Maven](../pom.xml) defines the Java build. Follow [repository validation](../AGENTS.md) for packaging, API checks and runtime validation.

## Dependencies

- `rw-plugin-oz-tools/shared-api` — provided at compile time, required for maps and player erasure. [Evidence](../pom.xml)
- `rw-plugin-oz-tools/ui-settings` — the runtime retains scoped menu and provider registrations and retires them on disable. [Runtime](../src/de/omegazirkel/risingworld/ozmap/runtime/MapPluginRuntime.java)
