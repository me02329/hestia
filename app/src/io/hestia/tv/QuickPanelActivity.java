package io.hestia.tv;

import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

import io.hestia.tv.apps.Card;
import io.hestia.tv.apps.Launcher;
import io.hestia.tv.apps.TvInputs;
import io.hestia.tv.core.I18n;
import io.hestia.tv.core.Screens;
import io.hestia.tv.core.TimeText;
import io.hestia.tv.data.Weather;
import io.hestia.tv.media.NowPlaying;
import io.hestia.tv.media.PlayerCard;
import io.hestia.tv.panel.PanelActivity;
import io.hestia.tv.panel.PanelEntry;
import io.hestia.tv.panel.PanelHeader;
import io.hestia.tv.power.SleepDelay;
import io.hestia.tv.power.SleepTimer;
import io.hestia.tv.remote.KeyBindings;
import io.hestia.tv.ui.Symbols;

import java.util.ArrayList;
import java.util.List;

/**
 * The quick panel, in place of Google TV's: what's playing, inputs and the usual settings, on the right of the screen.
 * Opens with the remote's Settings button, and anywhere with a long press on Home (System UI sends
 * TOGGLE_NOTIFICATION_HANDLER_PANEL to whoever handles it; Google TV's launcher did). Pressing either again closes it.
 */
public class QuickPanelActivity extends PanelActivity {
    private static final String TOGGLE = "android.app.action.TOGGLE_NOTIFICATION_HANDLER_PANEL";
    private static final long PROGRESS_EVERY = 500;

    /** Saved while a native settings page is open over the panel: the row to come back to. */
    private static final String RETURN_ENTRY = "return_entry";

    private final Handler handler = new Handler(Looper.getMainLooper());
    /**
     * Row of the native settings page opened from here (Picture, Sound…), or null. The panel then stays underneath,
     * hidden, and comes back on that row with Back (AUDIT-TELECOMMANDE.md).
     */
    private String returningTo;
    private NowPlaying playing;
    private PlayerCard player;

    private final Runnable progress = new Runnable() {
        @Override public void run() {
            if (!playing.active()) return;
            invalidatePanel();
            handler.postDelayed(this, PROGRESS_EVERY);
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        playing = new NowPlaying(this, new ComponentName(this, MediaListener.class), this::onPlayingChanged);
        super.onCreate(savedInstanceState);
        player = new PlayerCard(this, playing);
        if (savedInstanceState != null) returningTo = savedInstanceState.getString(RETURN_ENTRY);
        // Home held down: System UI starts this panel; another action may have been chosen for it.
        if (savedInstanceState == null && getIntent() != null && TOGGLE.equals(getIntent().getAction())) {
            String action = KeyBindings.get(this, KeyBindings.LONG_HOME);
            if (!KeyBindings.opensPanel(action) && KeyBindings.run(this, action)) finish();
        }
    }

    @Override protected void onResume() {
        playing.find();
        handler.removeCallbacks(progress);
        handler.post(progress);
        super.onResume();
        if (returningTo != null) {
            focusEntry(returningTo);
            returningTo = null;
        }
        getWindow().getDecorView().setAlpha(1f);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(RETURN_ENTRY, returningTo);
    }

    @Override protected void onPause() {
        // Under a native settings page: hidden, so there's no second veil over the TV's own panel.
        if (returningTo != null) getWindow().getDecorView().setAlpha(0f);
        handler.removeCallbacks(progress);
        playing.release();
        super.onPause();
    }

    /** What the player showed last: app, song, playing. */
    private String lastPlayer = "";

    /**
     * Another player, another song, or play/pause: an OK pressed on the old one must not command the new one
     * (audit B5). Then the list follows.
     */
    private void onPlayingChanged() {
        String now = playing.active() ? playing.packageName() + "|" + playing.song() + "|" + playing.isPlaying() : "";
        if (!now.equals(lastPlayer)) {
            lastPlayer = now;
            cancelPress();
        }
        refresh();
    }

    /** Long press on Home again: toggles the panel off, only when the panel itself was visible. */
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (returningTo == null) finish();
    }

    @Override protected boolean onRight() {
        return true;
    }

    @Override protected PanelHeader header() {
        return player;
    }

    @Override protected String title() {
        long now = System.currentTimeMillis();
        return TimeText.clock(now) + "  ·  " + TimeText.dateLine(now);
    }

    @Override protected String subtitle() {
        return Weather.get(this).summary();
    }

    @Override protected List<PanelEntry> entries() {
        List<PanelEntry> list = new ArrayList<>();
        if (playing.active()) {
            String pkg = playing.packageName();
            list.add(new PanelEntry("music", I18n.tr("Abrir ", "Open ") + PlayerCard.appLabel(this, pkg), () -> {
                Intent app = Launcher.appIntent(getPackageManager(), pkg);
                if (app != null) open(app);
            }));
        }
        Intent live = TvInputs.liveTv(this);
        if (live != null) list.add(new PanelEntry("tv", I18n.tr("TV ao Vivo", "Live TV"), () -> open(live)));
        for (Card input : TvInputs.hdmi(this)) {
            list.add(new PanelEntry("hdmi", input.label, input.connected ? I18n.tr("Ligado", "On") : "", !input.connected,
                    () -> open(Launcher.input(input.inputId))));
        }
        list.add(new PanelEntry("clear_night", I18n.tr("Desligar em", "Turn off in"), timerLabel(), false, this::changeTimer));
        list.add(new PanelEntry("clear_night", I18n.tr("Suspensão", "Sleep after"), SleepDelay.currentLabel(this), false,
                this::changeSleepDelay));
        list.add(new PanelEntry("clear_night", I18n.tr("Tela de descanso após", "Screensaver after"), SleepDelay.screensaverLabel(this), false,
                this::changeScreensaver));
        String forecast = Weather.get(this).forecastLine();
        if (!forecast.isEmpty()) {
            int code = Weather.get(this).now().forecast.get(0).code;
            list.add(new PanelEntry(Symbols.weather(code, true), forecast, () -> { }));
        }
        list.add(setting("tv_settings", I18n.tr("Imagem", "Picture"), Settings.ACTION_DISPLAY_SETTINGS));
        list.add(setting("speaker", I18n.tr("Som", "Sound"), Settings.ACTION_SOUND_SETTINGS));
        list.add(setting("sync", I18n.tr("Rede e Internet", "Network & Internet"), Settings.ACTION_WIFI_SETTINGS));
        list.add(setting("gamepad", I18n.tr("Controles e acessórios", "Remotes & accessories"), Settings.ACTION_BLUETOOTH_SETTINGS));
        list.add(setting("settings", I18n.tr("Ajustes da TV", "TV settings"), Settings.ACTION_SETTINGS));
        list.add(new PanelEntry("home", "Hestia", I18n.tr("Ajustes", "Settings"), false, () -> open(Screens.settings(this))));
        return list;
    }

    private PanelEntry setting(String symbol, String label, String action) {
        return new PanelEntry(symbol, label, () -> openSettings(symbol, action));
    }

    /**
     * A native settings page stacked over the panel: Back comes back to this row. A section the TV lacks falls back to
     * its general settings; if nothing opens, the panel stays as it was.
     */
    private void openSettings(String symbol, String action) {
        boolean opened = Launcher.startOver(this, new Intent(action))
                || (!Settings.ACTION_SETTINGS.equals(action) && Launcher.startOver(this, new Intent(Settings.ACTION_SETTINGS)));
        if (opened) returningTo = symbol;
        else unavailable();
    }

    /** OK goes to the next delay and shows it; without the permission, the TV's own energy page. */
    private void changeSleepDelay() {
        if (!SleepDelay.canChange(this)) {
            open(SleepDelay.systemPage());
        } else if (SleepDelay.next(this)) {
            refresh();
        } else {
            unavailable();
        }
    }

    private void changeScreensaver() {
        if (!SleepDelay.canChange(this)) open(SleepDelay.screensaverPage());
        else if (SleepDelay.nextScreensaver(this)) refresh();
        else unavailable();
    }

    private String timerLabel() {
        String left = SleepTimer.label();
        return !left.isEmpty() ? left : I18n.tr("Desligado", "Off");
    }

    /** The timer needs the remote keys service, which has what puts the TV to sleep. */
    private void changeTimer() {
        if (!SleepTimer.available()) {
            unavailable();
            return;
        }
        SleepTimer.next();
        refresh();
    }

    private void unavailable() {
        Toast.makeText(this, I18n.tr("Indisponível nesta TV.", "Not available on this TV."), Toast.LENGTH_SHORT).show();
    }

    private void open(Intent intent) {
        if (Launcher.startOrSay(this, intent)) finish();
    }
}
