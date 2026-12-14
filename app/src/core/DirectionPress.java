package io.hestia.tv.core;

/** One step per tap. Only an established hold may auto-repeat. Times are uptime milliseconds. */
public final class DirectionPress {
    private static final long STEP_MS = 90;
    private int device, code;
    private long start, last;
    private boolean active;

    public boolean down(int source, int key, long downTime, long time, int repeat, int holdMs) {
        boolean same = active && device == source && code == key;
        if (repeat == 0) {
            if (same && (start == downTime || time - last < holdMs)) return false;
            active = true;
            device = source;
            code = key;
            start = downTime;
        } else if (!same || start != downTime || time - start < holdMs || time - last < STEP_MS) {
            return false;
        }
        last = time;
        return true;
    }

    public void up(int source, int key) {
        if (device == source && code == key) clear();
    }

    public void clear() {
        active = false;
    }
}
