package tn.isims.tp.ecotrack.utils;

import android.content.Context;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestoreException;

import tn.isims.tp.ecotrack.R;

/** Messages d'erreur Firebase compréhensibles (et traduits) pour l'utilisateur. */
public final class FirebaseErrors {

    private FirebaseErrors() {}

    public static String message(Context ctx, Exception e) {
        if (e == null) return ctx.getString(R.string.error_unknown);
        Throwable t = e;
        while (t != null) {
            if (t instanceof FirebaseFirestoreException) {
                FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) t).getCode();
                if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    return ctx.getString(R.string.error_permission_denied);
                }
                if (code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                    return ctx.getString(R.string.error_offline);
                }
            }
            t = t.getCause();
        }
        return e.getMessage() != null ? e.getMessage() : ctx.getString(R.string.error_unknown);
    }

    /**
     * true si l'erreur doit être ignorée : utilisateur déconnecté (les écoutes Firestore
     * renvoient « permission refusée » juste après la déconnexion) ou écran en cours de fermeture.
     */
    public static boolean shouldIgnore(android.app.Activity activity) {
        return FirebaseAuth.getInstance().getCurrentUser() == null
                || activity == null || activity.isFinishing() || activity.isDestroyed();
    }
}
