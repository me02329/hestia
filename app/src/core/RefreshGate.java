package io.hestia.tv.core;

/** Single-flight refresh with bounded retry delays measured on a monotonic clock. */
public final class RefreshGate {
    private boolean running;
    private long retryAt;
    private long delay = 60_000L;

    public synchronized boolean begin(long now) {
        if (running || now < retryAt) return false;
        running = true;
        return true;
    }

    public synchronized void finish(long now, boolean success) {
        running = false;
        retryAt = success ? 0 : now + delay;
        delay = success ? 60_000L : Math.min(15 * 60_000L, delay * 2);
    }
}
