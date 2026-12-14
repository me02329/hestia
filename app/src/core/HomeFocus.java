package io.hestia.tv.core;

import java.util.ArrayList;
import java.util.List;

/** Selection and target offsets. Rendering may interpolate offsets but never decides focus. */
public final class HomeFocus {
    private final float stride, width, viewport;
    private final List<List<String>> keys = new ArrayList<>();
    private int[] columns = new int[0];
    private float[] offsets = new float[0];
    private int row;
    private boolean headline;

    public HomeFocus(float width, float gap, float viewport) {
        this.width = width;
        this.stride = width + gap;
        this.viewport = viewport;
    }

    public int row() { return row; }
    public int column(int index) { return columns[index]; }
    public float offset(int index) { return offsets[index]; }
    public boolean onHeadline() { return headline; }

    public String selectedKey() {
        return keys.isEmpty() ? null : keys.get(row).get(columns[row]);
    }

    /** Keep the selected item even if it moved between favorites and the app list. */
    public void replace(List<List<String>> rows) {
        String previous = selectedKey();
        keys.clear();
        for (List<String> items : rows) {
            if (items.isEmpty()) throw new IllegalArgumentException("Empty row");
            keys.add(new ArrayList<>(items));
        }
        columns = new int[keys.size()];
        offsets = new float[keys.size()];
        row = 0;
        if (previous == null) return;
        for (int i = 0; i < keys.size(); i++) {
            int index = keys.get(i).indexOf(previous);
            if (index >= 0) {
                select(i, index);
                return;
            }
        }
    }

    public void reset() {
        row = 0;
        headline = false;
        java.util.Arrays.fill(columns, 0);
        java.util.Arrays.fill(offsets, 0);
    }

    public boolean atStart() {
        return !headline && row == 0 && (keys.isEmpty() || columns[0] == 0);
    }

    public void hideHeadline() { headline = false; }

    public boolean move(int dx, int dy, boolean hasHeadline) {
        if (headline) {
            if (dy <= 0) return false;
            headline = false;
            return true;
        }
        if (row == 0 && dy < 0 && hasHeadline) {
            headline = true;
            return true;
        }
        int next = row + dy;
        if (next < 0 || next >= keys.size()) return false;
        int count = keys.get(next).size();
        int column = dy == 0 ? columns[row] + dx
                : Navigation.nearestColumn(columns[row], offsets[row], offsets[next], stride, count);
        if (column < 0 || column >= count || (next == row && column == columns[row])) return false;
        select(next, column);
        return true;
    }

    private void select(int next, int column) {
        row = next;
        columns[row] = column;
        float x = column * stride;
        float target = offsets[row];
        int last = keys.get(row).size() - 1;
        if (x < target) target = x - (column > 0 ? width * 0.35f : 0);
        if (x + width - target > viewport) {
            target = x + width - viewport + (column < last ? width * 0.35f : 0);
        }
        offsets[row] = Math.max(0, Math.min(last * stride + width - viewport, target));
    }
}
