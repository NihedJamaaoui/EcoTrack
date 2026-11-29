
package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class SplashActivity extends AppCompatActivity {

    private static final String TAG = "ROLE_DEBUG";
    private static final long SPLASH_DELAY = 2400;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private ImageView ivLogo;
    private TextView tvAppName;
    private TextView tvTagline;

    private boolean navigationStarted = false;

    private final Runnable startupRunnable = this::checkUserSession;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        bindViews();
        playEntranceAnimations();

        handler.postDelayed(startupRunnable, SPLASH_DELAY);
    }

    // =====================================================
    // INITIALIZATION
    // =====================================================

    private void bindViews() {

        FrameLayout logoContainer = findViewById(R.id.logoContainer);

        ivLogo = findViewById(R.id.ivLogo);
        tvAppName = findViewById(R.id.tvAppName);
        tvTagline = findViewById(R.id.tvTagline);
    }

    // =====================================================
    // ANIMATIONS
    // =====================================================

    private void playEntranceAnimations() {

        View logoContainer = findViewById(R.id.logoContainer);

        Animation logoAnimation = AnimationUtils.loadAnimation(
                this,
                R.anim.scale_in
        );

        logoContainer.startAnimation(logoAnimation);

        Animation titleAnimation = AnimationUtils.loadAnimation(
                this,
                R.anim.slide_up_fade
        );

        titleAnimation.setStartOffset(350);
        tvAppName.startAnimation(titleAnimation);

        Animation taglineAnimation = AnimationUtils.loadAnimation(
                this,
                R.anim.slide_up_fade
        );

        taglineAnimation.setStartOffset(600);
        tvTagline.startAnimation(taglineAnimation);

        // Rotation douce du logo
        ivLogo.animate()
                .rotationBy(360f)
                .setDuration(2000)
                .start();

        // Pulse du slogan
        tvTagline.postDelayed(() -> {

            if (!isFinishing() && !isDestroyed()) {

                Animation pulseAnimation = AnimationUtils.loadAnimation(
                        this,
                        R.anim.pulse
                );

                tvTagline.startAnimation(pulseAnimation);
            }

        }, 1200);
    }

    // =====================================================
    // CHECK AUTHENTICATION
    // =====================================================

    private void checkUserSession() {

        if (isFinishing() || isDestroyed() || navigationStarted) {
            return;
        }

        FirebaseUser currentUser = FirebaseAuth
                .getInstance()
                .getCurrentUser();

        if (currentUser == null) {

            Log.d(TAG, "Splash: no authenticated user");

            openLogin(null, false);
            return;
        }

        String uid = currentUser.getUid();

        Log.d(TAG, "Splash: authenticated UID = " + uid);

        loadUserRole(uid);
    }

    // =====================================================
    // LOAD FIRESTORE ROLE
    // =====================================================

    private void loadUserRole(String uid) {

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {

                    if (isFinishing() || isDestroyed() || navigationStarted) {
                        return;
                    }

                    if (!document.exists()) {

                        Log.e(TAG, "Splash: user profile does not exist");

                        openLogin(
                                "Profil utilisateur introuvable. Veuillez vous reconnecter.",
                                true
                        );

                        return;
                    }

                    String role = document.getString("role");

                    Log.d(TAG, "Splash: Firestore data = " + document.getData());
                    Log.d(TAG, "Splash: role = " + role);

                    if ("moderator".equalsIgnoreCase(role)) {

                        openDashboard(ModeratorDashboardActivity.class);

                    } else if ("resident".equalsIgnoreCase(role)) {

                        openDashboard(DashboardActivity.class);

                    } else {

                        Log.e(TAG, "Splash: unknown role = " + role);

                        openLogin(
                                "Rôle utilisateur invalide. Contactez l'administrateur.",
                                true
                        );
                    }
                })
                .addOnFailureListener(error -> {

                    if (isFinishing() || isDestroyed() || navigationStarted) {
                        return;
                    }

                    Log.e(TAG, "Splash: Firestore error", error);

                    openLogin(
                            "Impossible de charger votre profil. Veuillez réessayer.",
                            true
                    );
                });
    }

    // =====================================================
    // NAVIGATION
    // =====================================================

    private void openDashboard(Class<?> destination) {

        if (navigationStarted || isFinishing() || isDestroyed()) {
            return;
        }

        navigationStarted = true;

        Log.d(TAG, "Splash: opening " + destination.getSimpleName());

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

    private void openLogin(String message, boolean signOut) {

        if (navigationStarted || isFinishing() || isDestroyed()) {
            return;
        }

        navigationStarted = true;

        if (signOut) {
            FirebaseAuth.getInstance().signOut();
        }

        Intent intent = new Intent(this, LoginActivity.class);

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        overridePendingTransition(
                R.anim.slide_in_right,
                R.anim.slide_out_left
        );

        if (message != null) {

            Toast.makeText(
                    this,
                    message,
                    Toast.LENGTH_LONG
            ).show();
        }

        finish();
    }

    // =====================================================
    // LIFECYCLE
    // =====================================================

    @Override
    protected void onDestroy() {

        handler.removeCallbacks(startupRunnable);

        if (ivLogo != null) {
            ivLogo.animate().cancel();
        }

        super.onDestroy();
    }
}
