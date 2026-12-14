package io.hestia.tv.core;

/** Preserve Android's priority for ties. A session can keep the TV awake without a player card. */
public final class PlaybackPolicy {
    private int priority;
    private boolean localPlaying;

    public boolean consider(boolean playing, boolean paused, boolean local, boolean hasMetadata) {
        localPlaying |= playing && local;
        if (!hasMetadata || (!playing && !paused)) return false;
        int candidate = (playing ? 3 : 1) + (local ? 1 : 0);
        if (candidate <= priority) return false;
        priority = candidate;
        return true;
    }

    public boolean localPlaying() {
        return localPlaying;
    }

    public static boolean keepAwake(boolean resumed, boolean localPlaying, boolean musicActive) {
        return resumed && (localPlaying || musicActive);
    }
}
