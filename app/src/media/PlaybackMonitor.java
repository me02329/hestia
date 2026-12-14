package io.hestia.tv;

import io.hestia.tv.core.PlaybackPolicy;

import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

/** Main-thread observer, attached only while the host screen is resumed. */
final class PlaybackMonitor {
    interface Listener {
        void changed(MediaController selected, PlaybackState state, MediaMetadata metadata, boolean localPlaying);
    }

    private final MediaSessionManager manager;
    private final ComponentName access;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Session> sessions = new ArrayList<>();
    private boolean watching;
    private final MediaSessionManager.OnActiveSessionsChangedListener changed = this::replace;

    PlaybackMonitor(Context context, Listener listener) {
        this.listener = listener;
        manager = context.getSystemService(MediaSessionManager.class);
        access = new ComponentName(context, MediaListener.class);
    }

    void start() {
        if (manager == null || watching) return;
        try {
            manager.addOnActiveSessionsChangedListener(changed, access, main);
            watching = true;
            replace(manager.getActiveSessions(access));
        } catch (SecurityException denied) {
            stop(); // AudioManager remains available without notification access.
        }
    }

    void stop() {
        if (watching) {
            watching = false;
            try {
                manager.removeOnActiveSessionsChangedListener(changed);
            } catch (SecurityException ignored) {
                // Access was revoked while this screen was open.
            }
        }
        clear();
    }

    private void clear() {
        for (Session session : sessions) session.controller.unregisterCallback(session);
        sessions.clear();
    }

    private void replace(List<MediaController> controllers) {
        if (!watching) return;
        clear();
        if (controllers != null) {
            for (MediaController controller : controllers) sessions.add(new Session(controller));
        }
        publish();
    }

    private void publish() {
        if (!watching) return;
        Session best = null;
        PlaybackPolicy policy = new PlaybackPolicy();
        for (Session s : sessions) {
            if (s.state == null) continue;
            int state = s.state.getState();
            if (policy.consider(state == PlaybackState.STATE_PLAYING, state == PlaybackState.STATE_PAUSED,
                    s.local, s.metadata != null)) best = s;
        }
        if (best == null) listener.changed(null, null, null, policy.localPlaying());
        else listener.changed(best.controller, best.state, best.metadata, policy.localPlaying());
    }

    private final class Session extends MediaController.Callback {
        final MediaController controller;
        PlaybackState state;
        MediaMetadata metadata;
        boolean local;

        Session(MediaController controller) {
            this.controller = controller;
            controller.registerCallback(this, main);
            state = controller.getPlaybackState();
            metadata = controller.getMetadata();
            local = isLocal(controller.getPlaybackInfo());
        }

        private boolean isLocal(MediaController.PlaybackInfo info) {
            return info != null && info.getPlaybackType() == MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL;
        }

        @Override public void onPlaybackStateChanged(PlaybackState value) {
            state = value;
            publish();
        }

        @Override public void onMetadataChanged(MediaMetadata value) {
            metadata = value;
            publish();
        }

        @Override public void onAudioInfoChanged(MediaController.PlaybackInfo info) {
            local = isLocal(info);
            publish();
        }

        @Override public void onSessionDestroyed() {
            if (sessions.remove(this)) {
                controller.unregisterCallback(this);
                publish();
            }
        }
    }
}
