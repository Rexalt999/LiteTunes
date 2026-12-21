package app.litetunes;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.widget.Toast;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.StreamInfo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Owns the queue and the MediaPlayer, and keeps playing in the background with a media notification. */
public class PlayerService extends Service {
    static final String ACT_TOGGLE = "app.litetunes.TOGGLE";
    static final String ACT_NEXT = "app.litetunes.NEXT";
    static final String ACT_PREV = "app.litetunes.PREV";
    static final String ACT_STOP = "app.litetunes.STOP";

    private static final String CHANNEL = "playback";
    private static final int NOTIF_ID = 1;

    interface Listener {
        void onChanged();
    }

    class LocalBinder extends Binder {
        PlayerService get() {
            return PlayerService.this;
        }
    }

    private final IBinder binder = new LocalBinder();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final ArrayList<Track> queue = new ArrayList<>();
    private final ArrayDeque<Integer> history = new ArrayDeque<>();
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
    private final Random random = new Random();

    private int index = -1;
    private int generation;          // bumps on every track change so stale loads are dropped
    private boolean loading;
    private boolean prepared;
    private boolean foreground;
    private long sleepEnd;           // elapsedRealtime when the sleep timer fires, 0 when off
    private MediaPlayer player;
    private MediaSession session;
    private AudioManager audio;

    private final Runnable sleepRunnable = () -> {
        sleepEnd = 0;
        pause();
        notifyListeners();
    };

    private final AudioManager.OnAudioFocusChangeListener focusListener = change -> {
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            pause();
        } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK && player != null && prepared) {
            player.setVolume(0.3f, 0.3f);
        } else if (change == AudioManager.AUDIOFOCUS_GAIN && player != null && prepared) {
            player.setVolume(1f, 1f);
        }
    };

    private final BroadcastReceiver noisyReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Prefs.pauseOnUnplug(PlayerService.this)) pause();
        }
    };

    // ---- lifecycle -------------------------------------------------------------------------

    @Override
    public void onCreate() {
        super.onCreate();
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Playback", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }

        session = new MediaSession(this, "LiteTunes");
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { resume(); }
            @Override public void onPause() { pause(); }
            @Override public void onSkipToNext() { next(); }
            @Override public void onSkipToPrevious() { previous(); }
            @Override public void onSeekTo(long pos) { seekTo((int) pos); }
            @Override public void onStop() { stopAll(); }
        });
        session.setActive(true);

        registerReceiver(noisyReceiver, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACT_TOGGLE.equals(action)) toggle();
        else if (ACT_NEXT.equals(action)) next();
        else if (ACT_PREV.equals(action)) previous();
        else if (ACT_STOP.equals(action)) stopAll();
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    @Override
    public void onDestroy() {
        generation++;
        main.removeCallbacks(sleepRunnable);
        releasePlayer();
        try {
            unregisterReceiver(noisyReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        session.release();
        io.shutdownNow();
        super.onDestroy();
    }

    // ---- public API (main thread) ----------------------------------------------------------

    void addListener(Listener l) {
        listeners.addIfAbsent(l);
    }

    void removeListener(Listener l) {
        listeners.remove(l);
    }

    void setQueue(List<Track> tracks, int startIndex) {
        // Keeps the service alive after the last screen unbinds, even if an earlier stop ended its start.
        startService(new Intent(this, PlayerService.class));
        queue.clear();
        queue.addAll(tracks);
        history.clear();
        playIndex(startIndex);
    }

    Track current() {
        return index >= 0 && index < queue.size() ? queue.get(index) : null;
    }

    boolean isLoading() {
        return loading;
    }

    boolean isPlaying() {
        return player != null && prepared && player.isPlaying();
    }

    int getPosition() {
        return player != null && prepared ? player.getCurrentPosition() : 0;
    }

    int getDuration() {
        return player != null && prepared ? player.getDuration() : 0;
    }

    void seekTo(int ms) {
        if (player != null && prepared) {
            player.seekTo(ms);
            updateSession();
        }
    }

    void toggle() {
        if (isPlaying()) pause();
        else resume();
    }

    void resume() {
        if (player == null || !prepared) return;
        if (audio.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
                != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            return;
        }
        player.start();
        refresh();
    }

    void pause() {
        if (player != null && prepared && player.isPlaying()) {
            player.pause();
            refresh();
        }
    }

    void next() {
        advance(false);
    }

    void previous() {
        if (getPosition() > 3000) {
            seekTo(0);
        } else if (Prefs.shuffle(this) && !history.isEmpty()) {
            playIndex(history.pop());
        } else if (index > 0) {
            playIndex(index - 1);
        } else if (Prefs.repeat(this) == Prefs.REPEAT_ALL && !queue.isEmpty()) {
            playIndex(queue.size() - 1);
        } else {
            seekTo(0);
        }
    }

    /** 0 turns the timer off. */
    void setSleepTimer(int minutes) {
        main.removeCallbacks(sleepRunnable);
        if (minutes > 0) {
            sleepEnd = SystemClock.elapsedRealtime() + minutes * 60_000L;
            main.postDelayed(sleepRunnable, minutes * 60_000L);
        } else {
            sleepEnd = 0;
        }
        notifyListeners();
    }

    /** Milliseconds until the sleep timer fires, or 0 when it is off. */
    long sleepRemaining() {
        return sleepEnd == 0 ? 0 : Math.max(0, sleepEnd - SystemClock.elapsedRealtime());
    }

    // ---- playback --------------------------------------------------------------------------

    private void advance(boolean auto) {
        if (queue.isEmpty()) return;
        int repeat = Prefs.repeat(this);
        if (auto && repeat == Prefs.REPEAT_ONE) {
            playIndex(index);
            return;
        }
        if (Prefs.shuffle(this)) {
            history.push(index);
            int n = index;
            if (queue.size() > 1) {
                while (n == index) n = random.nextInt(queue.size());
            }
            playIndex(n);
            return;
        }
        int n = index + 1;
        if (n >= queue.size()) {
            if (repeat == Prefs.REPEAT_ALL) {
                n = 0;
            } else {
                if (auto) refresh();   // queue finished: stay on the last track, paused
                return;
            }
        }
        playIndex(n);
    }

    private void playIndex(int i) {
        if (i < 0 || i >= queue.size()) return;
        index = i;
        final int gen = ++generation;
        final Track track = queue.get(i);
        final int quality = Prefs.quality(this);
        releasePlayer();
        loading = true;
        refresh();

        io.execute(() -> {
            try {
                final String url = resolveAudioUrl(track.url, quality);
                main.post(() -> {
                    if (gen == generation) startPlayer(url, gen);
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (gen != generation) return;
                    loading = false;
                    Toast.makeText(this, "Can't play: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    refresh();
                });
            }
        });
    }

    private static String resolveAudioUrl(String pageUrl, int quality) throws Exception {
        StreamInfo info = StreamInfo.getInfo(ServiceList.YouTube, pageUrl);

        List<AudioStream> m4a = new ArrayList<>();
        List<AudioStream> anyProgressive = new ArrayList<>();
        for (AudioStream a : info.getAudioStreams()) {
            if (a.getDeliveryMethod() != DeliveryMethod.PROGRESSIVE_HTTP) continue;
            anyProgressive.add(a);
            if (a.getFormat() == MediaFormat.M4A) m4a.add(a);
        }
        // MediaPlayer plays AAC/M4A on every Android version; fall back to any progressive stream.
        List<AudioStream> candidates = !m4a.isEmpty() ? m4a : anyProgressive;
        if (candidates.isEmpty()) throw new IllegalStateException("no playable audio stream");

        Collections.sort(candidates, new Comparator<AudioStream>() {
            @Override
            public int compare(AudioStream x, AudioStream y) {
                return Integer.compare(x.getAverageBitrate(), y.getAverageBitrate());
            }
        });
        int pick = quality == 0 ? candidates.size() - 1 : quality == 2 ? 0 : candidates.size() / 2;
        return candidates.get(pick).getContent();
    }

    private void startPlayer(String url, int gen) {
        if (audio.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
                != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            loading = false;
            refresh();
            return;
        }
        MediaPlayer mp = new MediaPlayer();
        player = mp;
        prepared = false;
        mp.setAudioAttributes(new AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .build());
        mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        mp.setOnPreparedListener(p -> {
            if (gen != generation) return;
            prepared = true;
            loading = false;
            p.start();
            refresh();
        });
        mp.setOnCompletionListener(p -> {
            if (gen == generation) advance(true);
        });
        mp.setOnErrorListener((p, what, extra) -> {
            if (gen == generation) {
                loading = false;
                Toast.makeText(this, "Playback error (" + what + ")", Toast.LENGTH_SHORT).show();
                releasePlayer();
                refresh();
            }
            return true;
        });
        try {
            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", DownloaderImpl.USER_AGENT);
            mp.setDataSource(this, Uri.parse(url), headers);
            mp.prepareAsync();
        } catch (Exception e) {
            loading = false;
            Toast.makeText(this, "Can't open stream: " + e.getMessage(), Toast.LENGTH_LONG).show();
            releasePlayer();
            refresh();
        }
    }

    private void releasePlayer() {
        prepared = false;
        if (player != null) {
            try {
                player.reset();
                player.release();
            } catch (Exception ignored) {
            }
            player = null;
        }
    }

    private void stopAll() {
        generation++;
        loading = false;
        releasePlayer();
        audio.abandonAudioFocus(focusListener);
        if (foreground) {
            stopForeground(true);
            foreground = false;
        }
        updateSession();
        notifyListeners();
        stopSelf();
    }

    // ---- notification and session ----------------------------------------------------------

    private void refresh() {
        updateSession();
        Notification n = buildNotification();
        if (!foreground) {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIF_ID, n);
            }
            foreground = true;
        } else {
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(NOTIF_ID, n);
        }
        if (!isPlaying() && !loading && foreground) {
            stopForeground(false); // keep the notification so it can be resumed, but let the system reclaim the service
            foreground = false;
        }
        notifyListeners();
    }

    private void notifyListeners() {
        for (Listener l : listeners) l.onChanged();
    }

    private void updateSession() {
        Track t = current();
        if (t != null) {
            session.setMetadata(new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, t.title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, t.artist)
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, getDuration() > 0 ? getDuration() : t.durationSec * 1000)
                    .build());
        }
        int state = isPlaying() ? PlaybackState.STATE_PLAYING
                : loading ? PlaybackState.STATE_BUFFERING
                : t != null ? PlaybackState.STATE_PAUSED : PlaybackState.STATE_STOPPED;
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                        | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS
                        | PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_STOP)
                .setState(state, getPosition(), isPlaying() ? 1f : 0f)
                .build());
    }

    private PendingIntent action(String act) {
        Intent i = new Intent(this, PlayerService.class).setAction(act);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getService(this, act.hashCode(), i, flags);
    }

    @SuppressWarnings("deprecation")
    private Notification buildNotification() {
        Track t = current();
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);

        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

        b.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(t != null ? t.title : "LiteTunes")
                .setContentText(loading ? "Loading..." : t != null ? t.artist : "")
                .setContentIntent(PendingIntent.getActivity(this, 0, open, flags))
                .setOngoing(isPlaying())
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(android.R.drawable.ic_media_previous, "Previous", action(ACT_PREV))
                .addAction(isPlaying() ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                        isPlaying() ? "Pause" : "Play", action(ACT_TOGGLE))
                .addAction(android.R.drawable.ic_media_next, "Next", action(ACT_NEXT))
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", action(ACT_STOP))
                .setStyle(new Notification.MediaStyle()
                        .setMediaSession(session.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2));
        return b.build();
    }
}
