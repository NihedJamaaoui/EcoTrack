package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        FrameLayout logoContainer = findViewById(R.id.logoContainer);
        ImageView ivLogo = findViewById(R.id.ivLogo);
        TextView tvAppName = findViewById(R.id.tvAppName);
        TextView tvTagline = findViewById(R.id.tvTagline);

        // Logo scale in
        logoContainer.startAnimation(AnimationUtils.loadAnimation(this, R.anim.scale_in));

        // App name slide up
        Animation slideUp = AnimationUtils.loadAnimation(this, R.anim.slide_up_fade);
        slideUp.setStartOffset(400);
        tvAppName.startAnimation(slideUp);

        // Tagline slide up + pulse continu
        Animation slideUp2 = AnimationUtils.loadAnimation(this, R.anim.slide_up_fade);
        slideUp2.setStartOffset(650);
        tvTagline.startAnimation(slideUp2);
        tvTagline.postDelayed(() ->
                tvTagline.startAnimation(AnimationUtils.loadAnimation(this, R.anim.pulse)), 1200);

        // Légère rotation du logo (micro-interaction)
        ivLogo.animate().rotationBy(360f).setDuration(2000).start();

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();

            if (currentUser == null) {
                android.util.Log.d("ROLE_DEBUG", "Splash : pas d'utilisateur connecté → Login");
                startActivity(new Intent(SplashActivity.this, LoginActivity.class));
                finish();
                return;
            }

            android.util.Log.d("ROLE_DEBUG", "Splash : UID = " + currentUser.getUid());

            FirebaseFirestore.getInstance().collection("users")
                    .document(currentUser.getUid())
                    .get()
                    .addOnCompleteListener(task -> {
                        String role = null;
                        if (task.isSuccessful() && task.getResult() != null && task.getResult().exists()) {
                            role = task.getResult().getString("role");
                            android.util.Log.d("ROLE_DEBUG", "Splash : role = [" + role + "]");
                            android.util.Log.d("ROLE_DEBUG", "Splash : data = " + task.getResult().getData());
                        } else {
                            android.util.Log.e("ROLE_DEBUG", "Splash : doc introuvable ou erreur");
                        }

                        Intent intent = "moderator".equals(role)
                                ? new Intent(SplashActivity.this, ModeratorDashboardActivity.class)
                                : new Intent(SplashActivity.this, DashboardActivity.class);

                        android.util.Log.d("ROLE_DEBUG", "Splash → " + intent.getComponent().getShortClassName());
                        startActivity(intent);
                        finish();
                    });
        }, 2400);

        FirebaseFirestore.getInstance().collection("users").get()
                .addOnSuccessListener(snap -> {
                    android.util.Log.d("ROLE_DEBUG", "=== Tous les users Firestore ===");
                    for (com.google.firebase.firestore.QueryDocumentSnapshot d : snap) {
                        android.util.Log.d("ROLE_DEBUG", "ID = " + d.getId()
                                + " | email = " + d.getString("email")
                                + " | role = " + d.getString("role"));
                    }
                });
    }
}