package app.bayt;

import android.app.Application;

/** Loads the settings before any screen, service or alarm runs. */
public final class App extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Prefs.init(this);
    }
}
