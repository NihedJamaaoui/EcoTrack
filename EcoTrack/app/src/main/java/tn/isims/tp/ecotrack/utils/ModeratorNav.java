package tn.isims.tp.ecotrack.utils;

import android.app.Activity;
import android.content.Intent;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import tn.isims.tp.ecotrack.ModeratorDashboardActivity;
import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.moderator.ModeratorAnalyticsActivity;
import tn.isims.tp.ecotrack.moderator.ModeratorChallengesActivity;
import tn.isims.tp.ecotrack.moderator.ModeratorReportsActivity;

/**
 * Barre de navigation du modérateur, identique sur tous ses écrans :
 * Accueil · Signalements · Défis · Analyses.
 */
public final class ModeratorNav {

    private ModeratorNav() {}

    public static void setup(Activity activity, BottomNavigationView nav, int selectedItemId) {
        if (nav == null) return;
        nav.setSelectedItemId(selectedItemId);
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == selectedItemId) return true;

            Class<?> target = null;
            if (id == R.id.nav_dashboard) target = ModeratorDashboardActivity.class;
            else if (id == R.id.nav_reports) target = ModeratorReportsActivity.class;
            else if (id == R.id.nav_challenges) target = ModeratorChallengesActivity.class;
            else if (id == R.id.nav_analytics) target = ModeratorAnalyticsActivity.class;
            if (target == null) return false;

            Intent intent = new Intent(activity, target);
            // Réutilise l'écran s'il est déjà ouvert : pas d'empilement infini.
            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            activity.startActivity(intent);
            activity.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            // Le tableau de bord reste la base de la pile ; les autres écrans se ferment.
            if (!(activity instanceof ModeratorDashboardActivity)) {
                activity.finish();
            }
            return true;
        });
    }

    /** À appeler dans onResume() pour resélectionner le bon onglet au retour. */
    public static void reselect(BottomNavigationView nav, int selectedItemId) {
        if (nav != null && nav.getSelectedItemId() != selectedItemId) {
            nav.getMenu().findItem(selectedItemId).setChecked(true);
        }
    }
}
