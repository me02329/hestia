package io.hestia.tv;

import io.hestia.tv.core.Navigation;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Choreographer;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * A translucent panel over whatever is on screen: a title and a list of actions (icon, label, optional detail).
 * D-pad up/down, OK runs the action, Back closes. Subclasses give the entries; the quick panel sits on the right,
 * the app menu in the middle.
 */
abstract class PanelActivity extends HestiaActivity {
    static final class Entry {
        final String id, symbol, label, detail;
        final Runnable action;
        final boolean dim;

        Entry(String symbol, String label, String detail, boolean dim, Runnable action) {
            this(symbol + "/" + label, symbol, label, detail, dim, action);
        }

        Entry(String id, String symbol, String label, String detail, boolean dim, Runnable action) {
            this.id = id;
            this.symbol = symbol;
            this.label = label;
            this.detail = detail == null ? "" : detail;
            this.dim = dim;
            this.action = action;
        }
    }

    private PanelView view;

    abstract String title();

    String subtitle() {
        return "";
    }

    abstract List<Entry> entries();

    /** Right-hand side panel (quick panel) or centered (menus). */
    boolean onRight() {
        return false;
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Watchdog.install(this);
        Ui.init(this);
        view = new PanelView(this);
        setContentView(view);
    }

    @Override protected void onResume() {
        super.onResume();
        view.setEntries(entries());   // the state may have changed (an input plugged in, a favorite added)
    }

    @Override void resetKeys() {
        super.resetKeys();
        if (view != null) {
            view.ok.clear();
            view.shortcut.clear();
        }
    }

    @Override boolean handleKey(KeyEvent event) {
        return view.onKey(event);
    }

    /** Optional card above the list (the quick panel's player): its height, 0 for none. */
    float headerHeight() {
        return 0;
    }

    /** Buttons in that card, moved through with left/right; up from the first entry reaches them. */
    int buttonMask() {
        return 0;
    }

    void drawHeader(Canvas c, RectF area, int focusedButton) {
    }

    String headerLabel(int index) {
        return "";
    }

    void onHeaderButton(int index) {
    }

    void restoreEntry(String symbol) {
        for (int i = 0; i < view.entries.size(); i++) {
            if (symbol.equals(view.entries.get(i).symbol)) {
                view.focus = i;
                view.retarget(true);
                return;
            }
        }
    }

    void cancelSelection() {
        view.ok.clear();
    }

    void describeSelection() {
        view.describeFocus();
    }

    void invalidatePanel() {
        view.invalidate();
    }

    /** Rebuilds the list (something it shows changed). */
    void refresh() {
        view.setEntries(entries());
    }

    /** Starts an activity from the panel; on failure says so instead of closing silently. */
    boolean launch(Intent intent) {
        return launch(intent, null, true);
    }

    boolean launch(Intent intent, Intent fallback, boolean newTask) {
        try {
            if (newTask) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            if (fallback != null) return launch(fallback, null, newTask);
            Toast.makeText(this, Ui.tr("Indisponível nesta TV.", "Not available on this TV."), Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    static final class PanelView extends View implements Choreographer.FrameCallback {
        private static final float W = 1920, H = 1080, PANEL_W = 660, ROW_H = 92, ROW_GAP = 8, PAD = 48;

        private final PanelActivity activity;
        private final RectF panel = new RectF(), rect = new RectF();
        private final Paint glass = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shade = new Paint(), subPaint;
        private final TextPaint label, detail, titlePaint;
        private final List<Spring> pop = new ArrayList<>();
        private final Spring scroll = new Spring(0.4f, 1f, 0), appear = new Spring(0.32f, 0.9f, 0);
        private List<Entry> entries = new ArrayList<>();
        private int focus, headerFocus = 1;   // focus -1: the header's buttons
        private boolean hadHeader;
        private final ShortcutPress shortcut = new ShortcutPress();
        private boolean framePending, detached;
        private final ShortcutPress ok = new ShortcutPress();
        private long lastNanos;
        private float k = 1;

        PanelView(PanelActivity a) {
            super(a);
            activity = a;
            setFocusable(true);
            glass.setColor(0xF0161820);
            glass.setShadowLayer(40, 0, 0, 0xCC000000);
            shade.setColor(0x80000000);
            titlePaint = new TextPaint(Ui.text(Ui.displaySemibold, 44, Color.WHITE));
            subPaint = Ui.text(Ui.regular, 26, 0xB3FFFFFF);
            label = new TextPaint(Ui.text(Ui.medium, 32, Color.WHITE));
            detail = new TextPaint(Ui.text(Ui.regular, 24, 0x99FFFFFF));
            detail.setTextAlign(Paint.Align.RIGHT);
            appear.target = 1;
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            detached = false;
            retarget(false);
        }

        @Override protected void onDetachedFromWindow() {
            detached = true;
            super.onDetachedFromWindow();
        }

        void setEntries(List<Entry> list) {
            int match = -1;
            if (focus >= 0 && focus < entries.size()) {
                Entry old = entries.get(focus);
                for (int i = 0; i < list.size(); i++) {
                    Entry next = list.get(i);
                    if (next.id.equals(old.id)) {
                        match = i;
                        break;
                    }
                }
            }
            int buttons = activity.buttonMask();
            ok.clear();
            focus = Navigation.restore(focus, entries.size(), match, list.size(), buttons != 0);
            headerFocus = Navigation.playerButton(buttons, hadHeader ? headerFocus : 1, 0);
            hadHeader = buttons != 0;
            entries = list;
            while (pop.size() < list.size()) pop.add(new Spring(0.26f, 0.85f, 0));
            retarget(true);
        }

        @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            k = width / W;
        }

        private float headerTop() {
            return activity.subtitle().isEmpty() ? 150 : 190;
        }

        private float listTop() {
            return headerTop() + activity.headerHeight();
        }

        @Override protected void onDraw(Canvas c) {
            c.save();
            c.scale(k, k);
            float a = Ui.clamp(appear.value);
            shade.setAlpha(Math.round(128 * a));
            c.drawRect(0, 0, W, H, shade);
            float h = Math.min(H - 80, listTop() + entries.size() * (ROW_H + ROW_GAP) + PAD);
            if (activity.onRight()) {
                float x = W - PANEL_W - 40 + (1 - a) * 120;
                panel.set(x, 40, x + PANEL_W, H - 40);
            } else {
                panel.set((W - PANEL_W) / 2, (H - h) / 2 + (1 - a) * 60, (W + PANEL_W) / 2, (H + h) / 2 + (1 - a) * 60);
            }
            glass.setAlpha(Math.round(240 * a));
            c.drawRoundRect(panel, 36, 36, glass);
            c.drawText(TextUtils.ellipsize(activity.title(), titlePaint, PANEL_W - 2 * PAD,
                    TextUtils.TruncateAt.END).toString(), panel.left + PAD, panel.top + 92, titlePaint);
            if (!activity.subtitle().isEmpty()) {
                c.drawText(activity.subtitle(), panel.left + PAD, panel.top + 140, subPaint);
            }
            if (activity.headerHeight() > 0) {
                rect.set(panel.left + 24, panel.top + headerTop(), panel.right - 24,
                        panel.top + headerTop() + activity.headerHeight() - 24);
                activity.drawHeader(c, rect, focus == -1 ? headerFocus : -1);
            }
            c.save();
            c.clipRect(panel.left, panel.top + listTop() - 20, panel.right, panel.bottom - 20);
            for (int i = 0; i < entries.size(); i++) drawEntry(c, i);
            c.restore();
            c.restore();
        }

        private void drawEntry(Canvas c, int i) {
            Entry e = entries.get(i);
            float y = panel.top + listTop() + i * (ROW_H + ROW_GAP) - scroll.value;
            if (y > panel.bottom || y + ROW_H < panel.top) return;
            float f = Ui.clamp(pop.get(i).value);
            rect.set(panel.left + 24, y, panel.right - 24, y + ROW_H);
            if (f > 0.01f) {
                fill.setColor(Ui.alpha(Color.WHITE, f));
                c.drawRoundRect(rect, 20, 20, fill);
            }
            int ink = f > 0.5f ? 0xFF15161A : Color.WHITE;
            float alpha = e.dim && f < 0.5f ? 0.5f : 1f;
            Symbols.draw(getContext(), c, e.symbol, rect.left + 52, rect.centerY(), 30, Ui.alpha(ink, alpha));
            label.setColor(Ui.alpha(ink, alpha));
            float right = rect.right - 28;
            if (!e.detail.isEmpty()) {
                detail.setColor(f > 0.5f ? 0x991C1C1E : 0x99FFFFFF);
                String value = TextUtils.ellipsize(e.detail, detail, PANEL_W * 0.36f, TextUtils.TruncateAt.END).toString();
                c.drawText(value, right, rect.centerY() + Ui.halfCap(detail), detail);
                right -= detail.measureText(value) + 24;
            }
            c.drawText(TextUtils.ellipsize(e.label, label, right - rect.left - 96, TextUtils.TruncateAt.END).toString(),
                    rect.left + 96, rect.centerY() + Ui.halfCap(label), label);
        }

        private void describeFocus() {
            if (focus == -1) setContentDescription(activity.headerLabel(headerFocus));
            else if (focus < entries.size()) {
                Entry entry = entries.get(focus);
                setContentDescription(entry.label + " " + entry.detail);
            } else setContentDescription(null);
        }

        private void retarget(boolean snap) {
            describeFocus();
            for (int i = 0; i < pop.size(); i++) {
                Spring s = pop.get(i);
                s.target = i == focus ? 1 : 0;
                if (snap) s.snap(s.target);
            }
            float visible = (panel.height() > 0 ? panel.height() : H - 80) - listTop() - PAD;
            float y = Math.max(0, focus) * (ROW_H + ROW_GAP);
            scroll.target = Math.max(0, y + ROW_H - visible + ROW_H / 2);
            if (snap) scroll.snap(scroll.target);
            invalidate();
            if (!framePending) {
                framePending = true;
                lastNanos = 0;
                Choreographer.getInstance().postFrameCallback(this);
            }
        }

        @Override public void doFrame(long nanos) {
            framePending = false;
            float dt = lastNanos == 0 ? 1 / 60f : Math.min(0.05f, (nanos - lastNanos) / 1e9f);
            lastNanos = nanos;
            boolean moving = scroll.step(dt) | appear.step(dt);
            for (Spring s : pop) moving |= s.step(dt);
            invalidate();
            if (moving && !detached) {
                framePending = true;
                Choreographer.getInstance().postFrameCallback(this);
            }
        }

        boolean onKey(KeyEvent e) {
            boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
            if (down && e.getKeyCode() >= KeyEvent.KEYCODE_DPAD_UP
                    && e.getKeyCode() <= KeyEvent.KEYCODE_DPAD_RIGHT) ok.clear();
            switch (e.getKeyCode()) {
                case KeyEvent.KEYCODE_DPAD_UP:
                    if (down && focus > (activity.buttonMask() > 0 ? -1 : 0)) { focus--; retarget(false); }
                    return true;
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    if (down && focus < entries.size() - 1) { focus++; retarget(false); }
                    return true;
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if (down && focus == -1) {
                        int dx = e.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1;
                        headerFocus = Navigation.playerButton(activity.buttonMask(), headerFocus, dx);
                        describeFocus();
                        invalidate();
                    }
                    return true;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER:
                    if (ok.released(e)) {
                        if (focus == -1) activity.onHeaderButton(headerFocus);
                        else if (focus < entries.size()) entries.get(focus).action.run();
                    }
                    return true;
                case KeyEvent.KEYCODE_NOTIFICATION:
                case KeyEvent.KEYCODE_SETTINGS:
                    if (shortcut.released(e)) activity.finish();   // the same button closes the panel
                    return true;
                default:
                    return false;   // Back closes (the system finishes the activity)
            }
        }
    }
}
