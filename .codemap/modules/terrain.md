# World terrain
<!-- codemap-id: rw-plugin-oz-map/terrain -->

## Responsibility

OZ Map owns exploration, signed viewport transforms and the native overlay.
OZ Tools is required for map access and erasure. Only diagnostic commands
remain available without it. Individual mode clears all unknown pixels before
creating client textures. No Manager dependency is required.

## Source and tests

- [Service](../../src/de/omegazirkel/risingworld/ozmap/map/MapService.java) owns player state, registration and worker lifetime.
- [Exploration](../../src/de/omegazirkel/risingworld/ozmap/map/Exploration.java) stores world-local regions and erases player files.
- [Map visibility](../../src/de/omegazirkel/risingworld/ozmap/map/MapVisibility.java) separates the per-connection selection from persisted visits. Only admins or players on full-map servers can switch. [Tests](../../src-test/MapVisibilityTest.java) check revalidation and defaults.
- [Overlay](../../src/de/omegazirkel/risingworld/ozmap/map/MapOverlay.java) pools native elements and drops stale requests.
- [Layer navigation](../../src/de/omegazirkel/risingworld/ozmap/map/LayerNavigation.java) styles native and external layer switches and labels plugin sections. [Tests](../../src-test/LayerNavigationTest.java) check provider names and selection styles.
- [External layer UI](../../src/de/omegazirkel/risingworld/ozmap/map/ExternalLayerView.java) consumes [viewer sessions](../../src/de/omegazirkel/risingworld/ozmap/map/LayerSession.java). [Tests](../../src-test/LayerSessionTest.java) cover provider replacement, masking, trader, crier, Service NPC and Stargate clustering, administrative layer removal and stale interactions.
- [Native areas](../../src/de/omegazirkel/risingworld/ozmap/map/NativeAreaLayer.java) reads Server.getAllAreas for admins and players with command_showareas. [Projection](../../src/de/omegazirkel/risingworld/ozmap/map/AreaProjection.java) clips X/Z rectangles to explored row runs in individual mode. [Tests](../../src-test/AreaProjectionTest.java) cover overlap, visibility, clipping and limits.
- [Player positions](../../src/de/omegazirkel/risingworld/ozmap/map/PlayerPositions.java) checks Settings_PvP and effective info_showdistance. Only admins receive offline data from the read-only world Player.db. The overlay checks personal exploration even in full terrain mode. [Tests](../../src-test/PlayerPositionsTest.java) cover policy, projection, SQL and colors.
- [Position cache](../../src/de/omegazirkel/risingworld/ozmap/map/PositionCache.java) retains bounded offline samples by player ID per admin view. [Clusters](../../src/de/omegazirkel/risingworld/ozmap/map/PlayerClusters.java) groups authorized, explored viewport positions before the marker limit. [Tests](../../src-test/PlayerClustersTest.java) cover visibility, radius and expiry.
- [Tile](../../src/de/omegazirkel/risingworld/ozmap/map/Tile.java) maps world coordinates to signed addresses.
- [Source](../../src/de/omegazirkel/risingworld/ozmap/map/TileSource.java) masks composite terrain before delivery.
- [Tile window](../../src/de/omegazirkel/risingworld/ozmap/map/TileWindow.java) prioritizes visible tiles and bounds adjacent requests and retained textures. [Tests](../../src-test/TileWindowTest.java) cover panning and zoom isolation.
- [Tile cache](../../src/de/omegazirkel/risingworld/ozmap/map/TileCache.java) transfers masked textures between a visible slot and a bounded idle pool. [Tests](../../src-test/TileCacheTest.java) check isolation, eviction and expiry.
- [Regression tests](../../src-test/MapFoundationTest.java)

## Dependencies

- `rw-map-rendering/publication` — [schema 6 reader](../../src/de/omegazirkel/risingworld/ozmap/map/TileSource.java) uses published metadata and signed PNG paths.
- `rw-plugin-oz-map-renderer/runtime` — [source](../../src/de/omegazirkel/risingworld/ozmap/map/TileSource.java) supports optional native metadata and fixed tile query route. The reader always constructs local paths under the configured directory.
- `rw-plugin-oz-tools/shared-api` — [TileSource](../../src/de/omegazirkel/risingworld/ozmap/map/TileSource.java) shares masking and satellite fallback across HTTP and MapTileBridge. The provider identity participates in cache keys. [Tests](../../src-test/MapFoundationTest.java) cover source changes.
