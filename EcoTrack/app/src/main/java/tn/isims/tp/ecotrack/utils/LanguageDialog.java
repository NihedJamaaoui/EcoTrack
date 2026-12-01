package tn.isims.tp.ecotrack.utils;

import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import tn.isims.tp.ecotrack.R;

/** Boîte de choix de langue partagée par le résident et le modérateur. */
public final class LanguageDialog {

    private LanguageDialog() {}

    public static void show(Context context) {
        String[] labels = {"🇫🇷  Français", "🇬🇧  English", "🇹🇳  العربية"};
        String[] codes = {"fr", "en", "ar"};

        String current = AppCompatDelegate.getApplicationLocales().toLanguageTags();
        if (current == null || current.isEmpty()) {
            current = LocaleHelper.getCurrentLanguage(context);
        }
        int selected = 0;
        for (int i = 0; i < codes.length; i++) {
            if (current.startsWith(codes[i])) { selected = i; break; }
        }

        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.choose_language)
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    dialog.dismiss();
                    AppCompatDelegate.setApplicationLocales(
                            LocaleListCompat.forLanguageTags(codes[which]));
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }
}
