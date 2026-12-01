package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import tn.isims.tp.ecotrack.adapters.RecentReportAdapter;
import tn.isims.tp.ecotrack.models.Report;
import tn.isims.tp.ecotrack.models.User;
import tn.isims.tp.ecotrack.utils.AnimationUtils;
import tn.isims.tp.ecotrack.utils.LanguageDialog;
import tn.isims.tp.ecotrack.utils.SessionGuard;

/**
 * Tableau de bord du résident.
 * - Barre du bas : Carte recyclage · Signalement · Défi
 * - Menu latéral : Accueil · Profil · Langue · Se déconnecter
 * - Les 3 derniers signalements DU résident + « Voir plus »
 * - Points / actions du mois / objectif de la semaine mis à jour en temps réel
 */
public class DashboardActivity extends AppCompatActivity {

    /** Nombre de signalements affichés sur l'accueil. */
    private static final int RECENT_LIMIT = 3;
    /** Objectif hebdomadaire : nombre d'actions (signalements + actions de défi). */
    private static final int WEEKLY_GOAL_ACTIONS = 5;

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
    private MaterialButton btnSeeAllReports;
    private RecentReportAdapter adapter;
    private final List<Report> recentReports = new ArrayList<>();

    private MaterialCardView cardImpact;
    private View header;
    private LinearLayout actionsRow;

    // Écoutes temps réel (actives seulement quand l'écran est visible)
    private ListenerRegistration userListener;
    private ListenerRegistration reportsListener;
    private ListenerRegistration activitiesListener;

    // Compteurs d'activité
    private int reportsThisMonth = 0, reportsThisWeek = 0;
    private int challengeActionsThisMonth = 0, challengeActionsThisWeek = 0;
    private long lastPoints = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        if (mAuth.getCurrentUser() == null) {
            SessionGuard.goToLogin(this, false);
            return;
        }

        bindViews();
        animateDrawerBubbles();
        animateDrawerBackground();
        setupRecycler();
        setupSwipe();
        setupBottomNav();
        setupDrawer();
        setupBackPressed();
        playEntranceAnimations();
    }

    @Override
    protected void onStart() {
        super.onStart();
        startListening();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Session révoquée (mot de passe changé) → retour à la connexion
        SessionGuard.check(this);
        if (navigationView != null) navigationView.setCheckedItem(R.id.drawer_home);
    }

    @Override
    protected void onStop() {
        stopListening();
        super.onStop();
    }

    // =========================================================
    // VUES
    // =========================================================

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
        btnSeeAllReports = findViewById(R.id.btnSeeAllReports);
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

        // Avatar → profil
        findViewById(R.id.avatarContainer).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        // Menu → drawer
        findViewById(R.id.btnMenu).setOnClickListener(v ->
                drawerLayout.openDrawer(GravityCompat.START));

        // « Voir plus » → tous mes signalements (avec filtres)
        btnSeeAllReports.setOnClickListener(v ->
                startActivity(new Intent(this, MyReportsActivity.class)));
    }

    private void setupDrawer() {
        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED);
        navigationView.setCheckedItem(R.id.drawer_home);

        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            drawerLayout.closeDrawer(GravityCompat.START);

            if (id == R.id.drawer_home) return true;
            if (id == R.id.drawer_profile) {
                startActivity(new Intent(this, ProfileActivity.class));
                return false;
            }
            if (id == R.id.drawer_language) {
                LanguageDialog.show(this);
                return false;
            }
            if (id == R.id.drawer_logout) {
                confirmLogout();
                return false;
            }
            return false;
        });
    }

    /** Barre du bas : aucun onglet « sélectionné » car l'accueil est dans le menu latéral. */
    private void setupBottomNav() {
        BottomNavigationView nav = findViewById(R.id.bottomNav);
        Menu menu = nav.getMenu();
        menu.setGroupCheckable(0, false, true);
        for (int i = 0; i < menu.size(); i++) menu.getItem(i).setCheckable(false);

        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_map) {
                startActivity(new Intent(this, RecyclingMapActivity.class));
            } else if (id == R.id.nav_reports) {
                startActivity(new Intent(this, MyReportsActivity.class));
            } else if (id == R.id.nav_challenges) {
                startActivity(new Intent(this, ChallengesActivity.class));
            }
            return false; // ne garde pas l'onglet sélectionné
        });
    }

    private void setupRecycler() {
        adapter = new RecentReportAdapter(recentReports, r -> {
            Intent i = new Intent(this, ReportDetailActivity.class);
            i.putExtra("reportId", r.id);
            startActivity(i);
        });
        rvRecentReports.setLayoutManager(new LinearLayoutManager(this));
        rvRecentReports.setAdapter(adapter);
    }

    private void setupSwipe() {
        swipeRefresh.setColorSchemeResources(R.color.green_primary);
        swipeRefresh.setOnRefreshListener(() -> {
            // Les données sont déjà synchronisées en temps réel : on relance les écoutes.
            stopListening();
            startListening();
            swipeRefresh.postDelayed(() -> swipeRefresh.setRefreshing(false), 600);
        });
    }

    // =========================================================
    // TEMPS RÉEL
    // =========================================================

    private void startListening() {
        FirebaseUser current = mAuth.getCurrentUser();
        if (current == null) return;
        String uid = current.getUid();

        // 1) Profil (points, nom, photo)
        if (userListener == null) {
            userListener = db.collection("users").document(uid)
                    .addSnapshotListener((doc, error) -> {
                        if (error != null || doc == null) return;
                        if (doc.exists()) {
                            User user = doc.toObject(User.class);
                            if (user != null) {
                                renderUser(user, current.getEmail());
                                renderDrawerHeader(user, current);
                            }
                        } else {
                            tvUserName.setText(current.getEmail() != null
                                    ? current.getEmail().split("@")[0]
                                    : getString(R.string.ecotrack_user));
                        }
                    });
        }

        // 2) Mes signalements (statut mis à jour dès que le modérateur agit)
        if (reportsListener == null) {
            reportsListener = db.collection("reports")
                    .whereEqualTo("userId", uid)
                    .addSnapshotListener((query, error) -> {
                        swipeRefresh.setRefreshing(false);
                        if (error != null || query == null) {
                            if (recentReports.isEmpty()) showEmptyReports(true);
                            return;
                        }
                        List<Report> all = new ArrayList<>();
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            Report r = doc.toObject(Report.class);
                            if (r == null) continue;
                            r.id = doc.getId();
                            Timestamp ts = doc.getTimestamp("createdAt");
                            r.createdAtMillis = ts != null ? ts.toDate().getTime() : 0L;
                            all.add(r);
                        }
                        all.sort((a, b) -> Long.compare(b.createdAtMillis, a.createdAtMillis));
                        onReportsChanged(all);
                    });
        }

        // 3) Actions de défi enregistrées (pour les compteurs du mois / de la semaine)
        if (activitiesListener == null) {
            activitiesListener = db.collection("users").document(uid)
                    .collection("activities")
                    .whereGreaterThanOrEqualTo("createdAt", new Timestamp(startOfMonth().getTime()))
                    .addSnapshotListener((query, error) -> {
                        if (error != null || query == null) return;
                        long weekStart = startOfWeek().getTimeInMillis();
                        int month = 0, week = 0;
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            if (!"CHALLENGE_ACTION".equals(doc.getString("type"))) continue;
                            month++;
                            Timestamp ts = doc.getTimestamp("createdAt");
                            if (ts != null && ts.toDate().getTime() >= weekStart) week++;
                        }
                        challengeActionsThisMonth = month;
                        challengeActionsThisWeek = week;
                        renderActivityCounters();
                    });
        }
    }

    private void stopListening() {
        if (userListener != null) { userListener.remove(); userListener = null; }
        if (reportsListener != null) { reportsListener.remove(); reportsListener = null; }
        if (activitiesListener != null) { activitiesListener.remove(); activitiesListener = null; }
    }

    private void onReportsChanged(List<Report> all) {
        long monthStart = startOfMonth().getTimeInMillis();
        long weekStart = startOfWeek().getTimeInMillis();
        int month = 0, week = 0;
        for (Report r : all) {
            if (r.createdAtMillis >= monthStart) month++;
            if (r.createdAtMillis >= weekStart) week++;
        }
        reportsThisMonth = month;
        reportsThisWeek = week;
        renderActivityCounters();

        recentReports.clear();
        for (int i = 0; i < Math.min(RECENT_LIMIT, all.size()); i++) {
            recentReports.add(all.get(i));
        }
        adapter.notifyDataSetChanged();
        showEmptyReports(all.isEmpty());
        // « Voir plus » seulement s'il y a plus de 3 signalements
        btnSeeAllReports.setVisibility(all.size() > RECENT_LIMIT ? View.VISIBLE : View.GONE);
        btnSeeAllReports.setText(getString(R.string.see_more_count, all.size()));
    }

    private void showEmptyReports(boolean empty) {
        tvEmptyReports.setVisibility(empty ? View.VISIBLE : View.GONE);
        rvRecentReports.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    /** Actions du mois = signalements + actions de défi du mois en cours. */
    private void renderActivityCounters() {
        long monthActions = reportsThisMonth + challengeActionsThisMonth;
        tvTotalActions.setText(String.valueOf(monthActions));

        int weekActions = reportsThisWeek + challengeActionsThisWeek;
        int percent = (int) Math.min(100, (weekActions * 100L) / WEEKLY_GOAL_ACTIONS);
        progressWeekly.setProgressCompat(percent, true);
        tvWeeklyProgressLabel.setText(getString(R.string.weekly_progress_label,
                percent, weekActions, WEEKLY_GOAL_ACTIONS));
    }

    private static Calendar startOfMonth() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    private static Calendar startOfWeek() {
        Calendar c = Calendar.getInstance();
        c.setFirstDayOfWeek(Calendar.MONDAY);
        c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() > System.currentTimeMillis()) c.add(Calendar.WEEK_OF_YEAR, -1);
        return c;
    }

    // =========================================================
    // AFFICHAGE
    // =========================================================

    private void renderUser(User user, String emailFallback) {
        String name = user.displayName != null && !user.displayName.isEmpty()
                ? user.displayName
                : (emailFallback != null ? emailFallback.split("@")[0] : getString(R.string.ecotrack_user));
        tvUserName.setText(name);

        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) tvGreeting.setText(R.string.greeting_morning);
        else if (hour < 18) tvGreeting.setText(R.string.greeting_afternoon);
        else tvGreeting.setText(R.string.greeting_evening);

        // Animation seulement si les points ont changé (évite de recompter à chaque mise à jour)
        if (user.points != lastPoints) {
            long from = lastPoints < 0 ? 0L : lastPoints;
            AnimationUtils.animateCounter(tvTotalPoints, from, user.points, 900);
            AnimationUtils.animateCounter(tvHeaderPoints, from, user.points, 900);
            lastPoints = user.points;
        }

        if (user.photoUrl != null && !user.photoUrl.isEmpty()) {
            ivHeaderAvatar.setImageTintList(null);
            Glide.with(this).load(user.photoUrl).circleCrop().into(ivHeaderAvatar);
        } else {
            ivHeaderAvatar.setImageTintList(android.content.res.ColorStateList.valueOf(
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
                : (authUser.getEmail() != null ? authUser.getEmail().split("@")[0] : getString(R.string.ecotrack_user));
        tvName.setText(name);
        tvEmail.setText(user.email != null ? user.email : authUser.getEmail());

        if (user.photoUrl != null && !user.photoUrl.isEmpty()) {
            ivAvatar.setImageTintList(null);
            Glide.with(this).load(user.photoUrl).circleCrop().into(ivAvatar);
        } else {
            ivAvatar.setImageTintList(android.content.res.ColorStateList.valueOf(
                    getResources().getColor(R.color.green_primary, getTheme())));
            ivAvatar.setImageResource(R.drawable.ic_ecotrack_logo);
        }
    }

    // =========================================================
    // DÉCONNEXION
    // =========================================================

    private void confirmLogout() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_logout, null);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogView)
                .create();

        View btnCancel = dialogView.findViewById(R.id.btnCancelLogout);
        View btnConfirm = dialogView.findViewById(R.id.btnConfirmLogout);

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnConfirm.setOnClickListener(v -> {
            dialog.dismiss();
            stopListening();
            SessionGuard.goToLogin(this, false);
        });

        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    (int) (getResources().getDisplayMetrics().widthPixels * 0.88),
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setDimAmount(0.65f);
        }
    }

    // =========================================================
    // ANIMATIONS (inchangées)
    // =========================================================

    private void animateDrawerBubbles() {
        View bubble1 = findViewById(R.id.drawerBubble1);
        View bubble2 = findViewById(R.id.drawerBubble2);
        if (bubble1 == null || bubble2 == null) return;

        bubble1.animate().translationY(35f).translationX(-15f).setDuration(2500)
                .withEndAction(() -> bubble1.animate().translationY(-10f).translationX(10f)
                        .setDuration(2500).withEndAction(() -> animateBubbleAgain(bubble1)).start())
                .start();

        bubble2.animate().translationY(-30f).translationX(15f).setDuration(3000)
                .withEndAction(() -> bubble2.animate().translationY(10f).translationX(-10f)
                        .setDuration(3000).withEndAction(() -> animateBubbleAgain(bubble2)).start())
                .start();
    }

    private void animateBubbleAgain(View bubble) {
        if (isFinishing() || isDestroyed()) return;
        bubble.animate()
                .translationY(bubble.getId() == R.id.drawerBubble1 ? 35f : -30f)
                .setDuration(2500)
                .withEndAction(this::animateDrawerBubbles)
                .start();
    }

    private void animateDrawerBackground() {
        View drawer = findViewById(R.id.navigationView);
        drawer.setAlpha(0.85f);
        drawer.setTranslationX(-20f);
        drawer.animate().alpha(1f).translationX(0f).setDuration(450)
                .setInterpolator(new DecelerateInterpolator()).start();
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

    private void setupBackPressed() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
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
