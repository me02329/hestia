package io.hestia.tv.core;

public class GridTest {
    private static void equal(int expected, int actual) {
        if (expected != actual) throw new AssertionError(expected + " != " + actual);
    }

    public static void main(String[] args) {
        equal(0, Grid.down(0, 5, 0));
        equal(1, Grid.down(1, 5, 4));   // single row: stays
        equal(5, Grid.down(0, 5, 7));
        equal(6, Grid.down(4, 5, 7));   // short last row: its last item
        equal(5, Grid.down(5, 5, 7));   // already on the last row: stays, no sideways jump
        equal(6, Grid.down(6, 5, 10));
        equal(3, Grid.down(2, 1, 4));   // a list
        System.out.println("Grid checks passed.");
    }
}
