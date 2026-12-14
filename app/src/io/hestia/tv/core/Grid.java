package io.hestia.tv.core;

/** Moves in a grid of apps. Plain Java: tested on a JVM (tests/java). */
public final class Grid {
    private Grid() {}

    /**
     * Down from {@code index}: the same column one row lower, or the last item when that row is short. On the last row
     * the focus stays put: it never jumps sideways to the end (AUDIT-TELECOMMANDE.md).
     */
    public static int down(int index, int columns, int size) {
        int nextRow = (index / columns + 1) * columns;
        if (nextRow >= size) return index;
        return Math.min(index + columns, size - 1);
    }
}
