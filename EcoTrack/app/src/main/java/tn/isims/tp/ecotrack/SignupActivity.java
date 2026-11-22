package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ProgressBar;
import android.widget.TextView;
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
    private TextInputLayout tilEmail, tilPassword, tilConfirmPassword;
    private TextInputEditText etEmail, etPassword, etConfirmPassword;
    private TextView btnSignup, btnGoToLogin;
    private ProgressBar progressBar;

    private TextInputLayout tilName;
    private TextInputEditText etName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        tilEmail = findViewById(R.id.tilSignupEmail);
        tilPassword = findViewById(R.id.tilSignupPassword);
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword);
        etEmail = findViewById(R.id.etSignupEmail);
        etPassword = findViewById(R.id.etSignupPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        btnSignup = findViewById(R.id.btnSignup);
        btnGoToLogin = findViewById(R.id.btnGoToLogin);
        progressBar = findViewById(R.id.progressBarSignup);
        tilName = findViewById(R.id.tilSignupName);
        etName = findViewById(R.id.etSignupName);
        playEntranceAnimations();

        btnSignup.setOnClickListener(v -> signupUser());
        btnSignup.setOnTouchListener((v, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(100).start();
            } else if (event.getAction() == android.view.MotionEvent.ACTION_UP
                    || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
            }
            return false;
        });
        btnGoToLogin.setOnClickListener(v -> {
            finish();
            overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
        });
        btnGoToLogin.setOnTouchListener((v, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(100).start();
            } else if (event.getAction() == android.view.MotionEvent.ACTION_UP
                    || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
            }
            return false;
        });
    }

    private void signupUser() {
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String password = etPassword.getText() != null ? etPassword.getText().toString().trim() : "";
        String confirm = etConfirmPassword.getText() != null ? etConfirmPassword.getText().toString().trim() : "";
        String name = etName.getText() != null ? etName.getText().toString().trim() : "";

        tilEmail.setError(null);
        tilPassword.setError(null);
        tilConfirmPassword.setError(null);

        if (TextUtils.isEmpty(name)) {
            tilName.setError("Nom requis");
            tilName.startAnimation(AnimationUtils.loadAnimation(this, R.anim.shake));
            return;
        }
        if (TextUtils.isEmpty(email)) {
            tilEmail.setError("Email requis");
            tilEmail.startAnimation(AnimationUtils.loadAnimation(this, R.anim.shake));
            return;
        }
        if (password.length() < 6) {
            tilPassword.setError("Minimum 6 caractères");
            tilPassword.startAnimation(AnimationUtils.loadAnimation(this, R.anim.shake));
            return;
        }
        if (!password.equals(confirm)) {
            tilConfirmPassword.setError("Les mots de passe ne correspondent pas");
            tilConfirmPassword.startAnimation(AnimationUtils.loadAnimation(this, R.anim.shake));
            return;
        }

        setLoading(true);

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            saveUserProfile(user.getUid(), email, name);
                        } else {
                            setLoading(false);
                            Toast.makeText(this, "Erreur : utilisateur introuvable", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        setLoading(false);
                        String msg = task.getException() != null ? task.getException().getMessage() : "Erreur inconnue";
                        Toast.makeText(SignupActivity.this, "Échec : " + msg, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void saveUserProfile(String uid, String email, String name) {
        Map<String, Object> profile = new HashMap<>();
        profile.put("email", email);
        profile.put("displayName", name);        // ← AJOUT
        profile.put("role", "resident");
        profile.put("points", 0);
        profile.put("badges", new ArrayList<String>());
        profile.put("createdAt", FieldValue.serverTimestamp());

        UserProfileChangeRequest change = new UserProfileChangeRequest.Builder()
                .setDisplayName(name)
                .build();
        mAuth.getCurrentUser().updateProfile(change);

        db.collection("users").document(uid)
                .set(profile)
                .addOnSuccessListener(aVoid -> {
                    setLoading(false);
                    Toast.makeText(this, "Compte créé avec succès !", Toast.LENGTH_LONG).show();
                    // Sign out pour forcer la reconnexion (bonne pratique UX)
                    mAuth.signOut();
                    startActivity(new Intent(SignupActivity.this, LoginActivity.class));
                    overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
                    finish();
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(this, "Profil créé mais Firestore a échoué : " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnSignup.setEnabled(!loading);
    }

    private void playEntranceAnimations() {
        View header = findViewById(R.id.headerSignup);
        View card = findViewById(R.id.cardSignup);
        View logo = findViewById(R.id.ivLogoSignup);

        logo.startAnimation(AnimationUtils.loadAnimation(this, R.anim.scale_in));

        Animation slideUp = AnimationUtils.loadAnimation(this, R.anim.slide_up_fade);
        slideUp.setStartOffset(150);
        header.startAnimation(slideUp);

        Animation cardAnim = AnimationUtils.loadAnimation(this, R.anim.slide_up_fade);
        cardAnim.setStartOffset(350);
        card.startAnimation(cardAnim);
    }
}