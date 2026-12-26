# OZ Map

## [0.2.0] - 2026-12-26

- Select local, external, automatic or disabled map sources. Keep manual URLs and discard stale provider generations.
- Accept the optional OZ Map Renderer native directory for both terrain and satellite tiles while retaining external schema 6 support.

## [0.1.0] - 2026-12-22

Carry a native map and use `/ozmap` to explore the world. Pan, zoom, recenter and switch between terrain and available satellite images. Administrators and players with full map access can switch back to their own discoveries.

Toggle player positions, native areas and optional plugin layers. Click a group to zoom in. Permissions still apply in full view. Set `mapTileUrl` to the published tile directory containing this world’s schema 6 `metadata.json`. Leaving it empty disables the map.

Requires Rising World 0.9.4.5 and OZ Tools 0.42.0 or later.
