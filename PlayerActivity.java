package app.litetunes;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/** Full-screen now playing view. */
public class PlayerActivity extends BaseActivity {
    private static final String[] SLEEP_LABELS = {"Off", "5 minutes", "10 minutes", "15 minutes", "30 minutes", "45 minutes", "60 minutes"};
    private static final int[] SLEEP_MINUTES = {0, 5, 10, 15, 30, 45, 60};

    private TextView title, artist, elapsed, total, sleepLabel;
    private SeekBar seek;
    private IconView play, heart, shuffle, repeat;
    private boolean dragging;
    private String shownUrl = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
    }

    private void buildUi() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int artSize = Math.min(dm.widthPixels - dp(64), Math.min(dp(340), (int) (dm.heightPixels * 0.36f)));
        artSize = Math.max(artSize, dp(140));

        LinearLayout col = Ui.column(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(24), dp(8), dp(24), dp(24));

        // top bar
        LinearLayout top = Ui.row(this);
        IconView close = Ui.icon(this, pal, IconView.DOWN, pal.text, 48, 11);
        close.setOnClickListener(v -> finish());
        top.addView(close);
        TextView head = Ui.tv(this, "Now playing", 15, pal.sub, true);
        head.setGravity(Gravity.CENTER);
        top.addView(head, Ui.weight(0, Ui.WRAP, 1f));
        heart = Ui.icon(this, pal, IconView.HEART, pal.sub, 48, 12);
        heart.setOnClickListener(v -> toggleSaved());
        top.addView(heart);
        col.addView(top, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), -dp(12), 0, -dp(12), dp(12)));

        // artwork placeholder
        FrameLayout art = new FrameLayout(this);
        art.setBackground(Ui.shape(this, pal.accentSoft(), 28));
        IconView note = new IconView(this, IconView.NOTE);
        note.setColor(pal.accent);
        art.addView(note, new FrameLayout.LayoutParams(artSize / 2, artSize / 2, Gravity.CENTER));
        col.addView(art, Ui.lp(artSize, artSize));

        // titles
        title = Ui.tv(this, "", 22, pal.text, true);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(2);
        col.addView(title, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(24), 0, dp(4)));
        artist = Ui.oneLine(Ui.tv(this, "", 15, pal.sub, false));
        artist.setGravity(Gravity.CENTER);
        col.addView(artist, Ui.lp(Ui.MATCH, Ui.WRAP));

        // seek bar
        seek = new SeekBar(this);
        seek.setProgressTintList(ColorStateList.valueOf(pal.accent));
        seek.setThumbTintList(ColorStateList.valueOf(pal.accent));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(pal.surface2));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (fromUser) elapsed.setText(Ui.time(p));
            }
            @Override public void onStartTrackingTouch(SeekBar s) { dragging = true; }
            @Override public void onStopTrackingTouch(SeekBar s) {
                dragging = false;
                if (service != null) service.seekTo(s.getProgress());
            }
        });
        col.addView(seek, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), -dp(8), dp(20), -dp(8), 0));

        LinearLayout times = Ui.row(this);
        elapsed = Ui.tv(this, "0:00", 12, pal.sub, false);
        total = Ui.tv(this, "0:00", 12, pal.sub, false);
        times.addView(elapsed, Ui.weight(0, Ui.WRAP, 1f));
        times.addView(total);
        col.addView(times, Ui.lp(Ui.MATCH, Ui.WRAP));

        // transport controls
        LinearLayout controls = Ui.row(this);
        controls.setGravity(Gravity.CENTER);
        shuffle = Ui.icon(this, pal, IconView.SHUFFLE, pal.sub, 52, 14);
        shuffle.setOnClickListener(v -> {
            Prefs.setShuffle(this, !Prefs.shuffle(this));
            styleModes();
        });
        IconView prev = Ui.icon(this, pal, IconView.PREV, pal.text, 56, 13);
        prev.setOnClickListener(v -> { if (service != null) service.previous(); });

        play = new IconView(this, IconView.PLAY);
        play.setColor(pal.onAccent);
        play.setPadding(dp(18), dp(18), dp(18), dp(18));
        play.setBackground(Ui.ripple(this, pal.accent, 36, 0x33FFFFFF));
        play.setClickable(true);
        play.setOnClickListener(v -> { if (service != null) service.toggle(); });

        IconView next = Ui.icon(this, pal, IconView.NEXT, pal.text, 56, 13);
        next.setOnClickListener(v -> { if (service != null) service.next(); });
        repeat = Ui.icon(this, pal, IconView.REPEAT, pal.sub, 52, 14);
        repeat.setOnClickListener(v -> {
            Prefs.setRepeat(this, (Prefs.repeat(this) + 1) % 3);
            styleModes();
        });

        controls.addView(shuffle);
        controls.addView(prev);
        controls.addView(play, Ui.margins(Ui.lp(dp(72), dp(72)), dp(6), 0, dp(6), 0));
        controls.addView(next);
        controls.addView(repeat);
        col.addView(controls, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(16), 0, 0));

        // sleep timer
        LinearLayout sleep = Ui.row(this);
        sleep.setPadding(dp(16), dp(10), dp(18), dp(10));
        sleep.setBackground(Ui.ripple(this, pal.surface2, 22, pal.ripple()));
        sleep.setClickable(true);
        sleep.setOnClickListener(v -> chooseSleepTimer());
        IconView timerIcon = new IconView(this, IconView.TIMER);
        timerIcon.setColor(pal.text);
        sleep.addView(timerIcon, Ui.lp(dp(20), dp(20)));
        sleepLabel = Ui.tv(this, "Sleep timer", 14, pal.text, true);
        sleep.addView(sleepLabel, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), dp(8), 0, 0, 0));
        col.addView(sleep, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(20), 0, 0));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(col, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        setContentView(scroll);
        styleModes();
    }

    private void styleModes() {
        boolean sh = Prefs.shuffle(this);
        shuffle.setColor(sh ? pal.accent : pal.sub);
        int rep = Prefs.repeat(this);
        repeat.setColor(rep == Prefs.REPEAT_OFF ? pal.sub : pal.accent);
        repeat.setBadge(rep == Prefs.REPEAT_ONE ? "1" : null);
    }

    private void toggleSaved() {
        if (service == null || service.current() == null) return;
        Library.toggle(this, service.current());
        syncHeart();
    }

    private void syncHeart() {
        Track t = service != null ? service.current() : null;
        boolean saved = t != null && Library.contains(this, t.url);
        heart.setFilled(saved);
        heart.setColor(saved ? pal.accent : pal.sub);
    }

    private void chooseSleepTimer() {
        if (service == null) return;
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle("Sleep timer")
                .setItems(SLEEP_LABELS, (d, i) -> service.setSleepTimer(SLEEP_MINUTES[i]))
                .show();
    }

    @Override
    void onPlayerChanged() {
        if (service == null) return;
        Track t = service.current();
        if (t == null) {
            finish();
            return;
        }
        title.setText(t.title);
        artist.setText(t.artist);
        play.setType(service.isPlaying() ? IconView.PAUSE : IconView.PLAY);
        if (!shownUrl.equals(t.url)) {
            shownUrl = t.url;
            syncHeart();
        }
        onTick();
    }

    @Override
    void onTick() {
        if (service == null) return;
        if (!dragging) {
            int dur = service.getDuration();
            seek.setMax(Math.max(dur, 1));
            seek.setProgress(service.getPosition());
            elapsed.setText(Ui.time(service.getPosition()));
            total.setText(dur > 0 ? Ui.time(dur) : "--:--");
        }
        long left = service.sleepRemaining();
        sleepLabel.setText(left > 0 ? "Sleep in " + ((left + 59_999) / 60_000) + " min" : "Sleep timer");
    }
}
