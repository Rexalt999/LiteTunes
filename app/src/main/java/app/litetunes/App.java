package app.litetunes;

import android.app.Application;

import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.localization.Localization;

import java.util.Locale;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        NewPipe.init(new DownloaderImpl(), Localization.fromLocale(Locale.getDefault()));
    }
}
