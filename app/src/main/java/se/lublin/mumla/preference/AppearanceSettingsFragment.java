package se.lublin.mumla.preference;

import static java.util.Locale.forLanguageTag;
import static se.lublin.mumla.Settings.PREF_LANGUAGE;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.appcompat.app.AppCompatDelegate;

import androidx.preference.ListPreference;

import java.util.Locale;

import se.lublin.mumla.R;

public class AppearanceSettingsFragment extends MumlaPreferenceFragment {
    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.settings_appearance, rootKey);

        ListPreference appearancePreference = findPreference("theme");
        if (appearancePreference != null) {
            appearancePreference.setOnPreferenceChangeListener((preference, newValue) -> {
                String mode = String.valueOf(newValue);
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    if (!isAdded()) return;
                    if ("forceLight".equals(mode)) {
                        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                    } else if ("forceDark".equals(mode)) {
                        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                    } else {
                        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                    }
                }, 400);
                return true;
            });
        }

        ListPreference colorThemePreference = findPreference("color_theme");
        if (colorThemePreference != null) {
            colorThemePreference.setOnPreferenceChangeListener((preference, newValue) -> {
                // Let ListPreference persist the value and close its dialog before recreating
                // the activity; recreating inside the preference callback loses the settings screen.
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    if (isAdded() && getActivity() != null) {
                        requireActivity().recreate();
                    }
                }, 250);
                return true;
            });
        }

        ListPreference languagePreference = findPreference(PREF_LANGUAGE);
        if (languagePreference != null) {
            String[] codes = getResources().getStringArray(R.array.languageValues);
            String[] listNames = new String[codes.length + 1];
            String[] listCodes = new String[codes.length + 1];
            listNames[0] = getString(R.string.language_system);
            listCodes[0] = "system";
            int dest = 1;
            for (String code : codes) {
                Locale locale = forLanguageTag(code);
                listNames[dest] = locale.getDisplayName(locale);
                listCodes[dest] = code;
                dest++;
            }
            languagePreference.setEntries(listNames);
            languagePreference.setEntryValues(listCodes);
        }

    }
}
