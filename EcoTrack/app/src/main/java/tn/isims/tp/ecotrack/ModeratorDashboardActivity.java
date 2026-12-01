package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.DateFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import tn.isims.tp.ecotrack.adapters.ReportRowAdapter;
import tn.isims.tp.ecotrack.models.Report;
import tn.isims.tp.ecotrack.moderator.ModeratorReportDetailActivity;
import tn.isims.tp.ecotrack.moderator.ModeratorReportsActivity;
import tn.isims.tp.ecotrack.moderator.ReportLocationMapActivity;
import tn.isims.tp.ecotrack.utils.EdgeToEdge;
import tn.isims.tp.ecotrack.utils.LanguageDialog;
import tn.isims.tp.ecotrack.utils.ModeratorNav;
import tn.isims.tp.ecotrack.utils.SessionGuard;
import tn.isims.tp.ecotrack.utils.StatusUtils;

/**
 * Tableau de bord du modérateur (temps réel) — l'essentiel :
 *  - vue d'ensemble (total, aujourd'hui, taux de résolution)
 *  - signalements à traiter
 *  - compteurs par statut (cliquables → liste filtrée)
 *  - 3 derniers signalements
 *  - communauté EcoTrack (calculée à partir des signalements, défis et points)
 *  - carte des signalements
 */
public class ModeratorDashboardActivity extends AppCompatActivity {

    private static final int RECENT_LIMIT = 3;

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private BottomNavigationView bottomNavigation;
    private SwipeRefreshLayout swipe;

    private TextView tvGreeting, tvDate, tvTotal, tvToday, tvResolutionRate;
    private TextView tvPriorityTitle, tvPriorityDescription, tvRefusedCount, tvGeoSubtitle;
    private TextView tvCommunityResidents, tvCommunityActive, tvCommunityPoints, tvCommunitySubtitle, tvTopContributor;
    private LinearProgressIndicator progressCommunity;
    private View btnPriorityAction, priorityIconBg;
    private ImageView ivPriorityIcon, ivModeratorAvatar;
    private LinearLayout recentContainer;
    private View statNew, statReview, statProgress, statResolved;

    private ListenerRegistration reportsListener, usersListener, entriesListener, profileListener;

    // Données pour la communauté
    private final List<DocumentSnapshot> reportDocs = new ArrayList<>();
    private final List<DocumentSnapshot> userDocs = new ArrayList<>();
    private final List<DocumentSnapshot> entryDocs = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_moderator_dashboard);

        bindViews();
        EdgeToEdge.apply(this, findViewById(R.id.modHeader), null);
        setupStatusCards();
        setupActions();
        setupDrawer();

        tvDate.setText(capitalize(DateFormat.getDateInstance(DateFormat.FULL,
                getResources().getConfiguration().getLocales().get(0)).format(new Date())));
    }

    @Override
    protected void onStart() {
        super.onStart();
        startListening();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ModeratorNav.reselect(bottomNavigation, R.id.nav_dashboard);
        navigationView.setCheckedItem(R.id.drawer_home);
        SessionGuard.check(this);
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
        drawerLayout = findViewById(R.id.moderatorDrawerLayout);
        navigationView = findViewById(R.id.moderatorNavigationView);
        bottomNavigation = findViewById(R.id.moderatorBottomNavigation);
        swipe = findViewById(R.id.dashboardSwipeRefresh);
        tvGreeting = findViewById(R.id.tvDashboardGreeting);
        tvDate = findViewById(R.id.tvDashboardDate);
        tvTotal = findViewById(R.id.tvTotalReports);
        tvToday = findViewById(R.id.tvTodayReports);
        tvResolutionRate = findViewById(R.id.tvResolutionRate);
        tvPriorityTitle = findViewById(R.id.tvPriorityTitle);
        tvPriorityDescription = findViewById(R.id.tvPriorityDescription);
        btnPriorityAction = findViewById(R.id.btnPriorityAction);
        priorityIconBg = findViewById(R.id.priorityIconBg);
        ivPriorityIcon = findViewById(R.id.ivPriorityIcon);
        tvRefusedCount = findViewById(R.id.tvRefusedCount);
        tvGeoSubtitle = findViewById(R.id.tvGeoSubtitle);
        recentContainer = findViewById(R.id.recentReportsContainer);
        tvCommunityResidents = findViewById(R.id.tvCommunityResidents);
        tvCommunityActive = findViewById(R.id.tvCommunityActive);
        tvCommunityPoints = findViewById(R.id.tvCommunityPoints);
        tvCommunitySubtitle = findViewById(R.id.tvCommunitySubtitle);
        tvTopContributor = findViewById(R.id.tvTopContributor);
        progressCommunity = findViewById(R.id.progressCommunity);
        ivModeratorAvatar = findViewById(R.id.ivModeratorAvatar);
        statNew = findViewById(R.id.statNew);
        statReview = findViewById(R.id.statReview);
        statProgress = findViewById(R.id.statProgress);
        statResolved = findViewById(R.id.statResolved);
    }

    private void setupStatusCards() {
        bindStatCard(statNew, StatusUtils.SOUMIS, R.string.mod_stat_new_label);
        bindStatCard(statReview, StatusUtils.EN_EXAMEN, R.string.st_en_examen);
        bindStatCard(statProgress, StatusUtils.EN_COURS, R.string.st_en_cours);
        bindStatCard(statResolved, StatusUtils.RESOLU, R.string.mod_stat_resolved_label);
    }

    private void bindStatCard(View card, String status, int label) {
        ((TextView) card.findViewById(R.id.tvStatLabel)).setText(label);
        View dot = card.findViewById(R.id.statDot);
        dot.setBackgroundResource(R.drawable.bg_status_soumis);
        dot.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, StatusUtils.colorRes(status))));
        card.setOnClickListener(v -> openReports(status));
    }

    private void setupActions() {
        findViewById(R.id.btnModeratorMenu).setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));
        findViewById(R.id.btnModeratorProfile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
        findViewById(R.id.btnSeeAllReports).setOnClickListener(v -> openReports(null));
        btnPriorityAction.setOnClickListener(v -> openReports(StatusUtils.SOUMIS));
        findViewById(R.id.cardGeoSummary).setOnClickListener(v -> {
            Intent intent = new Intent(this, ReportLocationMapActivity.class);
            intent.putExtra("targetReportId", "");
            startActivity(intent);
        });

        swipe.setColorSchemeResources(R.color.green_primary);
        swipe.setOnRefreshListener(() -> {
            stopListening();
            startListening();
            swipe.postDelayed(() -> swipe.setRefreshing(false), 700);
        });

        ModeratorNav.setup(this, bottomNavigation, R.id.nav_dashboard);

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

    private void setupDrawer() {
        navigationView.setCheckedItem(R.id.drawer_home);
        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            drawerLayout.closeDrawer(GravityCompat.START);
            if (id == R.id.drawer_home) return true;
            if (id == R.id.drawer_profile) startActivity(new Intent(this, ProfileActivity.class));
            else if (id == R.id.drawer_language) LanguageDialog.show(this);
            else if (id == R.id.drawer_logout) confirmLogout();
            return false;
        });
    }

    private void openReports(String status) {
        Intent intent = new Intent(this, ModeratorReportsActivity.class);
        if (status != null) intent.putExtra("status", status);
        startActivity(intent);
    }

    // =========================================================
    // TEMPS RÉEL
    // =========================================================

    private void startListening() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        if (reportsListener == null) {
            reportsListener = db.collection("reports").addSnapshotListener((snap, e) -> {
                if (e != null || snap == null) return;
                reportDocs.clear();
                reportDocs.addAll(snap.getDocuments());
                renderReports();
                renderCommunity();
            });
        }
        if (usersListener == null) {
            usersListener = db.collection("users").addSnapshotListener((snap, e) -> {
                if (e != null || snap == null) return;
                userDocs.clear();
                userDocs.addAll(snap.getDocuments());
                renderCommunity();
            });
        }
        if (entriesListener == null) {
            entriesListener = db.collection("challengeEntries").addSnapshotListener((snap, e) -> {
                if (e != null || snap == null) return;
                entryDocs.clear();
                entryDocs.addAll(snap.getDocuments());
                renderCommunity();
            });
        }
        if (profileListener == null) {
            profileListener = db.collection("users").document(user.getUid()).addSnapshotListener((doc, e) -> {
                if (e != null || doc == null || !doc.exists()) return;
                renderProfile(doc, user);
            });
        }
    }

    /** Toujours appelé AVANT la déconnexion : évite les erreurs « permission refusée » sur l'écran de connexion. */
    private void stopListening() {
        if (reportsListener != null) { reportsListener.remove(); reportsListener = null; }
        if (usersListener != null) { usersListener.remove(); usersListener = null; }
        if (entriesListener != null) { entriesListener.remove(); entriesListener = null; }
        if (profileListener != null) { profileListener.remove(); profileListener = null; }
    }

    // =========================================================
    // SIGNALEMENTS
    // =========================================================

    private void renderReports() {
        int total = reportDocs.size(), submitted = 0, review = 0, progress = 0, resolved = 0, refused = 0;
        int today = 0, located = 0;
        long startOfDay = startOfDay().getTimeInMillis();
        List<Report> all = new ArrayList<>();

        for (DocumentSnapshot d : reportDocs) {
            String status = StatusUtils.normalize(d.getString("status"));
            switch (status) {
                case StatusUtils.EN_EXAMEN: review++; break;
                case StatusUtils.EN_COURS: progress++; break;
                case StatusUtils.RESOLU: resolved++; break;
                case StatusUtils.REFUSE: refused++; break;
                default: submitted++; break;
            }
            Timestamp ts = d.getTimestamp("createdAt");
            long created = ts != null ? ts.toDate().getTime() : 0L;
            if (created >= startOfDay) today++;
            if (d.getGeoPoint("location") != null) located++;

            Report r = d.toObject(Report.class);
            if (r != null) {
                r.id = d.getId();
                r.createdAtMillis = created;
                all.add(r);
            }
        }

        NumberFormat nf = NumberFormat.getInstance();
        tvTotal.setText(nf.format(total));
        tvToday.setText(nf.format(today));
        int handled = total - refused;
        tvResolutionRate.setText(handled > 0 ? Math.round(resolved * 100f / handled) + "%" : "—");

        setStat(statNew, submitted);
        setStat(statReview, review);
        setStat(statProgress, progress);
        setStat(statResolved, resolved);
        tvRefusedCount.setText(getString(R.string.mod_refused_count, refused));
        tvGeoSubtitle.setText(getString(R.string.mod_map_subtitle, located));

        // Carte « à traiter »
        if (submitted > 0) {
            tvPriorityTitle.setText(getResources().getQuantityString(R.plurals.mod_priority_pending, submitted, submitted));
            tvPriorityDescription.setText(R.string.mod_priority_pending_desc);
            btnPriorityAction.setVisibility(View.VISIBLE);
            priorityIconBg.setBackgroundResource(R.drawable.bg_status_en_examen);
            ivPriorityIcon.setImageResource(R.drawable.ic_report);
            ivPriorityIcon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.status_review)));
        } else {
            tvPriorityTitle.setText(R.string.mod_priority_none);
            tvPriorityDescription.setText(getString(R.string.mod_priority_none_desc, review + progress));
            btnPriorityAction.setVisibility(View.GONE);
            priorityIconBg.setBackgroundResource(R.drawable.bg_status_resolu);
            ivPriorityIcon.setImageResource(R.drawable.ic_check_circle);
            ivPriorityIcon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.status_resolved)));
        }

        // 3 derniers signalements
        all.sort((a, b) -> Long.compare(b.createdAtMillis, a.createdAtMillis));
        recentContainer.removeAllViews();
        if (all.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.mod_no_reports_yet);
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            empty.setPadding(8, 16, 8, 16);
            recentContainer.addView(empty);
        }
        for (int i = 0; i < Math.min(RECENT_LIMIT, all.size()); i++) {
            Report r = all.get(i);
            View row = getLayoutInflater().inflate(R.layout.item_mod_report, recentContainer, false);
            ReportRowAdapter.bind(row, r, true);
            row.setOnClickListener(v -> {
                Intent intent = new Intent(this, ModeratorReportDetailActivity.class);
                intent.putExtra("reportId", r.id);
                startActivity(intent);
            });
            recentContainer.addView(row);
        }
    }

    private void setStat(View card, int value) {
        ((TextView) card.findViewById(R.id.tvStatValue)).setText(NumberFormat.getInstance().format(value));
    }

    // =========================================================
    // COMMUNAUTÉ (calculée, plus de dépendance au champ monthlyActions)
    // =========================================================

    private void renderCommunity() {
        long monthStart = startOfMonth().getTimeInMillis();

        // Résidents (rôle « resident » ou absent)
        Map<String, String> residentNames = new HashMap<>();
        long totalPoints = 0;
        String topName = null;
        long topPoints = -1;
        for (DocumentSnapshot u : userDocs) {
            String role = u.getString("role");
            if (role != null && role.equalsIgnoreCase("moderator")) continue;
            String name = u.getString("displayName");
            if (name == null || name.trim().isEmpty()) {
                String email = u.getString("email");
                name = email != null ? email.split("@")[0] : getString(R.string.mod_reporter_default);
            }
            residentNames.put(u.getId(), name);
            Long p = u.getLong("points");
            long points = p != null ? p : 0;
            totalPoints += points;
            if (points > topPoints) { topPoints = points; topName = name; }
        }

        // Actifs ce mois : au moins un signalement OU une action de défi ce mois-ci
        Set<String> active = new HashSet<>();
        for (DocumentSnapshot d : reportDocs) {
            Timestamp ts = d.getTimestamp("createdAt");
            String uid = d.getString("userId");
            if (uid != null && ts != null && ts.toDate().getTime() >= monthStart) active.add(uid);
        }
        for (DocumentSnapshot e : entryDocs) {
            Timestamp ts = e.getTimestamp("lastActionAt");
            String uid = e.getString("userId");
            if (uid != null && ts != null && ts.toDate().getTime() >= monthStart) active.add(uid);
        }
        active.retainAll(residentNames.keySet());

        int residents = residentNames.size();
        NumberFormat nf = NumberFormat.getInstance();
        tvCommunityResidents.setText(nf.format(residents));
        tvCommunityActive.setText(nf.format(active.size()));
        tvCommunityPoints.setText(nf.format(totalPoints));
        int percent = residents > 0 ? Math.round(active.size() * 100f / residents) : 0;
        progressCommunity.setProgressCompat(percent, true);
        tvCommunitySubtitle.setText(residents == 0
                ? getString(R.string.mod_community_empty)
                : getString(R.string.mod_community_participation, percent, active.size(), residents));

        if (topName != null && topPoints > 0) {
            tvTopContributor.setVisibility(View.VISIBLE);
            tvTopContributor.setText(getString(R.string.mod_top_contributor, topName, topPoints));
        } else {
            tvTopContributor.setVisibility(View.GONE);
        }
    }

    private void renderProfile(DocumentSnapshot doc, FirebaseUser user) {
        String name = doc.getString("displayName");
        if (name == null || name.trim().isEmpty()) {
            name = user.getEmail() != null ? user.getEmail().split("@")[0] : getString(R.string.moderator_default_name);
        }
        tvGreeting.setText(getString(R.string.mod_greeting_name, name.split(" ")[0]));

        String photo = doc.getString("photoUrl");
        View header = navigationView.getHeaderView(0);
        if (header != null) {
            ((TextView) header.findViewById(R.id.tvDrawerName)).setText(name);
            String email = doc.getString("email");
            ((TextView) header.findViewById(R.id.tvDrawerEmail)).setText(email != null ? email : user.getEmail());
            if (photo != null && !photo.isEmpty()) {
                ImageView drawerAvatar = header.findViewById(R.id.ivDrawerAvatar);
                drawerAvatar.setImageTintList(null);
                Glide.with(this).load(photo).circleCrop().into(drawerAvatar);
            }
        }
        if (photo != null && !photo.isEmpty()) {
            ivModeratorAvatar.setPadding(0, 0, 0, 0);
            ivModeratorAvatar.setImageTintList(null);
            Glide.with(this).load(photo).circleCrop().into(ivModeratorAvatar);
        }
    }

    // =========================================================
    // DÉCONNEXION
    // =========================================================

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.se_d_connecter)
                .setMessage(R.string.logout_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.se_d_connecter, (d, w) -> {
                    stopListening();
                    SessionGuard.goToLogin(this, false);
                })
                .show();
    }

    // =========================================================
    // OUTILS
    // =========================================================

    private static Calendar startOfDay() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    private static Calendar startOfMonth() {
        Calendar c = startOfDay();
        c.set(Calendar.DAY_OF_MONTH, 1);
        return c;
    }

    private static String capitalize(String s) {
        return s == null || s.isEmpty() ? "" : s.substring(0, 1).toUpperCase() + s.substring(1);
    }
}
