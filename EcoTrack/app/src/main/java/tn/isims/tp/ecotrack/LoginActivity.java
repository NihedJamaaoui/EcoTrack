
package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.util.Patterns;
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
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

public class LoginActivity extends AppCompatActivity {

    private static final String TAG = "LOGIN_DEBUG";

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private TextInputLayout tilEmail;
    private TextInputLayout tilPassword;

    private TextInputEditText etEmail;
    private TextInputEditText etPassword;

    private MaterialButton btnLogin;
    private MaterialButton btnGoToSignup;

    private TextView tvForgotPassword;
    private ProgressBar progressBar;

    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        bindViews();
        setupListeners();
        playEntranceAnimations();
    }

    // =====================================================
    // INITIALIZATION
    // =====================================================

    private void bindViews() {

        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);

        btnLogin = findViewById(R.id.btnLogin);
        btnGoToSignup = findViewById(R.id.btnGoToSignup);

        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        progressBar = findViewById(R.id.progressBarLogin);
    }

    private void setupListeners() {

        btnLogin.setOnClickListener(v -> loginUser());

        btnGoToSignup.setOnClickListener(v -> goToSignup());

        tvForgotPassword.setOnClickListener(v -> resetPassword());
    }

    // =====================================================
    // LOGIN VALIDATION
    // =====================================================

    private void loginUser() {

        if (isLoading) return;

        String email = getText(etEmail).trim();

        // Ne pas utiliser trim() sur le mot de passe.
        String password = getText(etPassword);

        clearErrors();

        if (TextUtils.isEmpty(email)) {

            showError(
                    tilEmail,
                    getString(R.string.auth_email_required),
                    etEmail
            );

            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            showError(
                    tilEmail,
                    getString(R.string.auth_email_invalid),
                    etEmail
            );

            return;
        }

        if (TextUtils.isEmpty(password)) {

            showError(
                    tilPassword,
                    getString(R.string.auth_password_required),
                    etPassword
            );

            return;
        }

        authenticateUser(email, password);
    }

    private String getText(TextInputEditText editText) {

        return editText.getText() != null
                ? editText.getText().toString()
                : "";
    }

    private void clearErrors() {

        tilEmail.setError(null);
        tilPassword.setError(null);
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

    private void authenticateUser(
            String email,
            String password
    ) {

        setLoading(true);

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {

                    if (!task.isSuccessful()) {

                        setLoading(false);

                        String message = task.getException() != null
                                ? task.getException().getMessage()
                                : getString(R.string.login_error);

                        Log.e(TAG, "Authentication failed", task.getException());

                        Toast.makeText(
                                this,
                                getString(R.string.login_failed_prefix) + message,
                                Toast.LENGTH_LONG
                        ).show();

                        return;
                    }

                    FirebaseUser user = mAuth.getCurrentUser();

                    if (user == null) {

                        setLoading(false);

                        Toast.makeText(
                                this,
                                getString(R.string.auth_user_not_found),
                                Toast.LENGTH_LONG
                        ).show();

                        return;
                    }

                    Log.d(TAG, "Authentication successful: " + user.getUid());

                    // On conserve le chargement pendant la lecture
                    // du document utilisateur dans Firestore.
                    redirectByRole(user.getUid());
                });
    }

    // =====================================================
    // ROLE-BASED REDIRECTION
    // =====================================================

    private void redirectByRole(String uid) {

        setLoading(true);

        Log.d(TAG, "Reading users/" + uid);

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(doc -> {

                    if (!doc.exists()) {

                        handleMissingProfile();

                        return;
                    }

                    String role = doc.getString("role");

                    Log.d(TAG, "Firestore user data: " + doc.getData());
                    Log.d(TAG, "Detected role: " + role);

                    if ("moderator".equalsIgnoreCase(role)) {

                        openDashboard(ModeratorDashboardActivity.class);

                    } else if ("resident".equalsIgnoreCase(role)) {

                        openDashboard(DashboardActivity.class);

                    } else {

                        handleInvalidRole(role);
                    }
                })
                .addOnFailureListener(e -> {

                    Log.e(TAG, "Firestore role loading failed", e);

                    setLoading(false);

                    Toast.makeText(
                            this,
                            getString(R.string.login_profile_fetch_error),
                            Toast.LENGTH_LONG
                    ).show();

                    // On évite de laisser une session ouverte
                    // si les droits et le rôle n'ont pas pu être vérifiés.
                    mAuth.signOut();
                });
    }

    private void openDashboard(Class<?> destination) {

        setLoading(false);

        Intent intent = new Intent(this, destination);

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        overridePendingTransition(
                R.anim.slide_in_right,
                R.anim.slide_out_left
        );

        finish();
    }

    private void handleMissingProfile() {

        Log.e(TAG, "User document does not exist in Firestore");

        setLoading(false);
        mAuth.signOut();

        Toast.makeText(
                this,
                getString(R.string.login_profile_missing),
                Toast.LENGTH_LONG
        ).show();
    }

    private void handleInvalidRole(String role) {

        Log.e(TAG, "Unknown user role: " + role);

        setLoading(false);
        mAuth.signOut();

        Toast.makeText(
                this,
                getString(R.string.auth_invalid_role),
                Toast.LENGTH_LONG
        ).show();
    }

    // =====================================================
    // FORGOT PASSWORD
    // =====================================================

    private void resetPassword() {

        if (isLoading) return;

        String email = getText(etEmail).trim();

        tilEmail.setError(null);

        if (TextUtils.isEmpty(email)) {

            showError(
                    tilEmail,
                    getString(R.string.login_enter_email),
                    etEmail
            );

            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            showError(
                    tilEmail,
                    getString(R.string.auth_email_invalid),
                    etEmail
            );

            return;
        }

        setLoading(true);

        mAuth.sendPasswordResetEmail(email)
                .addOnCompleteListener(this, task -> {

                    setLoading(false);

                    if (task.isSuccessful()) {

                        Toast.makeText(
                                this,
                                getString(R.string.login_reset_sent),
                                Toast.LENGTH_LONG
                        ).show();

                    } else {

                        Log.e(TAG, "Password reset failed", task.getException());

                        Toast.makeText(
                                this,
                                getString(R.string.login_reset_error),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    // =====================================================
    // NAVIGATION
    // =====================================================

    private void goToSignup() {

        if (isLoading) return;

        startActivity(
                new Intent(
                        LoginActivity.this,
                        SignupActivity.class
                )
        );

        overridePendingTransition(
                R.anim.slide_in_right,
                R.anim.slide_out_left
        );
    }

    // =====================================================
    // LOADING
    // =====================================================

    private void setLoading(boolean loading) {

        isLoading = loading;

        progressBar.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        btnLogin.setEnabled(!loading);
        btnGoToSignup.setEnabled(!loading);
        tvForgotPassword.setEnabled(!loading);

        etEmail.setEnabled(!loading);
        etPassword.setEnabled(!loading);

        btnLogin.setAlpha(loading ? 0.65f : 1f);
    }

    // =====================================================
    // ENTRANCE ANIMATIONS
    // =====================================================

    private void playEntranceAnimations() {

        View header = findViewById(R.id.headerContainer);
        View card = findViewById(R.id.cardForm);
        View logo = findViewById(R.id.ivLogoLogin);

        Animation logoAnimation = AnimationUtils.loadAnimation(
                this,
                R.anim.scale_in
        );

        logo.startAnimation(logoAnimation);

        Animation headerAnimation = AnimationUtils.loadAnimation(
                this,
                R.anim.slide_up_fade
        );

        headerAnimation.setStartOffset(150);
        header.startAnimation(headerAnimation);

        Animation cardAnimation = AnimationUtils.loadAnimation(
                this,
                R.anim.slide_up_fade
        );

        cardAnimation.setStartOffset(350);
        card.startAnimation(cardAnimation);
    }
}
