package io.hestia.tv.core;

public class PlaybackPolicyTest {
    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    public static void main(String[] args) {
        PlaybackPolicy list = new PlaybackPolicy();
        check(!list.consider(false, false, true, true)); // stopped
        check(list.consider(false, true, true, true)); // paused, still usable
        check(!list.localPlaying());
        check(list.consider(true, false, false, true)); // remote replaces paused
        check(!list.localPlaying());
        check(list.consider(true, false, true, true)); // local replaces remote
        check(!list.consider(true, false, true, true)); // preserve order
        check(list.localPlaying());

        PlaybackPolicy silent = new PlaybackPolicy();
        check(!silent.consider(true, false, true, false)); // no metadata
        check(silent.localPlaying());
        check(PlaybackPolicy.keepAwake(true, silent.localPlaying(), false));
        check(PlaybackPolicy.keepAwake(true, false, true)); // audio without notification access
        check(!PlaybackPolicy.keepAwake(false, true, true));
        check(!PlaybackPolicy.keepAwake(true, false, false));
        System.out.println("Playback checks passed.");
    }
}
