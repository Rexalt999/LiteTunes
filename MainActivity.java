package app.litetunes;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends BaseActivity {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private final ArrayList<Track> shown = new ArrayList<>();
    private final ArrayList<Track> lastResults = new ArrayList<>();
    private final Set<String> savedUrls = new HashSet<>();

    private boolean savedTab;
    private boolean searching;
    private String message = "Search for a song to start listening";
    private int searchToken;

    private EditText input;
    private TextView tabSearch, tabSaved;
    private ListView list;
    private Rows rows;
    private View emptyState;
    private ProgressBar spinner;
    private TextView emptyText;

    // mini player
    private View mini;
    private ProgressBar miniProgress;
    private TextView miniTitle, miniSub;
    private IconView miniPlay;

    // ---- lifecycle -------------------------------------------------------------------------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        reloadSaved();
        if (savedTab) showSaved();
        rows.notifyDataSetChanged();
    }

    // ---- UI --------------------------------------------------------------------------------

    private void buildUi() {
        LinearLayout root = Ui.column(this);

        // top bar
        LinearLayout top = Ui.row(this);
        top.setPadding(dp(20), dp(10), dp(8), dp(2));
        TextView title = Ui.tv(this, "LiteTunes", 26, pal.text, true);
        top.addView(title, Ui.weight(0, Ui.WRAP, 1f));
        IconView settings = Ui.icon(this, pal, IconView.SETTINGS, pal.sub, 48, 12);
        settings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        top.addView(settings);
        root.addView(top);

        // search field
        LinearLayout searchBox = Ui.row(this);
        searchBox.setBackground(Ui.shape(this, pal.surface2, 26));
        searchBox.setPadding(dp(16), 0, dp(8), 0);
        IconView searchIcon = new IconView(this, IconView.SEARCH);
        searchIcon.setColor(pal.sub);
        searchBox.addView(searchIcon, Ui.lp(dp(22), dp(22)));
        input = new EditText(this);
        input.setHint("Search songs, artists");
        input.setHintTextColor(pal.sub);
        input.setTextColor(pal.text);
        input.setTextSize(16);
        input.setSingleLine(true);
        input.setBackground(null);
        input.setPadding(dp(12), dp(14), dp(8), dp(14));
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                doSearch();
                return true;
            }
            return false;
        });
        searchBox.addView(input, Ui.weight(0, Ui.WRAP, 1f));
        root.addView(searchBox, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), dp(16), dp(8), dp(16), dp(8)));

        // tabs
        LinearLayout tabs = Ui.row(this);
        tabs.setPadding(dp(4), dp(4), dp(4), dp(4));
        tabs.setBackground(Ui.shape(this, pal.surface, 22));
        tabSearch = tab("Search", false);
        tabSaved = tab("Saved", true);
        tabs.addView(tabSearch, Ui.weight(0, dp(38), 1f));
        tabs.addView(tabSaved, Ui.weight(0, dp(38), 1f));
        root.addView(tabs, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), dp(16), dp(2), dp(16), dp(6)));

        // list + empty state
        FrameLayout body = new FrameLayout(this);
        list = new ListView(this);
        rows = new Rows();
        list.setAdapter(rows);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        list.setClipToPadding(false);
        list.setPadding(dp(8), dp(4), dp(8), dp(12));
        list.setOnItemClickListener((parent, view, position, id) -> {
            if (service == null) return;
            service.setQueue(new ArrayList<>(shown), position);
        });
        body.addView(list, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        LinearLayout empty = Ui.column(this);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(32), dp(32), dp(32), dp(32));
        spinner = new ProgressBar(this);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(pal.accent));
        empty.addView(spinner, Ui.lp(dp(36), dp(36)));
        emptyText = Ui.tv(this, "", 15, pal.sub, false);
        emptyText.setGravity(Gravity.CENTER);
        empty.addView(emptyText, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(12), 0, 0));
        emptyState = empty;
        body.addView(empty, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
        root.addView(body, Ui.weight(Ui.MATCH, 0, 1f));

        root.addView(buildMini());
        setContentView(root);
        styleTabs();
    }

    private TextView tab(String label, boolean saved) {
        TextView t = Ui.tv(this, label, 14, pal.sub, true);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(v -> selectTab(saved));
        return t;
    }

    private void styleTabs() {
        styleTab(tabSearch, !savedTab);
        styleTab(tabSaved, savedTab);
    }

    private void styleTab(TextView t, boolean selected) {
        t.setTextColor(selected ? pal.onAccent : pal.sub);
        t.setBackground(selected ? Ui.shape(this, pal.accent, 18) : null);
    }

    private View buildMini() {
        LinearLayout card = Ui.column(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(pal.surface);
        float r = dp(18);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        card.setBackground(bg);
        card.setElevation(dp(10));
        card.setClickable(true);
        card.setOnClickListener(v -> startActivity(new Intent(this, PlayerActivity.class)));

        miniProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        miniProgress.setProgressTintList(ColorStateList.valueOf(pal.accent));
        miniProgress.setProgressBackgroundTintList(ColorStateList.valueOf(pal.surface2));
        card.addView(miniProgress, Ui.margins(Ui.lp(Ui.MATCH, dp(3)), dp(18), 0, dp(18), 0));

        LinearLayout row = Ui.row(this);
        row.setPadding(dp(14), dp(8), dp(6), dp(8));

        FrameLayout art = new FrameLayout(this);
        art.setBackground(Ui.shape(this, pal.accentSoft(), 10));
        IconView note = new IconView(this, IconView.NOTE);
        note.setColor(pal.accent);
        art.addView(note, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        row.addView(art, Ui.lp(dp(42), dp(42)));

        LinearLayout col = Ui.column(this);
        miniTitle = Ui.oneLine(Ui.tv(this, "", 15, pal.text, true));
        miniSub = Ui.oneLine(Ui.tv(this, "", 12, pal.sub, false));
        col.addView(miniTitle);
        col.addView(miniSub);
        row.addView(col, Ui.margins(Ui.weight(0, Ui.WRAP, 1f), dp(12), 0, dp(4), 0));

        miniPlay = Ui.icon(this, pal, IconView.PLAY, pal.text, 46, 11);
        miniPlay.setOnClickListener(v -> { if (service != null) service.toggle(); });
        row.addView(miniPlay);
        IconView next = Ui.icon(this, pal, IconView.NEXT, pal.text, 46, 11);
        next.setOnClickListener(v -> { if (service != null) service.next(); });
        row.addView(next);
        card.addView(row);

        mini = card;
        card.setVisibility(View.GONE);
        return card;
    }

    // ---- state -> views --------------------------------------------------------------------

    @Override
    void onPlayerChanged() {
        if (service == null) return;
        Track t = service.current();
        Ui.show(mini, t != null);
        if (t != null) {
            miniTitle.setText(t.title);
            miniSub.setText(service.isLoading() ? "Loading..." : t.artist);
            miniPlay.setType(service.isPlaying() ? IconView.PAUSE : IconView.PLAY);
        }
        rows.notifyDataSetChanged();
        onTick();
    }

    @Override
    void onTick() {
        if (service == null) return;
        int dur = service.getDuration();
        miniProgress.setMax(Math.max(dur, 1));
        miniProgress.setProgress(service.getPosition());
    }

    private void render() {
        boolean empty = shown.isEmpty();
        Ui.show(emptyState, empty);
        Ui.show(spinner, empty && searching);
        emptyText.setText(message);
        rows.notifyDataSetChanged();
    }

    // ---- search and library ----------------------------------------------------------------

    private void selectTab(boolean saved) {
        if (savedTab == saved) return;
        savedTab = saved;
        styleTabs();
        if (saved) {
            showSaved();
        } else {
            shown.clear();
            shown.addAll(lastResults);
            message = lastResults.isEmpty() ? "Search for a song to start listening" : "";
            render();
        }
    }

    private void reloadSaved() {
        savedUrls.clear();
        for (Track t : Library.load(this)) savedUrls.add(t.url);
    }

    private void showSaved() {
        List<Track> saved = Library.load(this);
        shown.clear();
        shown.addAll(saved);
        message = saved.isEmpty() ? "No saved songs yet.\nTap the heart on a song to keep it here." : "";
        searching = false;
        render();
    }

    private void doSearch() {
        final String query = input.getText().toString().trim();
        if (query.isEmpty()) return;
        ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(input.getWindowToken(), 0);
        if (savedTab) {
            savedTab = false;
            styleTabs();
        }
        final int token = ++searchToken;
        final int source = Prefs.source(this);
        searching = true;
        shown.clear();
        message = "Searching...";
        render();

        IO.execute(() -> {
            try {
                String filter = source == 0 ? YoutubeSearchQueryHandlerFactory.MUSIC_SONGS
                        : source == 1 ? YoutubeSearchQueryHandlerFactory.MUSIC_VIDEOS
                        : YoutubeSearchQueryHandlerFactory.VIDEOS;
                SearchExtractor ex = ServiceList.YouTube.getSearchExtractor(
                        query, Collections.singletonList(filter), "");
                ex.fetchPage();
                final List<Track> results = new ArrayList<>();
                for (InfoItem item : ex.getInitialPage().getItems()) {
                    if (item instanceof StreamInfoItem) {
                        StreamInfoItem s = (StreamInfoItem) item;
                        results.add(new Track(s.getUrl(), s.getName(), s.getUploaderName(), s.getDuration()));
                    }
                }
                ui.post(() -> {
                    if (token != searchToken || savedTab) return;
                    searching = false;
                    lastResults.clear();
                    lastResults.addAll(results);
                    shown.clear();
                    shown.addAll(results);
                    message = results.isEmpty() ? "No results for \"" + query + "\"" : "";
                    render();
                });
            } catch (Exception e) {
                ui.post(() -> {
                    if (token != searchToken || savedTab) return;
                    searching = false;
                    message = "Search failed.\nCheck your connection and try again.\n(" + e.getMessage() + ")";
                    render();
                });
            }
        });
    }

    private void toggleSaved(Track t) {
        boolean now = Library.toggle(this, t);
        if (now) savedUrls.add(t.url);
        else savedUrls.remove(t.url);
        Toast.makeText(this, now ? "Saved" : "Removed from saved", Toast.LENGTH_SHORT).show();
        if (savedTab) showSaved();
        else rows.notifyDataSetChanged();
    }

    // ---- list rows -------------------------------------------------------------------------

    private static final class Row {
        LinearLayout root;
        TextView title, sub, dur;
        IconView heart;
    }

    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Row r;
            if (convertView == null) {
                r = makeRow();
                r.root.setTag(r);
            } else {
                r = (Row) convertView.getTag();
            }
            Track t = shown.get(position);
            Track playing = service != null ? service.current() : null;
            boolean isCurrent = playing != null && playing.url.equals(t.url);

            r.title.setText(t.title);
            r.title.setTextColor(isCurrent ? pal.accent : pal.text);
            r.sub.setText(t.artist);
            r.dur.setText(t.durationText());
            r.heart.setFilled(savedUrls.contains(t.url));
            r.heart.setColor(savedUrls.contains(t.url) ? pal.accent : pal.sub);
            r.heart.setTag(position);
            r.root.setBackground(Ui.ripple(MainActivity.this, isCurrent ? pal.surface : Color.TRANSPARENT, 14, pal.ripple()));
            return r.root;
        }

        private Row makeRow() {
            Row r = new Row();
            LinearLayout row = Ui.row(MainActivity.this);
            row.setPadding(dp(10), dp(8), dp(2), dp(8));

            FrameLayout art = new FrameLayout(MainActivity.this);
            art.setBackground(Ui.shape(MainActivity.this, pal.accentSoft(), 12));
            IconView note = new IconView(MainActivity.this, IconView.NOTE);
            note.setColor(pal.accent);
            art.addView(note, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
            row.addView(art, Ui.lp(dp(48), dp(48)));

            LinearLayout col = Ui.column(MainActivity.this);
            r.title = Ui.oneLine(Ui.tv(MainActivity.this, "", 16, pal.text, true));
            r.sub = Ui.oneLine(Ui.tv(MainActivity.this, "", 13, pal.sub, false));
            col.addView(r.title);
            col.addView(r.sub);
            row.addView(col, Ui.margins(Ui.weight(0, Ui.WRAP, 1f), dp(12), 0, dp(8), 0));

            r.dur = Ui.tv(MainActivity.this, "", 12, pal.sub, false);
            row.addView(r.dur);

            r.heart = Ui.icon(MainActivity.this, pal, IconView.HEART, pal.sub, 44, 11);
            r.heart.setOnClickListener(v -> {
                int pos = (Integer) v.getTag();
                if (pos >= 0 && pos < shown.size()) toggleSaved(shown.get(pos));
            });
            row.addView(r.heart);

            r.root = row;
            return r;
        }
    }
}
