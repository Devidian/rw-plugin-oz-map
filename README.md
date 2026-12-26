# OZ Map

[Local map setup / Karteneinrichtung](https://github.com/Devidian/rw-plugin-oz-renderer/blob/main/SETUP.md)

Use `/ozmap` with a native map in your inventory. The OZ radial menu and
`/ozmap menu` offer the map and plugin information. Drag to pan, scroll to
zoom and use Recenter to return to your position. The toolbar switches between terrain and available satellite imagery. The status bar below the map shows the view
center, north, approximate scale, heading and selected imagery.

## My map and Full map

The toolbar shows the current view. Admins can always switch. Other players can switch when the server enables `completeMap`. The first view follows the server default. Reopening retains the selection until disconnect, plugin reload or settings reload. Zoom, imagery, position and layer selection stay unchanged.

My map masks unexplored terrain and clips areas and exploration-dependent layers. Full map displays published terrain without recording extra visits. Provider permissions and player position privacy still apply. Losing admin rights restores My map immediately on a restricted server.

## Installation

Use Java 25, Rising World 0.9.4.5 and OZ Tools 0.44.0 or later.
Without Tools only diagnostic commands are available. No Manager or other
plugin is required. Install the local Tools build first, then run
`mvn -B test` and `mvn -B -DskipTests package`. Install the contents of
`dist/OZMap` as a plugin folder.

## External layers

Each provider’s admin panel includes Registered map layers. All switches default to on. Disabling a layer removes it from all maps, including full and admin views. Re-enabling makes it selectable again. Stargate markers show only personally known gates in the current world and cluster separately from NPCs.

The sidebar groups available layers under each plugin name. Active buttons use the navigation accent, a filled background and a thicker border. Click again to turn a layer off.

Plugins can register independent layers through the OZ Tools MapLayers API. Available layers start off in each open map. Each provider controls its labels, visible objects and actions. Clicking an interactive symbol closes the map before the provider opens its workflow. Without providers no extra buttons appear.

In individual terrain mode, external layers default to explored chunks. A provider can request wider visibility. Set `exploredOnlyLayers` to comma-separated `provider:layer` IDs to narrow that visibility. Empty means no overrides. Invalid nonempty IDs restrict every external layer. Full terrain mode bypasses exploration clipping only. Provider authorization always applies.

Build with the Tools version containing MapLayers. Existing installations with the M3 erasure API but no MapLayers retain the built-in layers only.

## Native areas

Admins and players with the effective `command_showareas` permission can toggle Areas in the sidebar. Each opening starts with the layer off. Colors distinguish native areas and may repeat. Hover over the small i for names at that point in priority order. Zoom in for small areas. Admins also see hidden names, IDs and priorities. Permission assignments are never displayed.

In individual exploration mode, only explored parts of each area appear. Full terrain mode removes that clipping. The map shows up to 128 visible pieces and 12 entries per tooltip. The enabled layer checks the native server API about every 1.2 seconds. No Land Claim plugin is needed.

## Player positions

Enable Players in the sidebar for the current map session. Only personally explored chunks show other players, even with full terrain enabled. On PvP servers or when the server classification is unknown, only admins can use this layer. On PvE servers, other viewers see online players with effective `info.showdistance` permission. Offline permissions cannot be verified from Player.db, so only admins see offline positions.

Online markers are green. Offline markers fade from yellow to red after 14 days and black after 30 days. Hover for the name and online status or last known time in UTC. Markers within 35 screen pixels of a group anchor share a numbered marker. Click a group to center on its anchor and double the zoom up to 8×. Hover for online and offline counts and up to twelve names. Green means at least one member is online. Otherwise the most recent logout determines the color. Your own marker stays separate.

Each view displays up to 128 markers or groups. Positions refresh about every 1.2 seconds, sooner after viewport changes. Admin views prefetch up to 512 recent records across twice the viewport width and height every six seconds or when leaving the prefetched area. Up to 1024 offline records survive for at most 30 seconds in the open view. Closing the layer or losing admin access clears them.

## Player settings

Use Show plugin shortcut to hide the inventory and main menu shortcut for your character. The command remains available.

## Tile reuse

Each open map has 80 display slots. Visible terrain gets priority from the center out. Spare slots can preload one ring of adjacent tiles and retain recently viewed terrain at the same zoom level. Exploration masking applies to every request.

Returning to an area reuses rendered textures for up to five minutes from loading. The server keeps at most 256 inactive tiles across all players, evicting the oldest inactive entries first. The cache matches the player, source, imagery, zoom, coordinates and exact exploration mask. Closing the map retains eligible tiles. Disconnect, erasure and settings reload clear affected entries.

## World settings

Configure these through the Tools admin panel or the world settings JSON.

- `mapTileUrl` is the HTTP(S) server directory containing schema 6
  `metadata.json`, for example `https://tiles.example.org/server-abc/`.
  For OZ Map Renderer use the game query origin plus `/plugins/oz---map-renderer/`. Enable public map publication only if the entire map may be read outside the game.
  The metadata URL or LOD URL ending in `/{z}/{x}/{y}.png` also works.
  Use the publication matching this world. Empty disables opening.
- `completeMap` defaults to false. Enabling it starts everyone in Full map and allows switching to My map.
  Exploration tracking continues in either mode.
- `explorationRadius` defaults to 0. Values 0–5 reveal a square of
  (2r+1)² horizontal chunks around each visited chunk.

Settings reload closes active maps. Missing photo pixels show terrain where
available. Unpublished tiles remain blank. Individual mode sends only masked
imagery. Access to an independently public tile host is outside the plugin.

Exploration lives in the world's `oz-map/exploration` folder. Keep the
matching Tools and map erasure providers installed while data exists.
See [runtime checks](RUNTIME_TESTING.md) and [backlog](docs/roadmaps/map.md).
Nearby Shop traders, market criers and Service NPCs group separately by layer. Each group shares a numbered marker. Hover for details on up to six traders or click to zoom in.
