
package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class SignupActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private TextInputLayout tilName;
    private TextInputLayout tilEmail;
    private TextInputLayout tilPassword;
    private TextInputLayout tilConfirmPassword;

    private TextInputEditText etName;
    private TextInputEditText etEmail;
    private TextInputEditText etPassword;
    private TextInputEditText etConfirmPassword;

    private MaterialButton btnSignup;
    private MaterialButton btnGoToLogin;

    private ProgressBar progressBar;

    private boolean isSigningUp = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        bindViews();
        setupListeners();
        playEntranceAnimations();
    }

    // =====================================================
    // INITIALISATION
    // =====================================================

    private void bindViews() {

        tilName = findViewById(R.id.tilSignupName);
        tilEmail = findViewById(R.id.tilSignupEmail);
        tilPassword = findViewById(R.id.tilSignupPassword);
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword);

        etName = findViewById(R.id.etSignupName);
        etEmail = findViewById(R.id.etSignupEmail);
        etPassword = findViewById(R.id.etSignupPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);

        btnSignup = findViewById(R.id.btnSignup);
        btnGoToLogin = findViewById(R.id.btnGoToLogin);

        progressBar = findViewById(R.id.progressBarSignup);
    }

    private void setupListeners() {

        btnSignup.setOnClickListener(v -> signupUser());

        btnGoToLogin.setOnClickListener(v -> {

            finish();

            overridePendingTransition(
                    R.anim.slide_in_left,
                    R.anim.slide_out_right
            );
        });
    }

    // =====================================================
    // VALIDATION
    // =====================================================

    private void signupUser() {

        if (isSigningUp) return;

        String name = getText(etName).trim();
        String email = getText(etEmail).trim();

        // Ne pas supprimer les espaces du mot de passe.
        String password = getText(etPassword);
        String confirm = getText(etConfirmPassword);

        clearErrors();

        if (TextUtils.isEmpty(name)) {

            showError(tilName, "Nom complet requis", etName);
            return;
        }

        if (name.length() < 2) {

            showError(tilName, "Le nom doit contenir au moins 2 caractères", etName);
            return;
        }

        if (TextUtils.isEmpty(email)) {

            showError(tilEmail, "Adresse e-mail requise", etEmail);
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            showError(tilEmail, "Adresse e-mail invalide", etEmail);
            return;
        }

        if (TextUtils.isEmpty(password)) {

            showError(tilPassword, "Mot de passe requis", etPassword);
            return;
        }

        if (password.length() < 6) {

            showError(tilPassword, "Minimum 6 caractères", etPassword);
            return;
        }

        if (TextUtils.isEmpty(confirm)) {

            showError(
                    tilConfirmPassword,
                    "Veuillez confirmer votre mot de passe",
                    etConfirmPassword
            );
            return;
        }

        if (!password.equals(confirm)) {

            showError(
                    tilConfirmPassword,
                    "Les mots de passe ne correspondent pas",
                    etConfirmPassword
            );
            return;
        }

        createFirebaseAccount(name, email, password);
    }

    private String getText(TextInputEditText editText) {

        return editText.getText() != null
                ? editText.getText().toString()
                : "";
    }

    private void clearErrors() {

        tilName.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
        tilConfirmPassword.setError(null);
    }

    private void showError(
            TextInputLayout layout,
            String message,
            View field
    ) {

        layout.setError(message);

        Animation shake = AnimationUtils.loadAnimation(
                this,
                R.anim.shake
        );

        field.startAnimation(shake);
        field.requestFocus();
    }

    // =====================================================
    // FIREBASE AUTHENTICATION
    // =====================================================

    private void createFirebaseAccount(
            String name,
            String email,
            String password
    ) {

        setLoading(true);

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {

                    if (!task.isSuccessful()) {

                        setLoading(false);

                        String message = task.getException() != null
                                ? task.getException().getMessage()
                                : "Erreur inconnue";

                        Toast.makeText(
                                this,
                                "Échec de l'inscription : " + message,
                                Toast.LENGTH_LONG
                        ).show();

                        return;
                    }

                    FirebaseUser user = mAuth.getCurrentUser();

                    if (user == null) {

                        setLoading(false);

                        Toast.makeText(
                                this,
                                "Utilisateur Firebase introuvable",
                                Toast.LENGTH_LONG
                        ).show();

                        return;
                    }

                    updateFirebaseProfile(user, name, email);
                });
    }

    // =====================================================
    // FIREBASE USER PROFILE
    // =====================================================

    private void updateFirebaseProfile(
            FirebaseUser user,
            String name,
            String email
    ) {

        UserProfileChangeRequest profileChange =
                new UserProfileChangeRequest.Builder()
                        .setDisplayName(name)
                        .build();

        user.updateProfile(profileChange)
                .addOnCompleteListener(this, task -> {

                    if (!task.isSuccessful()) {

                        rollbackAccount(
                                user,
                                "Impossible de mettre à jour le profil Firebase"
                        );

                        return;
                    }

                    saveUserProfile(user, email, name);
                });
    }

    // =====================================================
    // FIRESTORE USER DOCUMENT
    // =====================================================

    private void saveUserProfile(
            FirebaseUser user,
            String email,
            String name
    ) {

        String uid = user.getUid();

        Map<String, Object> profile = new HashMap<>();

        profile.put("uid", uid);
        profile.put("email", email);
        profile.put("displayName", name);

        profile.put("role", "resident");

        profile.put("points", 0);
        profile.put("badges", new ArrayList<String>());

        profile.put("createdAt", FieldValue.serverTimestamp());

        db.collection("users")
                .document(uid)
                .set(profile)
                .addOnSuccessListener(unused -> {

                    setLoading(false);

                    Toast.makeText(
                            this,
                            "Compte créé avec succès ! 🌱",
                            Toast.LENGTH_LONG
                    ).show();

                    // Déconnexion pour obliger l'utilisateur
                    // à se connecter depuis LoginActivity.
                    mAuth.signOut();

                    Intent intent = new Intent(
                            SignupActivity.this,
                            LoginActivity.class
                    );

                    intent.addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK |
                                    Intent.FLAG_ACTIVITY_CLEAR_TASK
                    );

                    startActivity(intent);

                    overridePendingTransition(
                            R.anim.slide_in_left,
                            R.anim.slide_out_right
                    );

                    finish();
                })
                .addOnFailureListener(e -> {

                    rollbackAccount(
                            user,
                            "Erreur lors de la création du profil : "
                                    + e.getMessage()
                    );
                });
    }

    // =====================================================
    // ROLLBACK IF FIRESTORE PROFILE CREATION FAILS
    // =====================================================

    private void rollbackAccount(
            FirebaseUser user,
            String message
    ) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();

        // Le compte vient d'être créé : on tente de supprimer
        // l'utilisateur Auth pour éviter un compte incomplet.
        user.delete().addOnCompleteListener(this, task -> {

            mAuth.signOut();

            setLoading(false);

            if (!task.isSuccessful()) {

                Toast.makeText(
                        this,
                        "Le compte Auth existe encore. "
                                + "Vérifiez votre connexion et contactez "
                                + "l'administrateur si nécessaire.",
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    // =====================================================
    // LOADING
    // =====================================================

    private void setLoading(boolean loading) {

        isSigningUp = loading;

        progressBar.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        btnSignup.setEnabled(!loading);
        btnGoToLogin.setEnabled(!loading);

        etName.setEnabled(!loading);
        etEmail.setEnabled(!loading);
        etPassword.setEnabled(!loading);
        etConfirmPassword.setEnabled(!loading);

        btnSignup.setAlpha(loading ? 0.65f : 1f);
    }

    // =====================================================
    // ENTRANCE ANIMATIONS
    // =====================================================

    private void playEntranceAnimations() {

        View header = findViewById(R.id.headerSignup);
        View card = findViewById(R.id.cardSignup);
        View logo = findViewById(R.id.ivLogoSignup);

        Animation logoAnimation = AnimationUtils.loadAnimation(
                this,
                R.anim.scale_in
        );

        logo.startAnimation(logoAnimation);

        Animation headerAnimation = AnimationUtils.loadAnimation(
                this,
                R.anim.slide_up_fade
        );

        headerAnimation.setStartOffset(100);
        header.startAnimation(headerAnimation);

        Animation cardAnimation = AnimationUtils.loadAnimation(
                this,
                R.anim.slide_up_fade
        );

        cardAnimation.setStartOffset(250);
        card.startAnimation(cardAnimation);
    }
}
