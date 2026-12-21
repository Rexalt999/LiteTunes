package app.litetunes;

import android.content.Context;
import android.content.SharedPreferences;

/** All user settings in one place. */
final class Prefs {
    static final int REPEAT_OFF = 0, REPEAT_ALL = 1, REPEAT_ONE = 2;

    private Prefs() {}

    private static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    /** 0 = follow system, 1 = light, 2 = dark */
    static int theme(Context c) { return p(c).getInt("theme", 0); }
    static void setTheme(Context c, int v) { p(c).edit().putInt("theme", v).apply(); }

    static int accent(Context c) { return p(c).getInt("accent", 0); }
    static void setAccent(Context c, int v) { p(c).edit().putInt("accent", v).apply(); }

    /** 0 = best, 1 = balanced, 2 = data saver */
    static int quality(Context c) { return p(c).getInt("quality", 0); }
    static void setQuality(Context c, int v) { p(c).edit().putInt("quality", v).apply(); }

    /** 0 = YouTube Music songs, 1 = YouTube Music videos, 2 = all of YouTube */
    static int source(Context c) { return p(c).getInt("source", 0); }
    static void setSource(Context c, int v) { p(c).edit().putInt("source", v).apply(); }

    static boolean pauseOnUnplug(Context c) { return p(c).getBoolean("noisy", true); }
    static void setPauseOnUnplug(Context c, boolean v) { p(c).edit().putBoolean("noisy", v).apply(); }

    static boolean shuffle(Context c) { return p(c).getBoolean("shuffle", false); }
    static void setShuffle(Context c, boolean v) { p(c).edit().putBoolean("shuffle", v).apply(); }

    static int repeat(Context c) { return p(c).getInt("repeat", REPEAT_OFF); }
    static void setRepeat(Context c, int v) { p(c).edit().putInt("repeat", v).apply(); }
}
