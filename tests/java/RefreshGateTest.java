package io.hestia.tv.core;

public class RefreshGateTest {
    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    public static void main(String[] args) {
        RefreshGate gate = new RefreshGate();
        long now = 0;
        for (int minutes : new int[]{1, 2, 4, 8, 15, 15}) {
            check(gate.begin(now));
            check(!gate.begin(now + 100));
            now += 5000;
            gate.finish(now, false);
            now += minutes * 60_000L;
            check(!gate.begin(now - 1));
        }
        check(gate.begin(now));
        gate.finish(now, true);
        check(gate.begin(now));
        gate.finish(now, false);
        check(gate.begin(now + 60_000L));
        System.out.println("Refresh checks passed.");
    }
}
