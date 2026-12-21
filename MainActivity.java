package app.litetunes;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ArrayList<Track> shown = new ArrayList<>();

    private PlayerService service;
    private ArrayAdapter<Track> adapter;
    private EditText input;
    private TextView status;
    private TextView nowPlaying;
    private Button playButton;
    private SeekBar seek;
    private boolean dragging;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateSeek();
            ui.postDelayed(this, 500);
        }
    };

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ((PlayerService.LocalBinder) binder).get();
            service.setListener(MainActivity.this::refresh);
            refresh();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            service = null;
        }
    };

    // ---- lifecycle -------------------------------------------------------------------------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        startService(new Intent(this, PlayerService.class));
    }

    @Override
    protected void onStart() {
        super.onStart();
        bindService(new Intent(this, PlayerService.class), connection, Context.BIND_AUTO_CREATE);
        ui.post(tick);
    }

    @Override
    protected void onStop() {
        ui.removeCallbacks(tick);
        if (service != null) {
            service.setListener(null);
            service = null;
        }
        unbindService(connection);
        super.onStop();
    }

    // ---- UI --------------------------------------------------------------------------------

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(12), dp(12), dp(8));

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        input = new EditText(this);
        input.setHint("Search songs");
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                doSearch();
                return true;
            }
            return false;
        });
        Button go = new Button(this);
        go.setText("Go");
        go.setOnClickListener(v -> doSearch());
        Button saved = new Button(this);
        saved.setText("Saved");
        saved.setOnClickListener(v -> showSaved());
        searchRow.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        searchRow.addView(go);
        searchRow.addView(saved);
        root.addView(searchRow);

        status = new TextView(this);
        status.setPadding(dp(4), dp(4), dp(4), dp(4));
        root.addView(status);

        ListView list = new ListView(this);
        adapter = new ArrayAdapter<Track>(this, android.R.layout.simple_list_item_2, android.R.id.text1, shown) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                Track t = getItem(position);
                ((TextView) v.findViewById(android.R.id.text1)).setText(t.title);
                ((TextView) v.findViewById(android.R.id.text2)).setText(
                        t.artist + (t.durationSec > 0 ? "  -  " + t.durationText() : ""));
                return v;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            if (service == null) return;
            service.setQueue(new ArrayList<>(shown), position);
        });
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            boolean now = Library.toggle(this, shown.get(position));
            Toast.makeText(this, now ? "Saved" : "Removed from saved", Toast.LENGTH_SHORT).show();
            return true;
        });
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        nowPlaying = new TextView(this);
        nowPlaying.setGravity(Gravity.CENTER);
        nowPlaying.setSingleLine(true);
        nowPlaying.setPadding(0, dp(8), 0, 0);
        root.addView(nowPlaying);

        seek = new SeekBar(this);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) { }
            @Override public void onStartTrackingTouch(SeekBar s) { dragging = true; }
            @Override public void onStopTrackingTouch(SeekBar s) {
                dragging = false;
                if (service != null) service.seekTo(s.getProgress());
            }
        });
        root.addView(seek);

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER);
        Button prev = new Button(this);
        prev.setText("Prev");
        prev.setOnClickListener(v -> { if (service != null) service.previous(); });
        playButton = new Button(this);
        playButton.setText("Play");
        playButton.setOnClickListener(v -> { if (service != null) service.toggle(); });
        Button next = new Button(this);
        next.setText("Next");
        next.setOnClickListener(v -> { if (service != null) service.next(); });
        controls.addView(prev);
        controls.addView(playButton);
        controls.addView(next);
        root.addView(controls);

        setContentView(root);
    }

    private void refresh() {
        if (service == null) return;
        Track t = service.current();
        nowPlaying.setText(t == null ? "Nothing playing"
                : (service.isLoading() ? "Loading: " : "") + t.title + " - " + t.artist);
        playButton.setText(service.isPlaying() ? "Pause" : "Play");
        updateSeek();
    }

    private void updateSeek() {
        if (service == null || dragging) return;
        int dur = service.getDuration();
        seek.setMax(Math.max(dur, 1));
        seek.setProgress(service.getPosition());
    }

    // ---- search and library ----------------------------------------------------------------

    private void doSearch() {
        final String query = input.getText().toString().trim();
        if (query.isEmpty()) return;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        status.setText("Searching...");

        IO.execute(() -> {
            try {
                SearchExtractor ex = ServiceList.YouTube.getSearchExtractor(
                        query,
                        Collections.singletonList(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
                        "");
                ex.fetchPage();
                final List<Track> results = new ArrayList<>();
                for (InfoItem item : ex.getInitialPage().getItems()) {
                    if (item instanceof StreamInfoItem) {
                        StreamInfoItem s = (StreamInfoItem) item;
                        results.add(new Track(s.getUrl(), s.getName(), s.getUploaderName(), s.getDuration()));
                    }
                }
                ui.post(() -> {
                    setResults(results);
                    status.setText(results.isEmpty() ? "No results" : "");
                });
            } catch (Exception e) {
                ui.post(() -> status.setText("Search failed: " + e.getMessage()));
            }
        });
    }

    private void showSaved() {
        List<Track> saved = Library.load(this);
        setResults(saved);
        status.setText(saved.isEmpty() ? "Nothing saved yet. Long-press a song to save it." : "Saved songs (long-press to remove)");
    }

    private void setResults(List<Track> tracks) {
        shown.clear();
        shown.addAll(tracks);
        adapter.notifyDataSetChanged();
    }
}
