package io.hestia.tv.core;

public class DirectionPressTest {
    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    public static void main(String[] args) {
        DirectionPress keys = new DirectionPress();
        check(keys.down(1, 20, 100, 100, 0, 400));
        check(!keys.down(1, 20, 100, 120, 1, 400));
        check(!keys.down(1, 20, 130, 130, 0, 400));
        keys.up(1, 20);
        check(keys.down(1, 20, 150, 150, 0, 400));
        check(keys.down(1, 20, 150, 550, 1, 400));
        check(!keys.down(1, 20, 150, 590, 2, 400));
        check(keys.down(1, 20, 150, 650, 3, 400));
        check(keys.down(1, 19, 660, 660, 0, 400));
        check(!keys.down(1, 20, 150, 670, 4, 400));
        check(keys.down(2, 19, 680, 680, 0, 400));
        keys.clear();
        check(!keys.down(2, 19, 680, 1100, 1, 400));
        System.out.println("Direction checks passed.");
    }
}
