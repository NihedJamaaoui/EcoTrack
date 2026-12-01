package tn.isims.tp.ecotrack.utils;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * Affichage bord à bord (obligatoire avec targetSdk 35+) :
 * l'en-tête vert passe sous la barre d'état, et on ajoute sa hauteur au padding
 * pour que le contenu ne touche jamais le haut de l'écran (heure, encoche…).
 */
public final class EdgeToEdge {

    private EdgeToEdge() {}

    /** À appeler après setContentView(). header = vue qui reçoit la marge du haut. */
    public static void apply(Activity activity, View header, View bottomBar) {
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(activity.getWindow(), activity.getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(false); // icônes blanches sur fond vert

        if (header != null) {
            final int top = header.getPaddingTop();
            ViewCompat.setOnApplyWindowInsetsListener(header, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(v.getPaddingLeft(), top + bars.top, v.getPaddingRight(), v.getPaddingBottom());
                return insets;
            });
        }
        if (bottomBar != null) {
            final int bottom = bottomBar.getPaddingBottom();
            ViewCompat.setOnApplyWindowInsetsListener(bottomBar, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                        | WindowInsetsCompat.Type.ime());
                v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), bottom + bars.bottom);
                return insets;
            });
        }
    }

    /** Variante : ajoute la hauteur de la barre d'état à la MARGE du haut (cartes flottantes sur une carte). */
    public static void applyTopMargin(Activity activity, View view) {
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
        final ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        final int top = lp.topMargin;
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            lp.topMargin = top + bars.top;
            v.setLayoutParams(lp);
            return insets;
        });
    }
}
