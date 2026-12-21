package net.jiw.unity.runtime;

import net.risingworld.api.Timer;

public final class PluginTimerManager {
    public static Timer active;

    public static void addTimer(Timer timer) {
        if (active != null) throw new AssertionError("duplicate timer");
        active = timer;
    }

    public static void removeTimer(Timer timer) {
        if (active != timer) throw new AssertionError("wrong timer");
        active = null;
    }
}
