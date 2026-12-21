package app.litetunes;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;

/** Resolved colours for the current theme and accent. */
final class Palette {
    static final int[] ACCENTS = {0xFF1DB954, 0xFF2E7DF6, 0xFF8E5CF7, 0xFFE0489B, 0xFFF28C28, 0xFFE5484D};
    static final String[] ACCENT_NAMES = {"Green", "Blue", "Purple", "Pink", "Orange", "Red"};

    final boolean dark;
    final int accentIndex;
    final int bg, surface, surface2, text, sub, accent, onAccent;

    private Palette(boolean dark, int accentIndex) {
        this.dark = dark;
        this.accentIndex = accentIndex;
        this.accent = ACCENTS[accentIndex];
        this.onAccent = 0xFFFFFFFF;
        if (dark) {
            bg = 0xFF111114;
            surface = 0xFF1C1C21;
            surface2 = 0xFF2A2A31;
            text = 0xFFF2F2F5;
            sub = 0xFF9C9CA6;
        } else {
            bg = 0xFFF6F6F8;
            surface = 0xFFFFFFFF;
            surface2 = 0xFFE9E9EE;
            text = 0xFF18181B;
            sub = 0xFF6A6A74;
        }
    }

    static Palette of(Context c) {
        int mode = Prefs.theme(c);
        boolean dark = mode == 2 || (mode == 0 && (c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
        int a = Prefs.accent(c);
        if (a < 0 || a >= ACCENTS.length) a = 0;
        return new Palette(dark, a);
    }

    int signature() {
        return (dark ? 1 : 0) | (accentIndex << 1);
    }

    int accentSoft() {
        return Color.argb(0x2E, Color.red(accent), Color.green(accent), Color.blue(accent));
    }

    int ripple() {
        return dark ? 0x33FFFFFF : 0x22000000;
    }
}
