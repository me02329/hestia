package io.hestia.tv.core;

/** Geometry and focus rules independent of frame rate and Android views. */
public final class Navigation {
    private Navigation() {}

    /** A short final row may clamp a move into it, never a move beyond it. */
    public static int gridDown(int index, int columns, int size) {
        int nextRow = (index / columns + 1) * columns;
        if (nextRow >= size) return index;
        return Math.min(index + columns, size - 1);
    }

    static int nearestColumn(int index, float fromScroll, float toScroll, float stride, int count) {
        if (count == 0) return -1;
        float column = index + (toScroll - fromScroll) / stride;
        return Math.max(0, Math.min(count - 1, (int) Math.ceil(column - 0.5f)));
    }

    public static int playerButton(int mask, int current, int direction) {
        if (direction == 0) {
            if (current >= 0 && (mask & (1 << current)) != 0) return current;
            if ((mask & 2) != 0) return 1;
            return mask == 0 ? -1 : (mask & 1) != 0 ? 0 : 2;
        }
        for (int i = current + direction; i >= 0 && i < 3; i += direction) {
            if ((mask & (1 << i)) != 0) return i;
        }
        return current;
    }

    public static int restore(int oldIndex, int previousSize, int matchingIndex, int size, boolean player) {
        if (player && (oldIndex == -1 || previousSize == 0)) return -1;
        if (matchingIndex >= 0) return matchingIndex;
        return Math.max(0, Math.min(oldIndex, size - 1));
    }
}
