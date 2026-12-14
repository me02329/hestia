package io.hestia.tv;

import android.view.KeyEvent;

/** A release belongs to the window that received the initial press. */
final class ShortcutPress {
    private int code = -1, device;
    private long start;

    void clear() {
        code = -1;
    }

    boolean matches(KeyEvent e) {
        return code == e.getKeyCode() && device == e.getDeviceId() && start == e.getDownTime();
    }

    boolean released(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
            code = e.getKeyCode();
            device = e.getDeviceId();
            start = e.getDownTime();
        }
        if (e.getAction() != KeyEvent.ACTION_UP || !matches(e)) return false;
        clear();
        return !e.isCanceled();
    }
}
