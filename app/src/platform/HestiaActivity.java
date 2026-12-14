package io.hestia.tv;

import io.hestia.tv.core.DirectionPress;
import io.hestia.tv.core.PlaybackPolicy;

import android.app.Activity;
import android.media.MediaMetadata;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.ViewConfiguration;
import android.view.WindowManager;

/** Shared window policy for Hestia screens, including translucent panels. */
abstract class HestiaActivity extends Activity {
    private final DirectionPress direction = new DirectionPress();
    private final Handler timer = new Handler(Looper.getMainLooper());
    private PlaybackMonitor monitor;
    private boolean localPlaying, resumed;
    private final Runnable checkPlayback = new Runnable() {
        @Override public void run() {
            updateScreen();
            timer.postDelayed(this, 5000); // audio without a MediaSession
        }
    };

    private void updateScreen() {
        AudioManager audio = getSystemService(AudioManager.class);
        boolean playing = PlaybackPolicy.keepAwake(resumed, localPlaying,
                resumed && !localPlaying && audio != null && audio.isMusicActive());
        int flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
        if (playing != ((getWindow().getAttributes().flags & flag) != 0)) {
            if (playing) getWindow().addFlags(flag);
            else getWindow().clearFlags(flag);
        }
    }

    void onPlayerChanged(MediaController selected, PlaybackState state, MediaMetadata metadata) {}

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (monitor == null) monitor = new PlaybackMonitor(this, (selected, state, metadata, playing) -> {
            if (localPlaying != playing) {
                localPlaying = playing;
                updateScreen();
            }
            onPlayerChanged(selected, state, metadata);
        });
        monitor.start();
        checkPlayback.run();
    }

    @Override protected void onPause() {
        resumed = false;
        timer.removeCallbacks(checkPlayback);
        monitor.stop();
        localPlaying = false;
        updateScreen();
        resetKeys();
        super.onPause();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) resetKeys();
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level == TRIM_MEMORY_RUNNING_LOW || level == TRIM_MEMORY_RUNNING_CRITICAL
                || level >= TRIM_MEMORY_BACKGROUND) HomeApps.trimCache();
    }

    void resetKeys() {
        direction.clear();
    }

    @Override public final boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (!direction.down(event.getDeviceId(), code, event.getDownTime(), event.getEventTime(),
                            event.getRepeatCount(), ViewConfiguration.getLongPressTimeout())) return true;
                } else {
                    direction.up(event.getDeviceId(), code);
                }
                break;
        }
        return handleKey(event) || super.dispatchKeyEvent(event);
    }

    abstract boolean handleKey(KeyEvent event);
}
