package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.GravityCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import tn.isims.tp.ecotrack.adapters.RecentReportAdapter;
import tn.isims.tp.ecotrack.models.Report;
import tn.isims.tp.ecotrack.models.User;
import tn.isims.tp.ecotrack.utils.AnimationUtils;
import tn.isims.tp.ecotrack.utils.LocaleHelper;

public class DashboardActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;

    private TextView tvUserName, tvGreeting, tvHeaderPoints, tvTotalPoints, tvTotalActions,
            tvWeeklyProgressLabel, tvEmptyReports;
    private ImageView ivHeaderAvatar;
    private LinearProgressIndicator progressWeekly;
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView rvRecentReports;
    private RecentReportAdapter adapter;
    private final List<Report> reports = new ArrayList<>();

    private MaterialCardView cardImpact;
    private View header;
    private LinearLayout actionsRow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        animateDrawerBubbles();
        animateDrawerBackground();

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        bindViews();
        setupRecycler();
        setupSwipe();
        setupBottomNav();
        setupDrawer();
        setupBackPressed();
        playEntranceAnimations();
        loadUserData();
        loadRecentReports();
    }

    private void bindViews() {
        drawerLayout = findViewById(R.id.drawerLayout);
        navigationView = findViewById(R.id.navigationView);

        header = findViewById(R.id.header);
        cardImpact = findViewById(R.id.cardImpact);
        tvGreeting = findViewById(R.id.tvGreeting);
        tvUserName = findViewById(R.id.tvUserName);
        tvHeaderPoints = findViewById(R.id.tvHeaderPoints);
        tvTotalPoints = findViewById(R.id.tvTotalPoints);
        tvTotalActions = findViewById(R.id.tvTotalActions);
        tvWeeklyProgressLabel = findViewById(R.id.tvWeeklyProgressLabel);
        progressWeekly = findViewById(R.id.progressWeekly);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        rvRecentReports = findViewById(R.id.rvRecentReports);
        tvEmptyReports = findViewById(R.id.tvEmptyReports);
        ivHeaderAvatar = findViewById(R.id.ivHeaderAvatar);
        actionsRow = findViewById(R.id.actionReport).getParent() instanceof LinearLayout
                ? (LinearLayout) findViewById(R.id.actionReport).getParent()
                : null;

        // Actions rapides
        findViewById(R.id.actionReport).setOnClickListener(v ->
                startActivity(new Intent(this, ReportActivity.class)));
        findViewById(R.id.actionMap).setOnClickListener(v ->
                startActivity(new Intent(this, RecyclingMapActivity.class)));
        findViewById(R.id.actionChallenge).setOnClickListener(v ->
                startActivity(new Intent(this, ChallengesActivity.class)));

        // Clic sur l'avatar → profil
        findViewById(R.id.avatarContainer).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        // Bouton menu → ouvre le drawer
        findViewById(R.id.btnMenu).setOnClickListener(v ->
                drawerLayout.openDrawer(GravityCompat.START));
    }

    private void setupDrawer() {
        // Swipe depuis le bord gauche activé par défaut par DrawerLayout
        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED);

        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            drawerLayout.closeDrawer(GravityCompat.START);

            if (id == R.id.drawer_home) return true;
            if (id == R.id.drawer_reports) {
                startActivity(new Intent(this, MyReportsActivity.class)); return true;
            }
            if (id == R.id.drawer_challenges) {
                startActivity(new Intent(this, ChallengesActivity.class)); return true;
            }
            if (id == R.id.drawer_map) {
                startActivity(new Intent(this, RecyclingMapActivity.class)); return true;
            }
            if (id == R.id.drawer_profile) {
                startActivity(new Intent(this, ProfileActivity.class)); return true;
            }
            if (id == R.id.drawer_logout) {
                confirmLogout(); return true;
            }
            if (id == R.id.drawer_language) {
                showLanguageDialog();
                return true;
            }
            return false;
        });
    }

    private void setupRecycler() {
        adapter = new RecentReportAdapter(reports, r -> {
            Intent i = new Intent(this, ReportDetailActivity.class);
            i.putExtra("reportId", r.id);
            startActivity(i);
        });
        rvRecentReports.setLayoutManager(new LinearLayoutManager(this));
        rvRecentReports.setAdapter(adapter);
    }

    private void setupSwipe() {
        swipeRefresh.setOnRefreshListener(() -> {
            loadUserData();
            loadRecentReports();
        });
    }


    private void showLanguageDialog() {

        String[] languages = {
                "🇫🇷  Français",
                "🇬🇧  English",
                "🇹🇳  العربية"
        };

        String[] languageCodes = {"fr", "en", "ar"};

        String currentLanguage =
                AppCompatDelegate.getApplicationLocales().toLanguageTags();

        if (currentLanguage.isEmpty()) {
            currentLanguage = java.util.Locale.getDefault().getLanguage();
        }

        int selectedIndex = 0;

        for (int i = 0; i < languageCodes.length; i++) {
            if (currentLanguage.startsWith(languageCodes[i])) {
                selectedIndex = i;
                break;
            }
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Choose your language")
                .setSingleChoiceItems(
                        languages,
                        selectedIndex,
                        (dialog, which) -> {

                            String selectedLanguage = languageCodes[which];

                            AppCompatDelegate.setApplicationLocales(
                                    LocaleListCompat.forLanguageTags(selectedLanguage)
                            );

                            dialog.dismiss();
                        }
                )
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void animateDrawerBubbles() {

        View bubble1 = findViewById(R.id.drawerBubble1);
        View bubble2 = findViewById(R.id.drawerBubble2);

        if (bubble1 == null || bubble2 == null) return;

        bubble1.animate()
                .translationY(35f)
                .translationX(-15f)
                .setDuration(2500)
                .withEndAction(() ->
                        bubble1.animate()
                                .translationY(-10f)
                                .translationX(10f)
                                .setDuration(2500)
                                .withEndAction(() -> animateBubbleAgain(bubble1))
                                .start()
                )
                .start();

        bubble2.animate()
                .translationY(-30f)
                .translationX(15f)
                .setDuration(3000)
                .withEndAction(() ->
                        bubble2.animate()
                                .translationY(10f)
                                .translationX(-10f)
                                .setDuration(3000)
                                .withEndAction(() -> animateBubbleAgain(bubble2))
                                .start()
                )
                .start();
    }

    private void animateBubbleAgain(View bubble) {
        bubble.animate()
                .translationY(bubble == findViewById(R.id.drawerBubble1) ? 35f : -30f)
                .setDuration(2500)
                .withEndAction(() -> animateDrawerBubbles())
                .start();
    }

    private void animateDrawerBackground() {

        View drawer = findViewById(R.id.navigationView);

        drawer.setAlpha(0.85f);
        drawer.setTranslationX(-20f);

        drawer.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(450)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }
    private void confirmLogout() {

        View dialogView = getLayoutInflater()
                .inflate(R.layout.dialog_logout, null);

        androidx.appcompat.app.AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setView(dialogView)
                        .create();

        MaterialButton btnCancel =
                dialogView.findViewById(R.id.btnCancelLogout);

        MaterialButton btnConfirm =
                dialogView.findViewById(R.id.btnConfirmLogout);

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnConfirm.setOnClickListener(v -> {

            dialog.dismiss();

            FirebaseAuth.getInstance().signOut();

            Intent intent = new Intent(
                    DashboardActivity.this,
                    LoginActivity.class
            );

            intent.setFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK |
                            Intent.FLAG_ACTIVITY_CLEAR_TASK
            );

            startActivity(intent);
            overridePendingTransition(
                    android.R.anim.fade_in,
                    android.R.anim.fade_out
            );

            finish();
        });

        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(
                            android.graphics.Color.TRANSPARENT
                    )
            );

            dialog.getWindow().setLayout(
                    (int) (getResources().getDisplayMetrics().widthPixels * 0.88),
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT
            );

            dialog.getWindow().addFlags(
                    android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND
            );

            android.view.WindowManager.LayoutParams params =
                    dialog.getWindow().getAttributes();

            params.dimAmount = 0.65f;

            dialog.getWindow().setAttributes(params);
        }
    }


    private void setupBottomNav() {
        BottomNavigationView nav = findViewById(R.id.bottomNav);
        nav.setSelectedItemId(R.id.nav_home);
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) return true;
            if (id == R.id.nav_reports) {
                startActivity(new Intent(this, MyReportsActivity.class)); return true;
            }
            if (id == R.id.nav_challenges) {
                startActivity(new Intent(this, ChallengesActivity.class)); return true;
            }
            if (id == R.id.nav_profile) {
                startActivity(new Intent(this, ProfileActivity.class)); return true;
            }
            return false;
        });
    }

    private void showLogoutDialog() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Déconnexion")
                .setMessage("Voulez-vous vraiment vous déconnecter ?")
                .setPositiveButton("Déconnexion", (dialog, which) -> logout())
                .setNegativeButton("Annuler", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void logout() {
        mAuth.signOut();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void playEntranceAnimations() {
        header.startAnimation(android.view.animation.AnimationUtils
                .loadAnimation(this, R.anim.slide_up_fade));

        android.view.animation.Animation cardAnim = android.view.animation.AnimationUtils
                .loadAnimation(this, R.anim.slide_up_fade);
        cardAnim.setStartOffset(200);
        cardImpact.startAnimation(cardAnim);

        if (actionsRow != null) {
            android.view.animation.Animation actionsAnim = android.view.animation.AnimationUtils
                    .loadAnimation(this, R.anim.slide_up_fade);
            actionsAnim.setStartOffset(400);
            actionsRow.startAnimation(actionsAnim);
        }
    }

    private void loadUserData() {
        FirebaseUser current = mAuth.getCurrentUser();
        if (current == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        db.collection("users").document(current.getUid())
                .get()
                .addOnSuccessListener(doc -> {
                    swipeRefresh.setRefreshing(false);
                    if (doc.exists()) {
                        User user = doc.toObject(User.class);
                        if (user != null) {
                            renderUser(user, current.getEmail());
                            renderDrawerHeader(user, current);
                        }
                    } else {
                        tvUserName.setText(current.getEmail() != null ? current.getEmail() : "Utilisateur");
                    }
                })
                .addOnFailureListener(e ->
                        swipeRefresh.setRefreshing(false));
    }

    private void renderUser(User user, String emailFallback) {
        String name = user.displayName != null && !user.displayName.isEmpty()
                ? user.displayName
                : (emailFallback != null ? emailFallback.split("@")[0] : "Utilisateur");
        tvUserName.setText(name);

        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greet;
        if (hour < 12) greet = getString(R.string.greeting_morning);
        else if (hour < 18) greet = getString(R.string.greeting_afternoon);
        else greet = getString(R.string.greeting_evening);
        tvGreeting.setText(greet);

        AnimationUtils.animateCounter(tvTotalPoints, 0L, user.points, 1000);
        AnimationUtils.animateCounter(tvHeaderPoints, 0L, user.points, 1000);
        AnimationUtils.animateCounter(tvTotalActions, 0L, user.monthlyActions, 1000);

        final int WEEKLY_GOAL = 250;
        int progress = (int) Math.min(100, (user.points * 100) / WEEKLY_GOAL);
        progressWeekly.setProgressCompat(progress, true);
        tvWeeklyProgressLabel.setText(
                getString(R.string.weekly_progress_label,
                        progress,
                        user.points,
                        WEEKLY_GOAL)
        );

        // Photo de profil dans le header si dispo
        if (user.photoUrl != null && !user.photoUrl.isEmpty()) {
            ivHeaderAvatar.setImageTintList(null);   // ← retire le tint vert
            Glide.with(this).load(user.photoUrl).circleCrop().into(ivHeaderAvatar);
        } else {
            // Remet le logo + tint vert
            ivHeaderAvatar.setImageTintList(
                    android.content.res.ColorStateList.valueOf(
                            getResources().getColor(R.color.green_primary, getTheme())));
            ivHeaderAvatar.setImageResource(R.drawable.ic_ecotrack_logo);
        }
    }

    private void renderDrawerHeader(User user, FirebaseUser authUser) {
        View headerView = navigationView.getHeaderView(0);
        if (headerView == null) return;

        TextView tvName = headerView.findViewById(R.id.tvDrawerName);
        TextView tvEmail = headerView.findViewById(R.id.tvDrawerEmail);
        ImageView ivAvatar = headerView.findViewById(R.id.ivDrawerAvatar);

        String name = user.displayName != null && !user.displayName.isEmpty()
                ? user.displayName
                : (authUser.getEmail() != null ? authUser.getEmail().split("@")[0] : "Utilisateur");
        tvName.setText(name);
        tvEmail.setText(user.email != null ? user.email : authUser.getEmail());

        if (user.photoUrl != null && !user.photoUrl.isEmpty()) {
            ivAvatar.setImageTintList(null);
            Glide.with(this).load(user.photoUrl).circleCrop().into(ivAvatar);
        } else {
            ivAvatar.setImageTintList(
                    android.content.res.ColorStateList.valueOf(
                            getResources().getColor(R.color.green_primary, getTheme())));
            ivAvatar.setImageResource(R.drawable.ic_ecotrack_logo);
        }
    }

    private void loadRecentReports() {
        db.collection("reports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(5)
                .get()
                .addOnSuccessListener(query -> {
                    swipeRefresh.setRefreshing(false);
                    reports.clear();
                    for (QueryDocumentSnapshot doc : query) {
                        Report r = doc.toObject(Report.class);
                        r.id = doc.getId();
                        if (r.createdAt != null) {
                            r.createdAtMillis = r.createdAt.toDate().getTime();
                        }
                        reports.add(r);
                    }
                    adapter.notifyDataSetChanged();
                    tvEmptyReports.setVisibility(reports.isEmpty() ? View.VISIBLE : View.GONE);
                    rvRecentReports.setVisibility(reports.isEmpty() ? View.GONE : View.VISIBLE);
                })
                .addOnFailureListener(e -> {
                    swipeRefresh.setRefreshing(false);
                    tvEmptyReports.setVisibility(View.VISIBLE);
                });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Rafraîchir les données au retour
        loadUserData();
    }

    private void setupBackPressed() {
        getOnBackPressedDispatcher().addCallback(this,
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                            drawerLayout.closeDrawer(GravityCompat.START);
                        } else {
                            setEnabled(false);
                            getOnBackPressedDispatcher().onBackPressed();
                        }
                    }
                });
    }
}