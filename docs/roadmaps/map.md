# OZ Map backlog

M1 through M8 are accepted on Development. Grouped layer navigation was also accepted on Development.

Follow-up accepted on Development: per-plugin administration of registered layers and personally known Stargates. See the owning plugin settings to disable layers independently of exploration.

## Milestone 1 — Map Foundation

### Configuration and access

- Provide `/ozmap` as the default map command and a corresponding radial menu entry.
- Opening the map requires a native map item in the player's inventory.
- If the required item is missing, display a localized chat warning.
- The map is available only when `mapTileUrl` is configured.
- Handle invalid configuration and unavailable tile sources gracefully.
- Provide administrator settings for:
  - `mapTileUrl`
  - Whether players can see the complete available map or only their individually explored chunks.
  - Exploration radius in chunks, ranging from 0 to 5.
- Reuse the existing Admin Utils exploration-radius semantics where applicable.
- Default to individual exploration and radius 0.

### Map overlay

Create a dedicated map overlay with approximately 10% screen-relative margins on all sides.

Layout:

- Header with map title and close action.
- Scrollable left sidebar reserved for available layers, grouped by provider where applicable.
- Remaining space dedicated to the map viewport.
- Zoom and pan using the native `UIZoomView` and `PlayerUIZoomViewChangeEvent`, introduced in Rising World 0.9.4.5.
- Center the map on the player's current position whenever opened.
- Display the player's own position.
- Provide an action to recenter the map.
- Display world coordinates, north orientation and map scale where reliably supported.
- Display player heading if supported without unnecessary complexity.

### Tile rendering

- Consume the existing renderer publication contract and metadata.
- Verify tile addressing, dimensions, coordinate orientation and available resolution levels against the renderer and existing Manager implementation.
- Use LOD tiles as the default base map.
- Offer satellite imagery when available, falling back to LOD for missing satellite tiles.
- Do not require changes to the renderer or Manager unless a verified contract limitation makes them necessary.
- Load only visible tiles and a bounded surrounding area.
- Reuse UI elements and bound resource consumption.
- Avoid blocking network operations on the game thread.
- Handle missing tiles, failed requests and outdated viewport requests gracefully.
- Define sensible zoom limits based on available map data and native UI capabilities.
- Centralize transformations between world coordinates, horizontal chunks, renderer tiles and map UI coordinates.
- Correctly support negative world coordinates and tile boundaries.

### Player exploration

Maintain persistent, world-specific exploration data for each player.

- Track visited horizontal chunks independently of whether the map overlay is open.
- Record exploration even when complete map visibility is enabled.
- Update exploration when entering a different horizontal chunk.
- Include surrounding chunks according to the configured exploration radius.
- Use a compact sparse representation suitable for large worlds, preferably region-based bitsets if appropriate.
- Avoid one database write per movement event or individual chunk.
- Persist exploration progress across reconnects and server restarts.
- Apply exploration restrictions before delivering restricted map content to the player wherever supported by the native UI and renderer contract.
- Fog of war must not be bypassable through a player-controlled layer toggle.
- Integrate player-owned exploration data with the established erasure infrastructure.

### Milestone 1 acceptance criteria

- The map cannot be opened without the required map item or configured tile source.
- Opening the map centers it on the current player position.
- Zooming, panning and recentering work without coordinate drift.
- Tile placement remains correct across positive and negative coordinates.
- Missing satellite tiles fall back to LOD.
- Missing or unavailable tiles do not break the overlay.
- Tile and UI resource usage remains bounded during extended navigation.
- Exploration radius values from 0 to 5 behave correctly.
- Exploration persists across reconnects and restarts and remains isolated between players and worlds.
- Switching between complete and individual map visibility preserves exploration progress.
- Repeatedly opening and closing the map does not leak UI elements, requests or scheduled tasks.

## Milestone 2 — Player Positions

Add a toggleable player-position layer.

- On PvP servers, this layer is available to administrators only.
- Use the established server PvP classification and administrator checks.
- Online players are displayed in green.
- Offline players are displayed at their last known position using an absence-based color gradient:
  - Yellow immediately after logout.
  - Continuous transition to red at 14 days.
  - Continuous transition from red to black at 30 days.
  - Black for longer absences.
- Tooltips display the player name and last-online information where applicable.
- Online player positions are visible only if the represented player has `info.showdistance` or the viewing player is an administrator.
- Apply equivalent privacy restrictions to offline positions to prevent logout-based disclosure.
- Unauthorized positions must not be delivered to the viewing client.
- Use existing authoritative player data where available.
- Update visible positions at a bounded rate rather than on every movement event.

## Milestone 3 — Native Areas

Add a toggleable native-area layer.

- Use the native area database or its supported API as the authoritative source.
- Do not introduce an OZ Land Claim dependency.
- Render areas as horizontal 2D projections.
- Support overlapping areas and negative coordinates.
- Provide available and authorized area details in tooltips.
- Reflect area creation, modification and removal without requiring a server restart.

## Milestone 4 — External Layer Provider Bridge

Introduce a shared map-layer integration contract in OZ Tools.

- Support registration and deregistration of external layer providers.
- Support multiple independently toggleable layers per provider.
- Use stable provider, layer and element identifiers.
- Support world-coordinate points, horizontal chunk coordinates and rectangular areas.
- Allow providers to define visual attributes, icons, colors, tooltips and optional interaction callbacks.
- Keep coordinate transformations, viewport clipping, zoom behavior and UI lifecycle within OZ Map.
- Keep domain-specific authorization and gameplay actions within the provider.
- Prefer declarative rendering descriptors over unrestricted draw callbacks.
- Add custom rendering callbacks only if verified requirements cannot be satisfied by standard element types.
- Support player-specific and viewport-specific data retrieval.
- Support efficient refresh or invalidation of changed layer data.
- Handle late registration, provider removal, plugin reload and missing optional providers.
- Providers must remain functional when OZ Map is not installed.
- Reuse the same rendering foundation for built-in and external layers where appropriate.

Verify the public contract against the requirements of Milestones 5–8 before finalizing it.

## Milestone 5 — Land Claim Integration

Implement an optional map-layer provider in OZ Land Claim.

- Provide independently toggleable layers for own, foreign and administrative claims.
- Render claimed horizontal chunks using the established claim-type colors with partial transparency.
- Determine claim ownership and classification relative to the viewing player.
- Display authorized claim details in tooltips.
- Reflect claim creation, ownership changes and removal.
- Avoid exposing unauthorized claim information.

## Milestone 6 — Shop Integration

Implement an optional map-layer provider in OZ Shop.

- Display trader locations as map markers.
- Tooltips include trader name, account balance, owner and next goods cycle.
- Obtain financial and shop information through the existing authoritative services.
- Apply existing visibility and authorization rules.
- Reflect trader creation, relocation and removal.

## Milestone 7 — Marketplace Integration

Implement an optional map-layer provider in OZ Marketplace.

- Display market crier NPC locations as map markers.
- Tooltips include NPC name, account balance and owner.
- Apply existing visibility and authorization rules.
- Reflect NPC creation, relocation and removal.

## Milestone 7.1 — Service NPC Integration

- Show live Restorers and Augmenters together on the optional service-npc:services layer.
- Group nearby services separately from traders and criers after visibility checks.
- Show name, role and owner. Only managers see available account balances.
- Verify movement, removal, zoom and permissions on Development.

## Milestone 8 — GPS Integration

Implement an optional map-layer provider in OZ GPS.

- Provide four independently toggleable layers:
  - Static markers
  - Private markers
  - Group markers
  - Global markers
- Use distinct colors for each marker type.
- Apply existing marker visibility rules for the viewing player.
- Tooltips display marker name, icon and applicable teleport restrictions.
- Clicking an eligible marker opens the existing native teleport confirmation workflow.
- Restricted markers must not initiate teleportation.
- Revalidate permissions, zone restrictions, cooldowns, costs and other existing GPS rules when the action is executed.
- OZ GPS remains the sole owner of teleport authorization and execution.
- Do not duplicate teleport or financial logic in OZ Map.

## Fog of War and Layer Visibility

Exploration restrictions apply to terrain imagery independently of overlay visibility.

Support two exploration visibility policies for map layers:

- `EXPLORED_ONLY`: Elements are visible only within chunks explored by the viewing player.
- `ALWAYS_VISIBLE`: Authorized elements may also be displayed within unexplored chunks without revealing the underlying terrain.

These names describe the intended semantics, not mandatory Java identifiers.

### Default policies

| Layer | Policy |
|---|---|
| Own player position | ALWAYS_VISIBLE |
| Other player positions | EXPLORED_ONLY |
| Native areas | EXPLORED_ONLY |
| Own land claims | ALWAYS_VISIBLE |
| Foreign land claims | EXPLORED_ONLY |
| Administrative land claims | EXPLORED_ONLY |
| Shop traders | ALWAYS_VISIBLE |
| Marketplace NPCs | ALWAYS_VISIBLE |
| Service NPCs | ALWAYS_VISIBLE |
| Personally known Stargates | ALWAYS_VISIBLE |
| Static GPS markers | ALWAYS_VISIBLE |
| Private GPS markers | ALWAYS_VISIBLE |
| Group GPS markers | ALWAYS_VISIBLE |
| Global GPS markers | ALWAYS_VISIBLE |

### Rules

- External layer providers declare their default exploration visibility policy.
- Unspecified policies default to `EXPLORED_ONLY`.
- Administrators may enforce `EXPLORED_ONLY` for individual layers.
- Administrator overrides must not weaken provider-defined restrictions.
- Exploration visibility never bypasses provider authorization, permissions, ownership, privacy or gameplay restrictions.
- Elements spanning multiple chunks must be clipped to explored regions when using `EXPLORED_ONLY`.
- Hidden elements must not expose tooltips or interaction targets.
- Visible elements within unexplored regions must not reveal underlying terrain imagery.
- Players cannot bypass exploration restrictions through layer toggles.
- When complete map visibility is enabled, exploration-based filtering is unnecessary, but all other authorization rules remain effective.

Consider these requirements in Milestone 1 when designing the rendering foundation. Implement the public provider policy contract in Milestone 4 and apply the corresponding policies as each layer is introduced.
