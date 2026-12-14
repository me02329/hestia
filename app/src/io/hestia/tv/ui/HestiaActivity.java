package io.hestia.tv.ui;

import android.app.Activity;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.ViewConfiguration;
import android.view.WindowManager;

import io.hestia.tv.core.DirectionPress;
import io.hestia.tv.core.PlaybackMonitor;
import io.hestia.tv.core.PlaybackPolicy;

/**
 * Base of every Hestia screen. The arrows go through one filter before the screen sees them: one step per press, and
 * an auto-repeat only once the key is really held (AUDIT-TELECOMMANDE.md, P1). A screen handles its keys in
 * {@link #handleKey}; what it leaves goes on to the system.
 *
 * While a Hestia screen is in front and something plays (Spotify, a radio app…), the screen stays on: the TV must not
 * fall asleep in the middle of a song because nobody touched the remote. The media sessions are followed live; audio
 * without a session (or without notification access) is checked every 5 s through Android. Only while resumed.
 */
public abstract class HestiaActivity extends Activity {
    private static final long MUSIC_CHECK_MS = 5_000;

    private final DirectionPress direction = new DirectionPress();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private PlaybackMonitor monitor;
    private boolean resumed, localPlaying;
    private final Runnable checkMusic = new Runnable() {
        @Override public void run() {
            updateScreen();
            handler.postDelayed(this, MUSIC_CHECK_MS);
        }
    };

    private void updateScreen() {
        AudioManager audio = getSystemService(AudioManager.class);
        keepAwake(PlaybackPolicy.keepAwake(resumed, localPlaying,
                resumed && !localPlaying && audio != null && audio.isMusicActive()));
    }

    private void keepAwake(boolean on) {
        int flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
        if (on == ((getWindow().getAttributes().flags & flag) != 0)) return;
        if (on) getWindow().addFlags(flag);
        else getWindow().clearFlags(flag);
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
    }

    /** The screen's keys; true when consumed. By default the screen leaves them to the system. */
    protected boolean handleKey(KeyEvent event) {
        return false;
    }

    @Override public final boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT
                || code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (!direction.down(event.getDeviceId(), code, event.getDownTime(), event.getEventTime(),
                        event.getRepeatCount(), ViewConfiguration.getLongPressTimeout())) return true;
            } else {
                direction.up(event.getDeviceId(), code);
            }
        }
        return handleKey(event) || super.dispatchKeyEvent(event);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (monitor == null) monitor = new PlaybackMonitor(this, (selected, state, metadata, playing) -> {
            if (localPlaying != playing) {
                localPlaying = playing;
                updateScreen();
            }
        });
        monitor.start();
        checkMusic.run();
    }

    @Override protected void onPause() {
        resumed = false;
        handler.removeCallbacks(checkMusic);
        if (monitor != null) monitor.stop();
        localPlaying = false;
        updateScreen();
        direction.clear();
        super.onPause();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) direction.clear();
    }
}
