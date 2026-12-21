package app.litetunes;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends BaseActivity {
    private interface IntCallback {
        void accept(int value);
    }

    private static final String[] THEMES = {"Follow system", "Light", "Dark"};
    private static final String[] QUALITY = {"Best", "Balanced", "Data saver"};
    private static final String[] SOURCES = {"YouTube Music songs", "YouTube Music videos", "All of YouTube"};

    private LinearLayout content;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = Ui.column(this);

        LinearLayout top = Ui.row(this);
        top.setPadding(dp(8), dp(10), dp(8), dp(4));
        IconView back = Ui.icon(this, pal, IconView.BACK, pal.text, 48, 12);
        back.setOnClickListener(v -> finish());
        top.addView(back);
        top.addView(Ui.tv(this, "Settings", 22, pal.text, true), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), dp(4), 0, 0, 0));
        root.addView(top);

        content = Ui.column(this);
        content.setPadding(dp(16), dp(4), dp(16), dp(24));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        root.addView(scroll, Ui.weight(Ui.MATCH, 0, 1f));
        setContentView(root);

        build();
    }

    @Override
    void onPlayerChanged() {
        // settings do not depend on playback state
    }

    private void build() {
        header("Appearance");
        choice("Theme", THEMES, Prefs.theme(this), v -> {
            Prefs.setTheme(this, v);
            recreate();
        });
        accentPicker();

        header("Playback");
        choice("Audio quality", QUALITY, Prefs.quality(this), v -> {
            Prefs.setQuality(this, v);
            Toast.makeText(this, "Applies to the next song", Toast.LENGTH_SHORT).show();
        });
        toggle("Pause when headphones unplug", "Stops playback when headphones or a Bluetooth speaker disconnect",
                Prefs.pauseOnUnplug(this), v -> Prefs.setPauseOnUnplug(this, v == 1));

        header("Search");
        choice("Search source", SOURCES, Prefs.source(this), v -> Prefs.setSource(this, v));

        header("Library");
        action("Clear saved songs", "Removes every song from your Saved list", () ->
                new AlertDialog.Builder(this, dialogTheme())
                        .setTitle("Clear saved songs?")
                        .setMessage("This can't be undone.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Clear", (d, w) -> {
                            Library.clear(this);
                            Toast.makeText(this, "Saved songs cleared", Toast.LENGTH_SHORT).show();
                        })
                        .show());

        header("About");
        info("LiteTunes 1.0", "A tiny music player. Streams are resolved with NewPipeExtractor (GPL-3.0).");
    }

    private void rebuild() {
        content.removeAllViews();
        build();
    }

    // ---- row builders ----------------------------------------------------------------------

    private void header(String text) {
        TextView t = Ui.tv(this, text.toUpperCase(), 12, pal.accent, true);
        t.setLetterSpacing(0.08f);
        content.addView(t, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), dp(6), dp(22), 0, dp(8)));
    }

    private LinearLayout card() {
        LinearLayout c = Ui.column(this);
        c.setBackground(Ui.ripple(this, pal.surface, 16, pal.ripple()));
        c.setPadding(dp(18), dp(14), dp(18), dp(14));
        content.addView(c, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(8)));
        return c;
    }

    private void choice(String title, String[] options, int current, IntCallback cb) {
        LinearLayout c = card();
        c.addView(Ui.tv(this, title, 16, pal.text, true));
        c.addView(Ui.tv(this, options[Math.max(0, Math.min(current, options.length - 1))], 13, pal.sub, false));
        c.setClickable(true);
        c.setOnClickListener(v -> new AlertDialog.Builder(this, dialogTheme())
                .setTitle(title)
                .setSingleChoiceItems(options, current, (d, which) -> {
                    d.dismiss();
                    cb.accept(which);
                    if (!title.equals("Theme")) rebuild();
                })
                .show());
    }

    private void toggle(String title, String subtitle, boolean on, IntCallback cb) {
        LinearLayout c = card();
        LinearLayout row = Ui.row(this);
        LinearLayout texts = Ui.column(this);
        texts.addView(Ui.tv(this, title, 16, pal.text, true));
        texts.addView(Ui.tv(this, subtitle, 13, pal.sub, false));
        row.addView(texts, Ui.weight(0, Ui.WRAP, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(on);
        int[][] states = {{android.R.attr.state_checked}, {}};
        sw.setThumbTintList(new ColorStateList(states, new int[]{pal.accent, pal.dark ? 0xFFB0B0B8 : 0xFFF2F2F5}));
        sw.setTrackTintList(new ColorStateList(states, new int[]{pal.accentSoft() | 0x66000000, pal.surface2}));
        sw.setOnCheckedChangeListener((b, checked) -> cb.accept(checked ? 1 : 0));
        row.addView(sw, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), dp(12), 0, 0, 0));
        c.addView(row);
        c.setClickable(true);
        c.setOnClickListener(v -> sw.toggle());
    }

    private void action(String title, String subtitle, Runnable run) {
        LinearLayout c = card();
        c.addView(Ui.tv(this, title, 16, pal.text, true));
        c.addView(Ui.tv(this, subtitle, 13, pal.sub, false));
        c.setClickable(true);
        c.setOnClickListener(v -> run.run());
    }

    private void info(String title, String body) {
        LinearLayout c = Ui.column(this);
        c.setPadding(dp(18), dp(10), dp(18), dp(10));
        c.addView(Ui.tv(this, title, 15, pal.text, true));
        c.addView(Ui.tv(this, body, 13, pal.sub, false));
        content.addView(c);
    }

    private void accentPicker() {
        LinearLayout c = card();
        c.addView(Ui.tv(this, "Accent color", 16, pal.text, true));
        c.addView(Ui.tv(this, Palette.ACCENT_NAMES[pal.accentIndex], 13, pal.sub, false));

        LinearLayout swatches = Ui.row(this);
        swatches.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < Palette.ACCENTS.length; i++) {
            final int index = i;
            View dot = new View(this);
            android.graphics.drawable.GradientDrawable g = Ui.oval(Palette.ACCENTS[i]);
            if (i == pal.accentIndex) g.setStroke(dp(3), pal.text);
            dot.setBackground(g);
            dot.setClickable(true);
            dot.setOnClickListener(v -> {
                Prefs.setAccent(this, index);
                recreate();
            });
            swatches.addView(dot, Ui.margins(Ui.lp(dp(36), dp(36)), 0, 0, dp(12), 0));
        }
        c.addView(swatches, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(12), 0, 0));
    }
}
