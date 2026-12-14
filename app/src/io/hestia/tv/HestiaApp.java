package io.hestia.tv;

import android.app.Application;

import io.hestia.tv.apps.AppTiles;
import io.hestia.tv.core.Watchdog;
import io.hestia.tv.ui.Ui;

/** Process start: crashes are recorded from the very first line, and everything can draw. */
public class HestiaApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Watchdog.install(this);
        Ui.init(this);
    }

    /** Android is short of memory, or Hestia went to the background: the app cards are rebuilt when next needed. */
    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level == TRIM_MEMORY_RUNNING_LOW || level == TRIM_MEMORY_RUNNING_CRITICAL
                || level >= TRIM_MEMORY_BACKGROUND) AppTiles.trim();
    }
}
