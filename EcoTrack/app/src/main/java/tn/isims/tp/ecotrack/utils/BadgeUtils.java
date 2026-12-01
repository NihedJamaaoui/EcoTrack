package tn.isims.tp.ecotrack.utils;

import android.content.Context;

import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

import tn.isims.tp.ecotrack.R;

/**
 * Badges des résidents (gagnés selon les points).
 * Les identifiants sont enregistrés tels quels dans Firestore (users.badges) ;
 * l'affichage passe par des textes traduits.
 */
public final class BadgeUtils {

    public static final String BRONZE = "Éco-Débutant";
    public static final String SILVER = "Éco-Actif";
    public static final String GOLD = "Éco-Héros";

    public static final String[] IDS = {BRONZE, SILVER, GOLD};
    public static final int[] THRESHOLDS = {100, 500, 1500};
    public static final String[] EMOJIS = {"🥉", "🥈", "🥇"};
    private static final int[] NAMES = {R.string.badge_bronze, R.string.badge_silver, R.string.badge_gold};

    private BadgeUtils() { }

    public static int index(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
        return -1;
    }

    /** Nom traduit d'un badge (ou l'identifiant brut s'il est inconnu). */
    public static String label(Context ctx, String id) {
        int i = index(id);
        return i >= 0 ? EMOJIS[i] + " " + ctx.getString(NAMES[i]) : id;
    }

    /** Badges mérités pour un nombre de points. */
    public static List<String> earnedFor(long points) {
        List<String> r = new ArrayList<>();
        for (int i = 0; i < IDS.length; i++) if (points >= THRESHOLDS[i]) r.add(IDS[i]);
        return r;
    }

    /** Badges affichables : ceux enregistrés + ceux mérités par les points. */
    public static List<String> merged(List<String> stored, long points) {
        List<String> r = new ArrayList<>();
        for (String id : IDS) {
            if ((stored != null && stored.contains(id)) || earnedFor(points).contains(id)) r.add(id);
        }
        return r;
    }

    /** Emojis compacts (ex. « 🥉🥈 ») pour une ligne de classement. */
    public static String emojis(List<String> stored, long points) {
        StringBuilder sb = new StringBuilder();
        for (String id : merged(stored, points)) sb.append(EMOJIS[index(id)]);
        return sb.toString();
    }

    /**
     * Ajoute dans Firestore les badges mérités mais pas encore enregistrés
     * (ex. points gagnés grâce à un signalement résolu). Uniquement pour soi-même.
     */
    public static void sync(String uid, List<String> stored, long points) {
        List<String> missing = new ArrayList<>();
        for (String id : earnedFor(points)) if (stored == null || !stored.contains(id)) missing.add(id);
        if (missing.isEmpty() || uid == null) return;
        FirebaseFirestore.getInstance().collection("users").document(uid)
                .update("badges", FieldValue.arrayUnion(missing.toArray()));
    }
}
