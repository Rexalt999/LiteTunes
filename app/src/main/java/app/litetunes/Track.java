package app.litetunes;

import org.json.JSONException;
import org.json.JSONObject;

final class Track {
    final String url;
    final String title;
    final String artist;
    final long durationSec;

    Track(String url, String title, String artist, long durationSec) {
        this.url = url;
        this.title = title;
        this.artist = artist;
        this.durationSec = durationSec;
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject()
                .put("url", url)
                .put("title", title)
                .put("artist", artist)
                .put("dur", durationSec);
    }

    static Track fromJson(JSONObject o) {
        return new Track(o.optString("url"), o.optString("title"), o.optString("artist"), o.optLong("dur"));
    }

    String durationText() {
        if (durationSec <= 0) return "";
        return (durationSec / 60) + ":" + String.format("%02d", durationSec % 60);
    }
}
