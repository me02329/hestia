package io.hestia.tv;

import android.app.Activity;
import android.view.KeyEvent;

/** Translates remote gestures into home actions. OK is bound to the identity selected on press. */
final class HomeController {
    /** The TV button of TCL remotes (scan 0x0c005b mapped by TCL's key layout; not an Android KEYCODE_ constant). */
    private static final int KEYCODE_TCL_TV = 4001;
    private final Activity activity;
    private final HomeView view;
    private final Click click;
    private final ShortcutPress shortcut = new ShortcutPress();
    private final ShortcutPress ok = new ShortcutPress();
    private final ShortcutPress back = new ShortcutPress();
    private String selection;

    HomeController(Activity activity, HomeView view) {
        this.activity = activity;
        this.view = view;
        click = new Click(activity);
    }

    void reset() {
        resetKeys();
        view.reset(true);
    }

    void destroy() {
        click.release();
    }

    void resetKeys() {
        shortcut.clear();
        selection = null;
        back.clear();
        ok.clear();
    }

    boolean onKey(KeyEvent e) {
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (down) move(-1, 0);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (down) move(1, 0);
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (down) move(0, -1);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (down) move(0, 1);
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                // Opens on release, and only if the press happened here: the release of an OK pressed inside another
                // app opens nothing. Held down (Android's long-press timeout): the app's menu instead.
                if (down) {
                    if (e.getRepeatCount() == 0) {
                        selection = view.selectionId();
                        ok.released(e);
                    } else if (ok.matches(e) && sameSelection() && e.isLongPress() && menu()) {
                        selection = null;
                    }
                } else {
                    if (ok.released(e) && sameSelection()) open();
                    selection = null;
                }
                return true;
            // The remote's Settings button (sent as NOTIFICATION on this TCL): the quick panel, as Google TV did.
            case KeyEvent.KEYCODE_NOTIFICATION:
            case KeyEvent.KEYCODE_SETTINGS:
                if (shortcut.released(e) && !RemoteKeys.run(activity, RemoteKeys.get(activity, RemoteKeys.SETTINGS))) {
                    RemoteKeys.run(activity, RemoteKeys.PANEL);
                }
                return true;
            // The TV button: this TCL remote sends its own key code (4001); GUIDE/TV on other remotes.
            case KEYCODE_TCL_TV:
            case KeyEvent.KEYCODE_GUIDE:
            case KeyEvent.KEYCODE_TV:
                if (shortcut.released(e) && !RemoteKeys.run(activity, RemoteKeys.get(activity, RemoteKeys.TV))) openLiveTv();
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (back.released(e) && !view.atStart()) {
                    reset();
                    click.move();
                }
                return true;
            default:
                return false;
        }
    }

    private boolean sameSelection() {
        return selection != null && selection.equals(view.selectionId());
    }

    private void move(int dx, int dy) {
        selection = null;
        if (view.move(dx, dy)) click.move();
    }

    /** Long press OK on an app card: its menu (favorites, hide, info, Play Store, uninstall). */
    private boolean menu() {
        HomeApps.Item it = view.selectedCard();
        if (it == null || it.kind != HomeApps.APP) return false;
        click.open();
        activity.startActivity(new android.content.Intent(activity, AppMenuActivity.class)
                .putExtra(AppMenuActivity.EXTRA_PACKAGE, it.pkg));
        return true;
    }

    private void openLiveTv() {
        android.content.Intent live = HomeApps.liveTv(activity);
        if (live == null) return;
        try {
            activity.startActivity(live.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (android.content.ActivityNotFoundException | SecurityException e) {
            AppLog.w("live TV: " + e.getMessage());
        }
    }

    private void open() {
        String title = view.selectedHeadline();
        if (title != null) {
            click.open();
            activity.startActivity(new android.content.Intent(activity, NewsActivity.class)
                    .putExtra(NewsActivity.EXTRA_TITLE, title));
            return;
        }
        HomeApps.Item it = view.selectedCard();
        if (it == null) return;
        android.graphics.Rect bounds = view.selectedBounds();
        click.open();
        if (!HomeApps.open(activity, it, view, bounds.left, bounds.top, bounds.width(), bounds.height())) {
            android.widget.Toast.makeText(activity, Ui.tr("Indisponível nesta TV.", "Not available on this TV."),
                    android.widget.Toast.LENGTH_SHORT).show();
            AppLog.w("couldn't open " + it.label);
        }
    }
}
