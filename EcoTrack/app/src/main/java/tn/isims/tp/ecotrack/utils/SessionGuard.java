package tn.isims.tp.ecotrack.utils;

import android.app.Activity;
import android.content.Intent;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;

import tn.isims.tp.ecotrack.LoginActivity;
import tn.isims.tp.ecotrack.R;

/**
 * Vérifie que la session Firebase est toujours valide.
 * Après un changement de mot de passe (dans l'app ou via l'e-mail de réinitialisation),
 * Firebase révoque les anciens jetons : l'utilisateur est alors renvoyé vers la connexion.
 */
public final class SessionGuard {

    private SessionGuard() {}

    public static void check(Activity activity) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            goToLogin(activity, false);
            return;
        }
        user.getIdToken(true).addOnFailureListener(e -> {
            if (e instanceof FirebaseAuthInvalidUserException
                    || (e.getMessage() != null && e.getMessage().contains("TOKEN_EXPIRED"))
                    || e instanceof com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) {
                goToLogin(activity, true);
            }
            // Autres erreurs (pas de réseau…) : on ne déconnecte pas.
        });
    }

    /** Déconnecte et ouvre l'écran de connexion en vidant la pile d'écrans. */
    public static void goToLogin(Activity activity, boolean showExpiredMessage) {
        if (activity == null || activity.isFinishing()) return;
        FirebaseAuth.getInstance().signOut();
        if (showExpiredMessage) {
            Toast.makeText(activity, R.string.session_expired_login_again, Toast.LENGTH_LONG).show();
        }
        Intent intent = new Intent(activity, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }
}
