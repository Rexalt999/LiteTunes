package app.litetunes;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

/** Shared theme application and player-service binding for every screen. */
abstract class BaseActivity extends Activity implements PlayerService.Listener {
    Palette pal;
    PlayerService service;
    final Handler ui = new Handler(Looper.getMainLooper());

    private int themeSignature;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            onTick();
            ui.postDelayed(this, 500);
        }
    };

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ((PlayerService.LocalBinder) binder).get();
            service.addListener(BaseActivity.this);
            onPlayerChanged();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            service = null;
        }
    };

    /** Called on the main thread when the queue, track or play state changes. */
    abstract void onPlayerChanged();

    /** Called twice a second while the screen is visible. */
    void onTick() {}

    @Override
    public void onChanged() {
        onPlayerChanged();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pal = Palette.of(this);
        themeSignature = pal.signature();

        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setBackgroundDrawable(new ColorDrawable(pal.bg));
        w.setStatusBarColor(pal.bg);
        w.setNavigationBarColor(pal.bg);
        if (Build.VERSION.SDK_INT >= 23 && !pal.dark) {
            int flags = w.getDecorView().getSystemUiVisibility() | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        bindService(new Intent(this, PlayerService.class), connection, Context.BIND_AUTO_CREATE);
        ui.post(tickRunnable);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Palette.of(this).signature() != themeSignature) recreate();
    }

    @Override
    protected void onStop() {
        ui.removeCallbacks(tickRunnable);
        if (service != null) {
            service.removeListener(this);
            service = null;
        }
        unbindService(connection);
        super.onStop();
    }

    int dp(float v) {
        return Ui.dp(this, v);
    }

    /** Dialog theme matching the app theme. */
    int dialogTheme() {
        return pal.dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
    }
}
