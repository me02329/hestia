package io.hestia.tv;

import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;

/** Hestia's settings: favorites, headlines, screensaver preview and home choice (through Android, never forced). */
public class SettingsActivity extends HestiaActivity {
    private SettingsView view;
    private final ShortcutPress dismiss = new ShortcutPress();
    private DreamView preview;   // "Screensaver": the screensaver right here, without changing the system setting

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Watchdog.install(this);
        Ui.init(this);
        view = new SettingsView(this);
        setContentView(view);
    }

    @Override protected void onResume() {
        super.onResume();
        view.resume();
        // From ADB: am start -n io.hestia.tv/.SettingsActivity --ez screensaver true (straight to the preview).
        if (preview == null && getIntent().getBooleanExtra("screensaver", false)) {
            getIntent().removeExtra("screensaver");
            view.pause();
            showPreview();
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    @Override protected void onPause() {
        closePreview(false);
        view.pause();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (preview != null) { preview.stop(); preview = null; }
        if (view != null) view.pause();
        super.onDestroy();
    }

    @Override void resetKeys() {
        super.resetKeys();
        dismiss.clear();
        if (view != null) view.resetKeys();
    }

    @Override boolean handleKey(KeyEvent event) {
        if (preview != null) {
            // Like the real screensaver: arrows, OK or Back close it (other keys go on to the system).
            switch (event.getKeyCode()) {
                case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_DPAD_DOWN:
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER:
                case KeyEvent.KEYCODE_BACK:
                    if (dismiss.released(event)) closePreview(true);
                    return true;
                default:
                    return false;
            }
        }
        return view.onKey(event);
    }

    void showPreview() {
        resetKeys();
        preview = new DreamView(this);
        setContentView(preview);
        preview.start();
    }

    private void closePreview(boolean resumeSettings) {
        if (preview == null) return;
        preview.stop();
        preview = null;
        setContentView(view);
        if (resumeSettings) view.resume();
    }
}
