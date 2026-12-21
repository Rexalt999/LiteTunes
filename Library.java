package app.litetunes;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

/** Saved songs, kept as one small JSON string in SharedPreferences. */
final class Library {
    private static final String PREFS = "library";
    private static final String KEY = "saved";

    private Library() {}

    static List<Track> load(Context c) {
        List<Track> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs(c).getString(KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) out.add(Track.fromJson(arr.getJSONObject(i)));
        } catch (JSONException ignored) {
        }
        return out;
    }

    /** Adds the track if missing, removes it if present. Returns true when it is now saved. */
    static boolean toggle(Context c, Track t) {
        List<Track> all = load(c);
        boolean removed = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).url.equals(t.url)) {
                all.remove(i);
                removed = true;
                break;
            }
        }
        if (!removed) all.add(0, t);
        try {
            JSONArray arr = new JSONArray();
            for (Track x : all) arr.put(x.toJson());
            prefs(c).edit().putString(KEY, arr.toString()).apply();
        } catch (JSONException ignored) {
        }
        return !removed;
    }

    static boolean contains(Context c, String url) {
        for (Track t : load(c)) {
            if (t.url.equals(url)) return true;
        }
        return false;
    }

    static void clear(Context c) {
        prefs(c).edit().remove(KEY).apply();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
