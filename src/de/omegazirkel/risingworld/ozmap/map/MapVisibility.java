package de.omegazirkel.risingworld.ozmap.map;

/** Per connection. Only visits are persisted, never a full view or an admin grant. */
final class MapVisibility {
    final Exploration visited;
    private final boolean serverFull;
    private boolean full;

    MapVisibility(Exploration visited, boolean serverFull) {
        this.visited = java.util.Objects.requireNonNull(visited);
        this.serverFull = serverFull;
        full = serverFull;
    }

    boolean allowed(boolean admin) { return serverFull || admin; }
    boolean full() { return full; }
    Exploration mask() { return full ? null : visited; }

    void update(boolean admin, boolean toggle) {
        if (!allowed(admin)) full = false;
        else if (toggle) full = !full;
    }
}
