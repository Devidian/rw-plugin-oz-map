# Map foundation acceptance

Use a disposable test world with matching renderer data and two test characters.

1. Check startup for shared UI, shortcut registration and schema 6. With no
   map item, both command and radial action must warn in the player language.
   Blank, invalid and unreachable URLs must leave the overlay closed.
2. With the item, open on both sides of X/Z zero. Compare a known landmark
   against the renderer at 32 and 64 block boundaries. Verify north, heading,
   recentering after movement, native drag and scroll, marker and scale.
3. Switch imagery over satellite gaps. Expect terrain underneath and blank
   space for absent terrain. Repeat across explored boundaries. Unknown
   terrain must stay hidden even during rapid layer and viewport changes.
4. Visit fresh chunks with the map closed at radii 0 through 5. Expect squares
   of width 1, 3, 5, 7, 9 and 11. Turn complete visibility on, move, turn it
   off, reconnect and restart. Only visited terrain should remain visible.
   Check the other character and a separate world for isolation.
5. Pan for 15 minutes and reopen 50 times. Check for stale imagery, cursor
   lock, growth of live textures, requests or timers and post-close updates.
6. Only with explicit test-character erasure approval, run the Tools workflow.
   Confirm the player file and temporary file disappear, other files remain,
   and a second pass is harmless.

## Overlay regression

At 1280×720, 2560×1440 and ultrawide, check the header icon and title,
empty layer sidebar, aligned compact toolbar and single-line status bar.
The mode button shows the current mode and switches only when satellite
imagery is available. Recenter after panning and compare marker and tile
boundaries with the original location. Click both halves of the corner X
on separate openings. Hover over the
green marker at both zoom limits to check the localized position tooltip.
Close via the header and immediately move and turn without pressing Escape.
Repeat from the radial menu. At radius zero a new player sees one chunk.

Verify the Modern and Classic map icons at menu size and compare the panel
with the active Tools theme. Pan the marker toward each edge, hover over it
and zoom. The tooltip should follow the marker and vanish offscreen. Verify
that dragging elsewhere in the viewport still pans the map.

## Shortcuts and cache

Disable Show plugin shortcut, reopen inventory and the Tools menu and reconnect.
The shortcut should remain hidden for this player only. Check /ozmap still
opens the map with the required item, then re-enable the shortcut.
Pan from A to B and back at fixed zoom within five minutes. Already loaded
tiles should reappear without renderer requests. Repeat after expiry to check
fresh downloads. Explore a new chunk in a partially visible tile and ensure
its old mask is replaced. Check a second player cannot see that exploration.

## Fast pan

At a fixed zoom, drag several viewport widths along explored terrain and
immediately return. Compare gaps around the marker against the previous
build. Repeat with satellite enabled. Check unknown terrain stays hidden
and old levels disappear when zooming. Monitor frame rate and network use.

## M2 player positions
Check the entire toggle and its label fit below the title. Hold the mouse down while dragging. Other markers must move with terrain before release and keep their size while zooming.

1. On PvE, enable Players with two connected characters. Grant and revoke
   info.showdistance on the target. Check the viewer sees the green marker
   and name only on grant. Disconnect the target and verify removal.
2. Repeat as admin. Check the last saved location, UTC tooltip and absence
   color after the next database read. Demote the viewer with the map open.
   Verify the offline marker disappears. On PvP the toggle must disappear too.
3. Compare the other marker to the target's own marker at the same center and
   zoom. Pan, zoom, recenter and check overlapping tooltips. Cross an unexplored
   boundary in both terrain policies. Check that no unknown position is sent.
4. Close and reopen. The layer starts off. Check server logs for database,
   permission or UI errors and verify no reads continue after closing.

## M2.1 marker cache and clusters

- Pan away and back with Players enabled. Disconnect one character while watching unrelated markers. Verify these markers stay visible.
- Zoom out over a group. Check the count, names, online totals and green or most recent offline color. Click to center and zoom. At maximum zoom coincident players remain grouped.
- Verify that the viewer, unknown chunks and hidden players never affect counts or tooltips. Revoke admin while a read is pending. No cached offline markers should return.

## M3 native areas

1. Open a map as admin, then as a player with and without command_showareas.
   Check the initial off state, toggle, loss of access and independent Players layer.
2. On a disposable world create overlapping areas across negative X/Z and a
   chunk boundary. Hide one name. Verify the fill, priority order at the i
   marker and hidden name handling. Only admins should see IDs and priorities.
3. Pan, zoom and recenter with both layers enabled. Check marker tooltips,
   drag outside the i targets and confirm unknown chunks have no area targets.
   Repeat with full terrain enabled. No permission assignments should appear.
4. Rename, move and delete the test areas while the map is open. Verify
   changes on the next refresh without restarting. Restore any test permissions.

## M4 external layer bridge

Open with no provider and verify all built-in layers. Register a provider
while open. Toggle two layers independently, drag, zoom and compare positions
at negative chunk boundaries. Test partial fog and stricter per-layer settings.
Revoke authorization while hovering and invalidate. The old action must fail.
Check a permitted click closes the map before a provider dialog opens.
Unload and re-register while viewing. Old controls disappear and replacements
start off. Verify provider gameplay with OZ Map absent.

## Personal and full view

- With completeMap off, a regular player has no switch. Admins start in My map.
  Pan to a fog boundary, enable layers, then toggle rapidly during tile loading.
  Keep zoom, center, imagery and selected layers. No stale full tiles or targets
  may remain in My map. Other players always require personal exploration.
- Remove admin while Full map is open. Verify immediate masking, including
  external markers. Reopening must not restore unauthorized access.
- With completeMap on, a regular player can select My map and reopen in that
  view. Travel to a new chunk in either mode and verify actual visits persist.
  Reconnect to restore the server default.
