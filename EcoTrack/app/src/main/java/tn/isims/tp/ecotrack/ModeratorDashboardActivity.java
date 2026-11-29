package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import tn.isims.tp.ecotrack.moderator.ModeratorReportsActivity;
import tn.isims.tp.ecotrack.moderator.ModeratorAnalyticsActivity;
import tn.isims.tp.ecotrack.moderator.ReportLocationMapActivity;

public class ModeratorDashboardActivity extends AppCompatActivity {

    // =========================================================
    // VIEWS
    // =========================================================

    private TextView tvTotalReports;
    private TextView tvTodayReports;

    private TextView tvNewCount;
    private TextView tvReviewCount;
    private TextView tvInProgressCount;
    private TextView tvResolvedCount;

    private TextView tvPriorityTitle;
    private TextView tvPriorityDescription;

    private TextView tvCommunityActive;
    private TextView tvCommunityActions;
    private TextView tvCommunityPoints;
    private TextView tvCommunitySubtitle;

    private TextView tvGeoTitle;
    private TextView tvGeoSubtitle;

    private LinearLayout recentReportsContainer;

    private MaterialButton btnPriorityAction;
    private MaterialButton btnDashboardLogout;

    private MaterialCardView cardAnalyticsShortcut;
    private MaterialCardView cardGeoSummary;

    private SwipeRefreshLayout dashboardSwipeRefresh;
    private BottomNavigationView bottomNavigation;

    // =========================================================
    // FIREBASE
    // =========================================================

    private FirebaseFirestore db;

    private ListenerRegistration reportsListener;
    private ListenerRegistration usersListener;

    // =========================================================
    // REPORT DATA
    // =========================================================

    private final List<DocumentSnapshot> reportsData =
            new ArrayList<>();

    private int totalReports;
    private int submitted;
    private int review;
    private int inProgress;
    private int resolved;
    private int todayReports;
    private int reportsWithLocation;

    // =========================================================
    // COMMUNITY DATA
    // =========================================================

    private int activeResidents;
    private long communityActions;
    private long communityPoints;
    private int totalResidents;


    // =========================================================
    // LIFECYCLE
    // =========================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_moderator_dashboard);

        initializeViews();

        showReportsLoading();
        showCommunityLoading();

        initializeFirebase();

        initializeListeners();

        listenToReports();


        listenToCommunity();
    }
    private void showReportsLoading() {

        tvTotalReports.setText("—");
        tvTodayReports.setText("—");

        tvNewCount.setText("—");
        tvReviewCount.setText("—");
        tvInProgressCount.setText("—");
        tvResolvedCount.setText("—");
    }
    private void showCommunityLoading() {

        tvCommunityActive.setText("—");
        tvCommunityActions.setText("—");
        tvCommunityPoints.setText("—");

        tvCommunitySubtitle.setText(
                "Les indicateurs se mettent à jour automatiquement."
        );
    }

    // =========================================================
    // INITIALIZE VIEWS
    // =========================================================

    private void initializeViews() {

        tvTotalReports =
                findViewById(R.id.tvTotalReports);

        tvTodayReports =
                findViewById(R.id.tvTodayReports);

        tvNewCount =
                findViewById(R.id.tvNewCount);

        tvReviewCount =
                findViewById(R.id.tvReviewCount);

        tvInProgressCount =
                findViewById(R.id.tvInProgressCount);

        tvResolvedCount =
                findViewById(R.id.tvResolvedCount);

        tvPriorityTitle =
                findViewById(R.id.tvPriorityTitle);

        tvPriorityDescription =
                findViewById(R.id.tvPriorityDescription);

        tvCommunityActive =
                findViewById(R.id.tvCommunityActive);

        tvCommunityActions =
                findViewById(R.id.tvCommunityActions);

        tvCommunityPoints =
                findViewById(R.id.tvCommunityPoints);

        tvCommunitySubtitle =
                findViewById(R.id.tvCommunitySubtitle);

        tvGeoTitle =
                findViewById(R.id.tvGeoTitle);

        tvGeoSubtitle =
                findViewById(R.id.tvGeoSubtitle);

        recentReportsContainer =
                findViewById(R.id.recentReportsContainer);

        btnPriorityAction =
                findViewById(R.id.btnPriorityAction);

        btnDashboardLogout =
                findViewById(R.id.btnDashboardLogout);

        cardAnalyticsShortcut =
                findViewById(R.id.cardAnalyticsShortcut);

        cardGeoSummary =
                findViewById(R.id.cardGeoSummary);

        dashboardSwipeRefresh =
                findViewById(R.id.dashboardSwipeRefresh);

        bottomNavigation =
                findViewById(R.id.moderatorBottomNavigation);
    }

    // =========================================================
    // FIREBASE
    // =========================================================

    private void initializeFirebase() {

        db = FirebaseFirestore.getInstance();
    }

    // ===========showReportsLoading==============================================
    // LISTENERS
    // =========================================================

    private void initializeListeners() {

        // Pull-to-refresh
        dashboardSwipeRefresh.setColorSchemeResources(
                R.color.mod_green
        );

        dashboardSwipeRefresh.setOnRefreshListener(
                this::refreshDashboard
        );

        // Logout
        btnDashboardLogout.setOnClickListener(
                v -> confirmLogout()
        );

        // Priority action
        btnPriorityAction.setOnClickListener(
                v -> openReports()
        );

        // Analytics shortcut
        cardAnalyticsShortcut.setOnClickListener(
                v -> openAnalytics()
        );

        // See all
        findViewById(R.id.btnSeeAllReports)
                .setOnClickListener(
                        v -> openReports()
                );

        // Geographic summary
        cardGeoSummary.setOnClickListener(v -> {
            Intent intent = new Intent(
                    ModeratorDashboardActivity.this,
                    ReportLocationMapActivity.class
            );

            // Aucun ID : mode carte globale
            intent.putExtra("targetReportId", "");

            startActivity(intent);
        });

        // Bottom navigation
        bottomNavigation.setSelectedItemId(
                R.id.nav_dashboard
        );

        bottomNavigation.setOnItemSelectedListener(
                item -> {

                    int id = item.getItemId();

                    if (id == R.id.nav_dashboard) {
                        return true;
                    }

                    if (id == R.id.nav_reports) {
                        openReports();
                        return true;
                    }

                    if (id == R.id.nav_analytics) {
                        openAnalytics();
                        return true;
                    }

                    return false;
                }
        );
    }

    // =========================================================
    // REFRESH
    // =========================================================

    private void refreshDashboard() {

        // Les listeners Firestore actualisent déjà les données.
        // On affiche simplement une indication de refresh.
        dashboardSwipeRefresh.setRefreshing(true);

        dashboardSwipeRefresh.postDelayed(
                () -> dashboardSwipeRefresh.setRefreshing(false),
                700
        );
    }

    // =========================================================
    // REPORTS : REAL-TIME LISTENER
    // =========================================================

    private void listenToReports() {

        reportsListener = db.collection("reports")
                .addSnapshotListener(
                        (snapshot, error) -> {

                            if (error != null) {

                                Toast.makeText(
                                        this,
                                        "Erreur de chargement des signalements.",
                                        Toast.LENGTH_SHORT
                                ).show();

                                dashboardSwipeRefresh
                                        .setRefreshing(false);

                                return;
                            }

                            if (snapshot == null) {
                                return;
                            }

                            reportsData.clear();

                            reportsData.addAll(
                                    snapshot.getDocuments()
                            );

                            processReports();

                            dashboardSwipeRefresh
                                    .setRefreshing(false);
                        }
                );
    }

    // =========================================================
    // PROCESS REPORTS
    // =========================================================

    private void processReports() {

        totalReports = reportsData.size();

        submitted = 0;
        review = 0;
        inProgress = 0;
        resolved = 0;
        todayReports = 0;
        reportsWithLocation = 0;

        Calendar today = Calendar.getInstance();

        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);

        Date startOfToday = today.getTime();

        List<DocumentSnapshot> recent =
                new ArrayList<>(reportsData);

        for (DocumentSnapshot document : reportsData) {

            // Status
            String status =
                    document.getString("status");

            if (status == null
                    || status.trim().isEmpty()) {

                status = "SOUMIS";
            }

            switch (status) {

                case "SOUMIS":
                    submitted++;
                    break;

                case "EN_EXAMEN":
                    review++;
                    break;

                case "EN_COURS":
                    inProgress++;
                    break;

                case "RESOLU":
                    resolved++;
                    break;
            }

            // Created today
            Date reportDate =
                    getReportDate(document);

            if (reportDate != null
                    && !reportDate.before(startOfToday)) {

                todayReports++;
            }

            // Geographical information
            Object location =
                    document.get("location");

            if (location instanceof GeoPoint) {
                reportsWithLocation++;
            }
        }

        // Sort newest first
        recent.sort(
                (a, b) -> {

                    Date dateA =
                            getReportDate(a);

                    Date dateB =
                            getReportDate(b);

                    if (dateA == null
                            && dateB == null) {

                        return 0;
                    }

                    if (dateA == null) {
                        return 1;
                    }

                    if (dateB == null) {
                        return -1;
                    }

                    return dateB.compareTo(dateA);
                }
        );

        updateReportDashboard();

        displayRecentReports(recent);

        updateGeographicSummary();
    }

    // =========================================================
    // REPORT DASHBOARD
    // =========================================================

    private void updateReportDashboard() {

        tvTotalReports.setText(
                formatNumber(totalReports)
        );

        tvTodayReports.setText(
                formatNumber(todayReports)
                        + " nouveau(x) aujourd'hui"
        );

        tvNewCount.setText(
                formatNumber(submitted)
        );

        tvReviewCount.setText(
                formatNumber(review)
        );

        tvInProgressCount.setText(
                formatNumber(inProgress)
        );

        tvResolvedCount.setText(
                formatNumber(resolved)
        );

        updatePriority();
    }

    // =========================================================
    // PRIORITY
    // =========================================================

    private void updatePriority() {

        if (submitted > 0) {

            tvPriorityTitle.setText(
                    submitted
                            + " nouveau(x) signalement(s)"
            );

            tvPriorityDescription.setText(
                    "Les nouveaux signalements attendent votre examen."
            );

            btnPriorityAction.setText(
                    "Examiner"
            );

        } else if (review > 0) {

            tvPriorityTitle.setText(
                    review
                            + " signalement(s) en examen"
            );

            tvPriorityDescription.setText(
                    "Continuez leur traitement et prenez une décision."
            );

            btnPriorityAction.setText(
                    "Continuer"
            );

        } else if (inProgress > 0) {

            tvPriorityTitle.setText(
                    inProgress
                            + " intervention(s) en cours"
            );

            tvPriorityDescription.setText(
                    "Suivez les dossiers jusqu'à leur résolution."
            );

            btnPriorityAction.setText(
                    "Suivre"
            );

        } else {

            tvPriorityTitle.setText(
                    "La file est à jour"
            );

            tvPriorityDescription.setText(
                    "Aucune action prioritaire pour le moment."
            );

            btnPriorityAction.setText(
                    "Voir"
            );
        }
    }

    // =========================================================
    // RECENT REPORTS
    // =========================================================

    private void displayRecentReports(
            List<DocumentSnapshot> reports
    ) {

        recentReportsContainer.removeAllViews();

        int count = Math.min(
                reports.size(),
                3
        );

        if (count == 0) {

            TextView empty =
                    new TextView(this);

            empty.setText(
                    "Aucun signalement pour le moment."
            );

            empty.setTextColor(
                    getColor(R.color.mod_muted)
            );

            empty.setTextSize(13);

            empty.setPadding(
                    0,
                    dp(16),
                    0,
                    dp(16)
            );

            recentReportsContainer.addView(
                    empty
            );

            return;
        }

        for (int i = 0; i < count; i++) {

            DocumentSnapshot document =
                    reports.get(i);

            addRecentReportItem(
                    document
            );
        }
    }

    // =========================================================
    // RECENT REPORT ITEM
    // =========================================================

    private void addRecentReportItem(
            DocumentSnapshot document
    ) {

        String category =
                document.getString("category");

        String status =
                document.getString("status");

        Timestamp timestamp =
                document.getTimestamp("createdAt");

        if (category == null
                || category.trim().isEmpty()) {

            category = "Signalement";
        }

        if (status == null
                || status.trim().isEmpty()) {

            status = "SOUMIS";
        }

        // Card
        LinearLayout item =
                new LinearLayout(this);

        item.setOrientation(
                LinearLayout.HORIZONTAL
        );

        item.setGravity(
                Gravity.CENTER_VERTICAL
        );

        item.setPadding(
                dp(14),
                dp(12),
                dp(14),
                dp(12)
        );

        item.setBackgroundResource(
                R.drawable.bg_recent_report
        );

        LinearLayout.LayoutParams itemParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        itemParams.bottomMargin =
                dp(8);

        item.setLayoutParams(
                itemParams
        );

        // Icon
        TextView icon =
                new TextView(this);

        icon.setText(
                "♻"
        );

        icon.setTextSize(
                20
        );

        icon.setGravity(
                Gravity.CENTER
        );

        icon.setBackgroundResource(
                R.drawable.bg_dashboard_icon
        );

        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(
                        dp(42),
                        dp(42)
                );

        item.addView(
                icon,
                iconParams
        );

        // Text
        LinearLayout textContainer =
                new LinearLayout(this);

        textContainer.setOrientation(
                LinearLayout.VERTICAL
        );

        LinearLayout.LayoutParams textParams =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                );

        textParams.leftMargin =
                dp(12);

        item.addView(
                textContainer,
                textParams
        );

        // Category
        TextView tvCategory =
                new TextView(this);

        tvCategory.setText(
                category
        );

        tvCategory.setTextColor(
                getColor(R.color.mod_text)
        );

        tvCategory.setTextSize(
                14
        );

        tvCategory.setTypeface(
                null,
                android.graphics.Typeface.BOLD
        );

        textContainer.addView(
                tvCategory
        );

        // Status + date
        TextView tvMeta =
                new TextView(this);

        tvMeta.setText(
                getStatusLabel(status)
                        + " · "
                        + formatDate(timestamp)
        );

        tvMeta.setTextColor(
                getColor(R.color.mod_muted)
        );

        tvMeta.setTextSize(
                11
        );

        LinearLayout.LayoutParams metaParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        metaParams.topMargin =
                dp(5);

        textContainer.addView(
                tvMeta,
                metaParams
        );

        // Arrow
        TextView arrow =
                new TextView(this);

        arrow.setText(
                "›"
        );

        arrow.setTextColor(
                getColor(R.color.mod_green)
        );

        arrow.setTextSize(
                26
        );

        item.addView(
                arrow
        );

        // Opens the reports list
        item.setOnClickListener(
                v -> openReports()
        );

        recentReportsContainer.addView(
                item
        );
    }

    // =========================================================
    // COMMUNITY : USERS LISTENER
    // =========================================================

    private void listenToCommunity() {

        usersListener = db.collection("users")
                .addSnapshotListener(
                        (snapshot, error) -> {

                            if (error != null) {

                                // Community KPIs are optional.
                                // We do not block the dashboard.
                                tvCommunityActive.setText("—");
                                tvCommunityActions.setText("—");
                                tvCommunityPoints.setText("—");

                                tvCommunitySubtitle.setText(
                                        "Données communautaires indisponibles."
                                );

                                return;
                            }

                            if (snapshot == null) {
                                return;
                            }

                            calculateCommunity(
                                    snapshot.getDocuments()
                            );
                        }
                );
    }

    // =========================================================
    // COMMUNITY CALCULATIONS
    // =========================================================

    private void calculateCommunity(
            List<DocumentSnapshot> users
    ) {

        totalResidents = 0;
        activeResidents = 0;
        communityActions = 0;
        communityPoints = 0;

        for (DocumentSnapshot user : users) {

            String role =
                    user.getString("role");

            // Residents only
            if (role != null
                    && !role.equalsIgnoreCase("resident")) {

                continue;
            }

            totalResidents++;

            long actions =
                    getLongValue(
                            user,
                            "monthlyActions"
                    );

            long points =
                    getLongValue(
                            user,
                            "points"
                    );

            communityActions += actions;
            communityPoints += points;

            if (actions > 0) {
                activeResidents++;
            }
        }

        updateCommunityUI();
    }

    // =========================================================
    // COMMUNITY UI
    // =========================================================

    private void updateCommunityUI() {

        tvCommunityActive.setText(
                formatNumber(activeResidents)
        );

        tvCommunityActions.setText(
                formatNumber(communityActions)
        );

        tvCommunityPoints.setText(
                formatNumber(communityPoints)
        );

        if (totalResidents == 0) {

            tvCommunitySubtitle.setText(
                    "Les données de la communauté apparaîtront ici."
            );

        } else {

            tvCommunitySubtitle.setText(
                    activeResidents
                            + " résident(s) actif(s) sur "
                            + totalResidents
                            + " résident(s) enregistré(s)."
            );
        }
    }

    // =========================================================
    // GEOGRAPHICAL SUMMARY
    // =========================================================

    private void updateGeographicSummary() {

        tvGeoTitle.setText(
                "Signalements localisés"
        );

        tvGeoSubtitle.setText(
                reportsWithLocation
                        + " signalement(s) avec position géographique"
        );
    }

    // =========================================================
    // STATUS LABEL
    // =========================================================

    private String getStatusLabel(
            String status
    ) {

        switch (status) {

            case "EN_EXAMEN":
                return "En examen";

            case "EN_COURS":
                return "En cours";

            case "RESOLU":
                return "Résolu";

            default:
                return "Nouveau";
        }
    }

    // =========================================================
    // DATE
    // =========================================================

    private Date getReportDate(
            DocumentSnapshot document
    ) {

        Object value =
                document.get("createdAt");

        if (value instanceof Timestamp) {

            return ((Timestamp) value).toDate();
        }

        if (value instanceof Date) {

            return (Date) value;
        }

        return null;
    }

    private String formatDate(
            Timestamp timestamp
    ) {

        if (timestamp == null) {

            return "Date inconnue";
        }

        SimpleDateFormat format =
                new SimpleDateFormat(
                        "dd MMM · HH:mm",
                        Locale.FRENCH
                );

        return format.format(
                timestamp.toDate()
        );
    }

    // =========================================================
    // USER NUMERIC DATA
    // =========================================================

    private long getLongValue(
            DocumentSnapshot document,
            String field
    ) {

        Object value =
                document.get(field);

        if (value instanceof Number) {

            return ((Number) value).longValue();
        }

        return 0;
    }

    // =========================================================
    // NUMBER FORMAT
    // =========================================================

    private String formatNumber(
            long value
    ) {

        return String.format(
                Locale.getDefault(),
                "%,d",
                value
        );
    }

    // =========================================================
    // NAVIGATION
    // =========================================================

    private void openReports() {

        Intent intent =
                new Intent(
                        this,
                        ModeratorReportsActivity.class
                );

        startActivity(
                intent
        );
    }

    private void openAnalytics() {

        Intent intent =
                new Intent(
                        this,
                        ModeratorAnalyticsActivity.class
                );

        startActivity(
                intent
        );
    }

    // =========================================================
    // LOGOUT
    // =========================================================

    private void confirmLogout() {

        new AlertDialog.Builder(this)

                .setTitle("Déconnexion")

                .setMessage(
                        "Voulez-vous vraiment vous déconnecter ?"
                )

                .setNegativeButton(
                        "Annuler",
                        null
                )

                .setPositiveButton(
                        "Déconnexion",
                        (dialog, which) -> logout()
                )

                .show();
    }

    private void logout() {

        FirebaseAuth.getInstance()
                .signOut();

        Intent intent =
                new Intent(
                        this,
                        LoginActivity.class
                );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(
                intent
        );

        finish();
    }

    // =========================================================
    // DP HELPER
    // =========================================================

    private int dp(
            int value
    ) {

        return (int) (
                value
                        * getResources()
                        .getDisplayMetrics()
                        .density
        );
    }

    // =========================================================
    // CLEANUP
    // =========================================================

    @Override
    protected void onDestroy() {

        super.onDestroy();

        if (reportsListener != null) {
            reportsListener.remove();
        }

        if (usersListener != null) {
            usersListener.remove();
        }
    }
}
