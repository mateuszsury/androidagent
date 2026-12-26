package dev.mateuszsury.androidagent;

import android.content.Context;
import android.content.res.Configuration;
import java.util.Locale;

/** An explicit UI language independent of the phone's system locale. */
final class AppLanguage {
    private static final String FILE = "app_language";
    private static final String KEY = "language";
    static final String ENGLISH = "en";
    static final String POLISH = "pl";
    private static volatile String active = ENGLISH;
    private AppLanguage() {}

    static void initialize(Context context) { active = get(context); }
    static boolean polish() { return POLISH.equals(active); }
    static String t(String english, String polish) { return polish() ? polish : english; }
    static String plural(int n, String one, String many, String plOne, String plFew, String plMany) {
        if (!polish()) return n == 1 ? one : many;
        int ones = Math.abs(n % 10), tens = Math.abs(n % 100);
        return n == 1 ? plOne : ones >= 2 && ones <= 4 && (tens < 12 || tens > 14) ? plFew : plMany;
    }
    static boolean either(String value, String english, String polish) { return english.equals(value) || polish.equals(value); }


    static String normalize(String value) {
        return POLISH.equals(value) ? POLISH : ENGLISH;
    }

    static String get(Context context) {
        return normalize(context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, ENGLISH));
    }

    static boolean set(Context context, String language) {
        String next = normalize(language);
        if (get(context).equals(next)) return false;
        boolean saved = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, next).commit();
        if (saved) active = next;
        return saved;
    }

    static Context wrap(Context base) {
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.setLocale(Locale.forLanguageTag(get(base)));
        return base.createConfigurationContext(configuration);
    }

    static String text(Context context, int id) {
        return wrap(context).getString(id);
    }
}
