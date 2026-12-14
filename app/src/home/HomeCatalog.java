package io.hestia.tv;

import android.content.Context;
import android.media.tv.TvInputManager;
import android.os.Handler;
import android.os.Looper;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Owns package and HDMI subscriptions. Only the latest active request may publish rows. */
final class HomeCatalog {
    interface Listener {
        void onRows(List<HomeApps.Item> favorites, List<HomeApps.Item> inputs, List<HomeApps.Item> others);
    }

    private static final ExecutorService LOADER = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Context context;
    private final TvInputManager tvInputs;
    private final Listener listener;
    private boolean active;
    private volatile long rowsVersion;

    HomeCatalog(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        tvInputs = context.getSystemService(TvInputManager.class);
    }

    private final TvInputManager.TvInputCallback inputCallback = new TvInputManager.TvInputCallback() {
        @Override public void onInputStateChanged(String inputId, int state) { reload(); }
        @Override public void onInputAdded(String inputId) { reload(); }
        @Override public void onInputUpdated(String inputId) { reload(); }
        @Override public void onInputRemoved(String inputId) { reload(); }
    };

    /** Apps installed, updated or removed while the home screen is up: fresh cards and rows right away. */
    private final android.content.BroadcastReceiver packages = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context c, android.content.Intent intent) {
            if (intent.getData() != null) HomeApps.forget(intent.getData().getSchemeSpecificPart());
            reload();
        }
    };

    void start() {
        if (active) return;
        active = true;
        if (tvInputs != null) tvInputs.registerCallback(inputCallback, handler);
        android.content.IntentFilter filter = new android.content.IntentFilter();
        filter.addAction(android.content.Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(android.content.Intent.ACTION_PACKAGE_REPLACED);
        filter.addAction(android.content.Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(android.content.Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        context.registerReceiver(packages, filter, Context.RECEIVER_NOT_EXPORTED);
        reload();
    }

    void stop() {
        if (!active) return;
        active = false;
        rowsVersion++;
        if (tvInputs != null) tvInputs.unregisterCallback(inputCallback);
        context.unregisterReceiver(packages);
    }

    private static List<HomeApps.Item> inputsRow(Context c) {
        List<HomeApps.Item> list = HomeApps.allInputs(c);
        HomeApps.Item search = HomeApps.search(c);
        if (search != null) list.add(search);
        HomeApps.Item store = HomeApps.playStore(c);
        if (store != null) list.add(store);
        list.addAll(HomeApps.settingsShortcuts());
        return list;
    }

    private void reload() {
        if (!active) return;
        final long version = ++rowsVersion;
        LOADER.execute(() -> {
            if (version != rowsVersion) return;
            final List<HomeApps.Item> apps = HomeApps.shelf(context);
            final List<HomeApps.Item> inputs = inputsRow(context);
            final List<HomeApps.Item> others = HomeApps.others(context);
            handler.post(() -> {
                if (version == rowsVersion) listener.onRows(apps, inputs, others);
            });
        });
    }
}
