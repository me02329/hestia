package io.hestia.tv.ui;

import android.view.KeyEvent;

/**
 * Follows one key from press to release. It only counts if the press happened on this screen: the release of an OK
 * pressed inside another app opens nothing. A release belongs to its press by key, remote and press time
 * (AUDIT-TELECOMMANDE.md): a release of another gesture is ignored.
 */
public final class Press {
    public static final int NONE = 0, CLICK = 1, LONG = 2;

    private boolean down, longFired;
    private int code, device;
    private long start;

    /** Feed it every event of the key; says what just completed. LONG comes while still held (Android's timeout). */
    public int track(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (e.getRepeatCount() == 0) {
                down = true;
                longFired = false;
                code = e.getKeyCode();
                device = e.getDeviceId();
                start = e.getDownTime();
            } else if (down && same(e) && !longFired && e.isLongPress()) {
                longFired = true;
                return LONG;
            }
            return NONE;
        }
        int done = down && same(e) && !longFired && !e.isCanceled() ? CLICK : NONE;
        if (same(e)) down = false;
        return done;
    }

    /** Forget a press in progress (the screen lost the focus). */
    public void clear() {
        down = false;
    }

    private boolean same(KeyEvent e) {
        return code == e.getKeyCode() && device == e.getDeviceId() && start == e.getDownTime();
    }
}
