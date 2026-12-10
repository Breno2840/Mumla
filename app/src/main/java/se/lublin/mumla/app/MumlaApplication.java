package se.lublin.mumla.app;

import static androidx.appcompat.app.AppCompatDelegate.setApplicationLocales;
import static androidx.core.os.LocaleListCompat.forLanguageTags;
import static androidx.core.os.LocaleListCompat.getEmptyLocaleList;
import static se.lublin.mumla.Settings.PREF_LANGUAGE;
import static se.lublin.mumla.Settings.PREF_THEME;

import android.app.Application;
import android.content.SharedPreferences;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;

public class MumlaApplication extends Application implements SharedPreferences.OnSharedPreferenceChangeListener {
    public static final String PREF_COLOR_THEME = "color_theme";

    public static int resolveTheme(Context context) {
        String palette = PreferenceManager.getDefaultSharedPreferences(context).getString(PREF_COLOR_THEME, "ocean");
        switch (palette) {
            case "aqua": return se.lublin.mumla.R.style.Theme_Mumla_Aqua;
            case "sage": return se.lublin.mumla.R.style.Theme_Mumla_Sage;
            case "lavender": return se.lublin.mumla.R.style.Theme_Mumla_Lavender;
            case "graphite": return se.lublin.mumla.R.style.Theme_Mumla_Graphite;
            case "ocean":
            default: return se.lublin.mumla.R.style.Theme_Mumla_Ocean;
        }
    }
    @Override
    public void onCreate() {
        super.onCreate();
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);
        applyTheme(preferences);
        preferences.registerOnSharedPreferenceChangeListener(this);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences preferences, @Nullable String key) {
        if (key == null) {
            return;
        }
        switch (key) {
            case PREF_LANGUAGE:
                String language = preferences.getString(PREF_LANGUAGE, "system");
                setApplicationLocales(language.equals("system") ? getEmptyLocaleList() : forLanguageTags(language));
                break;
            case PREF_THEME:
                // Let the ListPreference dialog dismiss before AppCompat recreates activities.
                new Handler(Looper.getMainLooper()).postDelayed(() -> applyTheme(preferences), 250);
                break;
            case PREF_COLOR_THEME:
                // Activities resolve the palette before inflating their views.
                break;
        }
    }

    private static void applyTheme(SharedPreferences preferences) {
        // The "system" and "force*" values are new (see preference_notranslate.xml).
        // We let other (older) value result in system default theme, and write that
        // to the preference store.
        switch (preferences.getString(PREF_THEME, "system")) {
            case "forceLight":
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
            case "forceDark":
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
            case "system":
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                break;
            default:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                preferences.edit().putString(PREF_THEME, "system").apply();
                break;
        }
    }
}
