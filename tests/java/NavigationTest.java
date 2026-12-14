package io.hestia.tv.core;

public class NavigationTest {
    private static void equal(int expected, int actual) {
        if (expected != actual) throw new AssertionError(expected + " != " + actual);
    }

    public static void main(String[] args) {
        equal(0, Navigation.gridDown(0, 5, 0));
        equal(1, Navigation.gridDown(1, 5, 4));
        equal(5, Navigation.gridDown(0, 5, 7));
        equal(6, Navigation.gridDown(4, 5, 7));
        equal(5, Navigation.gridDown(5, 5, 7));
        equal(6, Navigation.gridDown(6, 5, 10));
        equal(3, Navigation.gridDown(2, 1, 4));
        equal(0, Navigation.nearestColumn(0, 0, 0, 356, 4));
        equal(2, Navigation.nearestColumn(8, 356 * 6, 0, 356, 4));
        equal(8, Navigation.nearestColumn(2, 0, 356 * 6, 356, 10));
        equal(0, Navigation.nearestColumn(0, 0, 178, 356, 5));
        equal(2, Navigation.nearestColumn(7, 0, 0, 356, 3));
        equal(-1, Navigation.nearestColumn(0, 0, 0, 356, 0));

        // Initial player, arrival while browsing, removal while focused, shortened list.
        equal(-1, Navigation.restore(0, 0, -1, 8, true));
        equal(5, Navigation.restore(4, 7, 5, 8, true));
        equal(0, Navigation.restore(-1, 8, -1, 7, false));
        equal(4, Navigation.restore(6, 7, -1, 5, false));
        equal(-1, Navigation.playerButton(0, 1, 0));
        equal(1, Navigation.playerButton(7, -1, 0));
        equal(2, Navigation.playerButton(5, 0, 1));
        equal(0, Navigation.playerButton(5, 2, -1));
        for (int mask = 1; mask <= 7; mask++) {
            int button = Navigation.playerButton(mask, 1, 0);
            for (int step = 0; step < 1000; step++) {
                button = Navigation.playerButton(mask, button, step % 8 < 4 ? 1 : -1);
                if (button < 0 || button > 2 || (mask & (1 << button)) == 0) throw new AssertionError();
            }
        }
        System.out.println("Navigation checks passed.");
    }
}
