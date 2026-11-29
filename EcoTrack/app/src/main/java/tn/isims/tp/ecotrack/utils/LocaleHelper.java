package tn.isims.tp.ecotrack.utils;

import android.content.Context;
import android.os.Build;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

public class LocaleHelper {

    public static final String[] SUPPORTED_LANGS = {"fr", "en", "ar"};
    public static final String[] LANG_LABELS = {"Français", "English", "العربية"};

    /** Applique une langue (Android 13+ natif, rétrocompat via AppCompatDelegate). */
    public static void setLocale(String langCode) {
        LocaleListCompat locales = LocaleListCompat.forLanguageTags(langCode);
        AppCompatDelegate.setApplicationLocales(locales);
    }

    public static String getCurrentLanguage(Context context) {
        if (Build.VERSION.SDK_INT >= 33) {
            return context.getResources().getConfiguration()
                    .getLocales().get(0).getLanguage();
        }
        return context.getResources().getConfiguration().locale.getLanguage();
    }
}