package tn.isims.tp.ecotrack.utils;

import android.content.Context;

import tn.isims.tp.ecotrack.R;

/**
 * Point unique pour l'affichage des statuts d'un signalement.
 * Les valeurs stockées dans Firestore restent : SOUMIS, EN_EXAMEN, EN_COURS, RESOLU, REFUSE.
 * Résident et modérateur utilisent les mêmes libellés et couleurs → affichage cohérent.
 */
public final class StatusUtils {

    public static final String SOUMIS = "SOUMIS";
    public static final String EN_EXAMEN = "EN_EXAMEN";
    public static final String EN_COURS = "EN_COURS";
    public static final String RESOLU = "RESOLU";
    public static final String REFUSE = "REFUSE";

    private StatusUtils() {}

    public static String normalize(String status) {
        if (status == null || status.trim().isEmpty()) return SOUMIS;
        return status.trim().toUpperCase(java.util.Locale.ROOT);
    }

    /** Libellé côté résident (ex. « Soumis »). */
    public static String label(Context ctx, String status) {
        switch (normalize(status)) {
            case EN_EXAMEN: return ctx.getString(R.string.st_en_examen);
            case EN_COURS: return ctx.getString(R.string.st_en_cours);
            case RESOLU: return ctx.getString(R.string.st_resolu);
            case REFUSE: return ctx.getString(R.string.st_refuse);
            default: return ctx.getString(R.string.st_soumis);
        }
    }

    /** Libellé côté modérateur (un signalement soumis est « Nouveau »). */
    public static String moderatorLabel(Context ctx, String status) {
        if (SOUMIS.equals(normalize(status))) return ctx.getString(R.string.st_new);
        return label(ctx, status);
    }

    public static int backgroundRes(String status) {
        switch (normalize(status)) {
            case EN_EXAMEN: return R.drawable.bg_status_en_examen;
            case EN_COURS: return R.drawable.bg_status_en_cours;
            case RESOLU: return R.drawable.bg_status_resolu;
            case REFUSE: return R.drawable.bg_status_refuse;
            default: return R.drawable.bg_status_soumis;
        }
    }

    public static int colorRes(String status) {
        switch (normalize(status)) {
            case EN_EXAMEN: return R.color.status_review;
            case EN_COURS: return R.color.status_progress;
            case RESOLU: return R.color.status_resolved;
            case REFUSE: return R.color.status_refused;
            default: return R.color.status_submitted;
        }
    }

    /** Étape de la frise (1 à 4). Un signalement refusé reste à l'étape d'examen. */
    public static int step(String status) {
        switch (normalize(status)) {
            case EN_EXAMEN: return 2;
            case EN_COURS: return 3;
            case RESOLU: return 4;
            case REFUSE: return 2;
            default: return 1;
        }
    }

    public static boolean isClosed(String status) {
        String s = normalize(status);
        return RESOLU.equals(s) || REFUSE.equals(s);
    }
}
