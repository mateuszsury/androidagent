package dev.mateuszsury.androidagent;

import android.app.Application;
import android.content.Context;

/** Initializes the explicit app-language preference before services or screens load UI text. */
public final class AgentApplication extends Application {
    @Override protected void attachBaseContext(Context base) {
        AppLanguage.initialize(base);
        super.attachBaseContext(AppLanguage.wrap(base));
    }
}
