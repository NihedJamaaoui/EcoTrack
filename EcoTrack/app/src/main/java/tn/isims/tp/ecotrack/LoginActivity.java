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
import com.google.firebase.firestore.FirebaseFirestore;

public class LoginActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private TextInputLayout tilEmail, tilPassword;
    private TextInputEditText etEmail, etPassword;
    private TextView btnLogin, btnGoToSignup;
    private ProgressBar progressBar;
    private TextView tvForgotPassword;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        mAuth = FirebaseAuth.getInstance();

        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnGoToSignup = findViewById(R.id.btnGoToSignup);
        progressBar = findViewById(R.id.progressBarLogin);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);

        playEntranceAnimations();
        btnLogin.setOnClickListener(v -> loginUser());
        btnLogin.setOnTouchListener((v, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(100).start();
            } else if (event.getAction() == android.view.MotionEvent.ACTION_UP
                    || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
            }
            return false;
        });
        btnGoToSignup.setOnClickListener(v -> goToSignup());
        btnGoToSignup.setOnTouchListener((v, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(100).start();
            } else if (event.getAction() == android.view.MotionEvent.ACTION_UP
                    || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
            }
            return false;
        });
        tvForgotPassword.setOnClickListener(v -> resetPassword());
    }

    private void loginUser() {
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String password = etPassword.getText() != null ? etPassword.getText().toString().trim() : "";

        tilEmail.setError(null);
        tilPassword.setError(null);

        if (TextUtils.isEmpty(email)) {
            tilEmail.setError("Email requis");
            tilEmail.startAnimation(AnimationUtils.loadAnimation(this, R.anim.shake));
            return;
        }
        if (TextUtils.isEmpty(password)) {
            tilPassword.setError("Mot de passe requis");
            tilPassword.startAnimation(AnimationUtils.loadAnimation(this, R.anim.shake));
            return;
        }

        setLoading(true);

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    setLoading(false);
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            redirectByRole(user.getUid());
                        }
                    } else {
                        String msg = task.getException() != null ? task.getException().getMessage() : "Erreur";
                        Toast.makeText(LoginActivity.this, "Échec : " + msg, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void redirectByRole(String uid) {
        setLoading(true);
        android.util.Log.d("ROLE_DEBUG", "=== redirectByRole START ===");
        android.util.Log.d("ROLE_DEBUG", "UID connecté : " + uid);

        FirebaseFirestore.getInstance().collection("users").document(uid)
                .get()
                .addOnSuccessListener(doc -> {
                    setLoading(false);
                    android.util.Log.d("ROLE_DEBUG", "Document existe : " + doc.exists());

                    if (doc.exists()) {
                        android.util.Log.d("ROLE_DEBUG", "Données brutes : " + doc.getData());
                        String role = doc.getString("role");
                        String email = doc.getString("email");
                        android.util.Log.d("ROLE_DEBUG", "role = [" + role + "]");
                        android.util.Log.d("ROLE_DEBUG", "email = " + email);
                        android.util.Log.d("ROLE_DEBUG", "isModerator = " + "moderator".equals(role));

                        Intent intent;
                        if ("moderator".equals(role)) {
                            android.util.Log.d("ROLE_DEBUG", "→ Redirection vers MODERATOR dashboard");
                            intent = new Intent(LoginActivity.this, ModeratorDashboardActivity.class);
                        } else {
                            android.util.Log.d("ROLE_DEBUG", "→ Redirection vers RESIDENT dashboard");
                            intent = new Intent(LoginActivity.this, DashboardActivity.class);
                        }
                        startActivity(intent);
                        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
                        finish();
                    } else {
                        android.util.Log.e("ROLE_DEBUG", "❌ Document users/" + uid + " INTROUVABLE !");
                        android.util.Log.e("ROLE_DEBUG", "Vérifie que l'ID du doc Firestore = UID Auth");
                        // Fallback : dashboard résident
                        startActivity(new Intent(LoginActivity.this, DashboardActivity.class));
                        finish();
                    }
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    android.util.Log.e("ROLE_DEBUG", "❌ ERREUR Firestore : " + e.getMessage(), e);
                    Toast.makeText(this, "Erreur : " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }
    private void resetPassword() {
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        if (TextUtils.isEmpty(email)) {
            tilEmail.setError("Entrez votre email pour réinitialiser");
            return;
        }
        mAuth.sendPasswordResetEmail(email)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(LoginActivity.this, "Email de réinitialisation envoyé", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(LoginActivity.this, "Erreur d'envoi", Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void goToSignup() {
        startActivity(new Intent(LoginActivity.this, SignupActivity.class));
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
    }

    private void playEntranceAnimations() {
        View header = findViewById(R.id.headerContainer);
        View card = findViewById(R.id.cardForm);
        View ivLogo = findViewById(R.id.ivLogoLogin);

        ivLogo.startAnimation(AnimationUtils.loadAnimation(this, R.anim.scale_in));

        Animation slideUp = AnimationUtils.loadAnimation(this, R.anim.slide_up_fade);
        slideUp.setStartOffset(150);
        header.startAnimation(slideUp);

        Animation cardAnim = AnimationUtils.loadAnimation(this, R.anim.slide_up_fade);
        cardAnim.setStartOffset(350);
        card.startAnimation(cardAnim);
    }
}