
package tn.isims.tp.ecotrack.moderator;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import tn.isims.tp.ecotrack.R;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ModeratorAnalyticsActivity extends AppCompatActivity {

    private FirebaseFirestore db;

    // KPI principaux
    private TextView tvActiveUsers;
    private TextView tvTotalReports;
    private TextView tvReportsSubtitle;
    private TextView tvCommunityActions;
    private TextView tvTotalPoints;
    private TextView tvPendingReports;
    private TextView tvResolutionRate;

    // Statuts
    private TextView tvSubmitted;
    private TextView tvInReview;
    private TextView tvInProgress;
    private TextView tvResolved;

    // Communauté
    private TextView tvTotalResidents;
    private TextView tvInactiveResidents;
    private TextView tvAverageActions;
    private TextView tvAveragePoints;

    // Impact
    private TextView tvImpactSummary;
    private TextView tvTrendSubtitle;

    // Graphique
    private TrendChartView trendChart;

    // Conteneur dynamique des catégories
    private LinearLayout categoryContainer;

    // Période : 7, 30, 90 jours ou -1 = tout
    private int selectedPeriod = 7;

    // Écoute Firestore
    private ListenerRegistration usersListener;
    private ListenerRegistration reportsListener;

    // Données en mémoire reçues de Firestore
    private final List<DocumentSnapshot> usersData = new ArrayList<>();
    private final List<DocumentSnapshot> reportsData = new ArrayList<>();

    private static final int GREEN = Color.parseColor("#236B45");
    private static final int GREEN_DARK = Color.parseColor("#173D2A");
    private static final int MUTED = Color.parseColor("#718078");
    private static final int BORDER = Color.parseColor("#E3EAE5");
    private static final int BLUE = Color.parseColor("#3985C8");
    private static final int ORANGE = Color.parseColor("#D99526");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_moderator_analytics);

        db = FirebaseFirestore.getInstance();

        initViews();
        setupPeriodButtons();
        loadData();
    }

    // Récupération des vues du XML
    private void initViews() {

        tvActiveUsers = findViewById(R.id.tvActiveUsers);
        tvTotalReports = findViewById(R.id.tvTotalReports);
        tvReportsSubtitle = findViewById(R.id.tvReportsSubtitle);

        tvCommunityActions = findViewById(R.id.tvCommunityActions);
        tvTotalPoints = findViewById(R.id.tvTotalPoints);

        tvPendingReports = findViewById(R.id.tvPendingReports);
        tvResolutionRate = findViewById(R.id.tvResolutionRate);

        tvSubmitted = findViewById(R.id.tvSubmitted);
        tvInReview = findViewById(R.id.tvInReview);
        tvInProgress = findViewById(R.id.tvInProgress);
        tvResolved = findViewById(R.id.tvResolved);

        tvTotalResidents = findViewById(R.id.tvTotalResidents);
        tvInactiveResidents = findViewById(R.id.tvInactiveResidents);
        tvAverageActions = findViewById(R.id.tvAverageActions);
        tvAveragePoints = findViewById(R.id.tvAveragePoints);

        tvImpactSummary = findViewById(R.id.tvImpactSummary);
        tvTrendSubtitle = findViewById(R.id.tvTrendSubtitle);

        trendChart = findViewById(R.id.trendChart);
        categoryContainer = findViewById(R.id.categoryContainer);
    }

    // Gestion des filtres de période
    private void setupPeriodButtons() {

        MaterialButton btn7 = findViewById(R.id.btn7Days);
        MaterialButton btn30 = findViewById(R.id.btn30Days);
        MaterialButton btn3Months = findViewById(R.id.btn3Months);
        MaterialButton btnAll = findViewById(R.id.btnAll);

        btn7.setOnClickListener(v -> changePeriod(7));
        btn30.setOnClickListener(v -> changePeriod(30));
        btn3Months.setOnClickListener(v -> changePeriod(90));
        btnAll.setOnClickListener(v -> changePeriod(-1));

        updatePeriodButtons();
    }

    private void changePeriod(int days) {

        selectedPeriod = days;

        updatePeriodButtons();
        updateStatistics();
    }

    // Le bouton actif est vert
    private void updatePeriodButtons() {

        MaterialButton[] buttons = {
                findViewById(R.id.btn7Days),
                findViewById(R.id.btn30Days),
                findViewById(R.id.btn3Months),
                findViewById(R.id.btnAll)
        };

        int[] periods = {7, 30, 90, -1};

        for (int i = 0; i < buttons.length; i++) {

            boolean active = periods[i] == selectedPeriod;

            buttons[i].setBackgroundTintList(
                    ColorStateList.valueOf(
                            active ? GREEN : Color.WHITE
                    )
            );

            buttons[i].setTextColor(
                    active ? Color.WHITE : GREEN_DARK
            );
        }
    }

    // Écoute les utilisateurs et les signalements en temps réel
    private void loadData() {

        usersListener = db.collection("users")
                .addSnapshotListener((snapshot, error) -> {

                    if (error != null || snapshot == null) {
                        return;
                    }

                    usersData.clear();
                    usersData.addAll(snapshot.getDocuments());

                    updateStatistics();
                });

        reportsListener = db.collection("reports")
                .addSnapshotListener((snapshot, error) -> {

                    if (error != null || snapshot == null) {
                        return;
                    }

                    reportsData.clear();
                    reportsData.addAll(snapshot.getDocuments());

                    updateStatistics();
                });
    }

    // Recalcul général après une modification des données
    private void updateStatistics() {

        updateCommunityKPIs();
        updateReportKPIs();
        updateStatusKPIs();
        updateCategoryAnalysis();
        updateTrendChart();
        updateImpact();
    }

    // =========================================================
    // COMMUNITY
    // =========================================================

    private void updateCommunityKPIs() {

        int totalResidents = 0;
        int activeResidents = 0;

        long totalActions = 0;
        long totalPoints = 0;

        for (DocumentSnapshot user : usersData) {

            String role = user.getString("role");

            // On garde uniquement les résidents
            if (role != null && !"resident".equalsIgnoreCase(role)) {
                continue;
            }

            totalResidents++;

            long actions = getLongValue(user, "monthlyActions");
            long points = getLongValue(user, "points");

            if (actions > 0) {
                activeResidents++;
            }

            totalActions += actions;
            totalPoints += points;
        }

        int inactiveResidents = Math.max(
                totalResidents - activeResidents,
                0
        );

        double averageActions = activeResidents == 0
                ? 0
                : totalActions / (double) activeResidents;

        double averagePoints = totalResidents == 0
                ? 0
                : totalPoints / (double) totalResidents;

        tvActiveUsers.setText(formatNumber(activeResidents));
        tvCommunityActions.setText(formatNumber(totalActions));
        tvTotalPoints.setText(formatNumber(totalPoints));

        tvTotalResidents.setText(
                "Résidents : " + formatNumber(totalResidents)
        );

        tvInactiveResidents.setText(
                "Inactifs : " + formatNumber(inactiveResidents)
        );

        tvAverageActions.setText(
                String.format(
                        Locale.getDefault(),
                        "Actions / actif : %.1f",
                        averageActions
                )
        );

        tvAveragePoints.setText(
                String.format(
                        Locale.getDefault(),
                        "Points / résident : %.1f",
                        averagePoints
                )
        );
    }

    // =========================================================
    // REPORTS
    // =========================================================

    private void updateReportKPIs() {

        List<DocumentSnapshot> filtered = getReportsForPeriod();

        int total = filtered.size();

        int submitted = 0;
        int inReview = 0;
        int inProgress = 0;
        int resolved = 0;

        for (DocumentSnapshot report : filtered) {

            String status = report.getString("status");

            if ("SOUMIS".equals(status)) {
                submitted++;
            } else if ("EN_EXAMEN".equals(status)) {
                inReview++;
            } else if ("EN_COURS".equals(status)) {
                inProgress++;
            } else if ("RESOLU".equals(status)) {
                resolved++;
            }
        }

        // Les dossiers non résolus sont ceux restant dans le workflow
        int pending = submitted + inReview + inProgress;

        double resolutionRate = total == 0
                ? 0
                : resolved * 100.0 / total;

        tvTotalReports.setText(formatNumber(total));
        tvPendingReports.setText(formatNumber(pending));

        tvResolutionRate.setText(
                String.format(
                        Locale.getDefault(),
                        "%.0f%%",
                        resolutionRate
                )
        );

        tvReportsSubtitle.setText(getPeriodSubtitleShort());
    }

    // Répartition des 4 statuts
    private void updateStatusKPIs() {

        List<DocumentSnapshot> filtered = getReportsForPeriod();

        int submitted = 0;
        int inReview = 0;
        int inProgress = 0;
        int resolved = 0;

        for (DocumentSnapshot report : filtered) {

            String status = report.getString("status");

            if ("SOUMIS".equals(status)) {
                submitted++;
            } else if ("EN_EXAMEN".equals(status)) {
                inReview++;
            } else if ("EN_COURS".equals(status)) {
                inProgress++;
            } else if ("RESOLU".equals(status)) {
                resolved++;
            }
        }

        tvSubmitted.setText("Soumis : " + formatNumber(submitted));
        tvInReview.setText("Examen : " + formatNumber(inReview));
        tvInProgress.setText("En cours : " + formatNumber(inProgress));
        tvResolved.setText("Résolus : " + formatNumber(resolved));
    }

    // =========================================================
    // CATEGORY ANALYSIS
    // =========================================================

    private void updateCategoryAnalysis() {

        categoryContainer.removeAllViews();

        List<DocumentSnapshot> filtered = getReportsForPeriod();

        Map<String, Integer> categoryCounts = new HashMap<>();

        for (DocumentSnapshot report : filtered) {

            String category = report.getString("category");

            if (category == null || category.trim().isEmpty()) {
                category = "Non catégorisé";
            }

            categoryCounts.put(
                    category,
                    categoryCounts.getOrDefault(category, 0) + 1
            );
        }

        if (categoryCounts.isEmpty()) {

            TextView empty = createText(
                    "Aucun signalement sur cette période.",
                    13,
                    MUTED
            );

            categoryContainer.addView(empty);
            return;
        }

        // Trier les catégories par fréquence décroissante
        List<Map.Entry<String, Integer>> sorted =
                new ArrayList<>(categoryCounts.entrySet());

        sorted.sort(
                (a, b) -> b.getValue().compareTo(a.getValue())
        );

        int max = sorted.get(0).getValue();

        // Afficher les 5 catégories principales
        int limit = Math.min(sorted.size(), 5);

        for (int i = 0; i < limit; i++) {

            Map.Entry<String, Integer> entry = sorted.get(i);

            addCategoryRow(
                    entry.getKey(),
                    entry.getValue(),
                    max,
                    filtered.size()
            );
        }
    }

    // Ligne de catégorie avec barre de progression
    private void addCategoryRow(
            String category,
            int count,
            int max,
            int total
    ) {

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);

        row.setPadding(0, 8, 0, 12);

        TextView label = createText(
                category + "  •  " + count,
                13,
                GREEN_DARK
        );

        label.setTypeface(null, Typeface.BOLD);

        row.addView(label);

        // Barre de proportion
        LinearLayout track = new LinearLayout(this);

        track.setBackgroundColor(BORDER);

        LinearLayout.LayoutParams trackParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(8)
                );

        trackParams.topMargin = dp(8);

        row.addView(track, trackParams);

        View bar = new View(this);

        bar.setBackgroundColor(GREEN);

        float ratio = max == 0
                ? 0
                : count / (float) max;

        track.addView(
                bar,
                new LinearLayout.LayoutParams(
                        0,
                        dp(8),
                        ratio
                )
        );

        // Pourcentage de cette catégorie dans les signalements
        double percentage = total == 0
                ? 0
                : count * 100.0 / total;

        TextView subtitle = createText(
                String.format(
                        Locale.getDefault(),
                        "%.1f%% du total",
                        percentage
                ),
                11,
                MUTED
        );

        LinearLayout.LayoutParams subtitleParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        subtitleParams.topMargin = dp(4);

        row.addView(subtitle, subtitleParams);

        categoryContainer.addView(row);
    }

    // =========================================================
    // TREND CHART
    // =========================================================

    private void updateTrendChart() {

        List<DocumentSnapshot> filtered = getReportsForPeriod();

        int bucketCount = 7;

        int[] values = new int[bucketCount];
        String[] labels = new String[bucketCount];

        Calendar calendar = Calendar.getInstance();

        // Pour les périodes courtes, utiliser les jours calendaires
        if (selectedPeriod == 7) {

            calendar.set(
                    Calendar.HOUR_OF_DAY,
                    0
            );

            calendar.set(
                    Calendar.MINUTE,
                    0
            );

            calendar.set(
                    Calendar.SECOND,
                    0
            );

            calendar.set(
                    Calendar.MILLISECOND,
                    0
            );

            calendar.add(Calendar.DAY_OF_YEAR, -6);

            for (int i = 0; i < bucketCount; i++) {

                Date date = calendar.getTime();

                labels[i] = new SimpleDateFormat(
                        "EEE",
                        Locale.getDefault()
                ).format(date);

                calendar.add(Calendar.DAY_OF_YEAR, 1);
            }

            // Comptage jour par jour
            for (DocumentSnapshot report : filtered) {

                Date date = getReportDate(report);

                if (date == null) continue;

                Calendar reportCalendar = Calendar.getInstance();
                reportCalendar.setTime(date);

                Calendar today = Calendar.getInstance();

                today.set(
                        Calendar.HOUR_OF_DAY,
                        0
                );

                today.set(
                        Calendar.MINUTE,
                        0
                );

                today.set(
                        Calendar.SECOND,
                        0
                );

                today.set(
                        Calendar.MILLISECOND,
                        0
                );

                long difference =
                        today.getTimeInMillis()
                                - reportCalendar.getTimeInMillis();

                int index = (int) (
                        difference
                                / (24L * 60L * 60L * 1000L)
                );

                index = 6 - index;

                if (index >= 0 && index < 7) {
                    values[index]++;
                }
            }

        } else {

            long now = System.currentTimeMillis();
            long start;

            if (selectedPeriod == -1) {

                Date earliest = null;

                for (DocumentSnapshot report : reportsData) {

                    Date date = getReportDate(report);

                    if (date != null &&
                            (earliest == null || date.before(earliest))) {

                        earliest = date;
                    }
                }

                start = earliest == null
                        ? now
                        : earliest.getTime();

            } else {

                start = now
                        - selectedPeriod
                        * 24L
                        * 60L
                        * 60L
                        * 1000L;
            }

            long duration = Math.max(now - start, 1);
            long bucketDuration = Math.max(duration / 7, 1);

            for (int i = 0; i < 7; i++) {

                long bucketTime =
                        start + i * bucketDuration;

                labels[i] = new SimpleDateFormat(
                        "dd/MM",
                        Locale.getDefault()
                ).format(new Date(bucketTime));
            }

            for (DocumentSnapshot report : filtered) {

                Date date = getReportDate(report);

                if (date == null) continue;

                int index = (int) (
                        (date.getTime() - start)
                                / bucketDuration
                );

                if (index < 0) continue;

                if (index >= 7) {
                    index = 6;
                }

                values[index]++;
            }
        }

        tvTrendSubtitle.setText(getPeriodSubtitle());

        // Le graphique séparé reçoit les valeurs et les labels.
        trendChart.setData(values, labels);
    }

    // =========================================================
    // IMPACT
    // =========================================================

    private void updateImpact() {

        List<DocumentSnapshot> filtered = getReportsForPeriod();

        int total = filtered.size();
        int resolved = 0;

        for (DocumentSnapshot report : filtered) {

            if ("RESOLU".equals(report.getString("status"))) {
                resolved++;
            }
        }

        if (total == 0) {

            tvImpactSummary.setText(
                    "Aucun signalement sur la période sélectionnée."
            );

        } else {

            tvImpactSummary.setText(
                    resolved
                            + " problème(s) résolu(s) sur "
                            + total
                            + " signalement(s) • "
                            + String.format(
                            Locale.getDefault(),
                            "%.0f%%",
                            resolved * 100.0 / total
                    )
                            + " de résolution"
            );
        }
    }

    // =========================================================
    // PERIOD FILTER
    // =========================================================

    private List<DocumentSnapshot> getReportsForPeriod() {

        List<DocumentSnapshot> result = new ArrayList<>();

        long cutoff = getCutoffTime();

        for (DocumentSnapshot report : reportsData) {

            Date date = getReportDate(report);

            // Les dates manquantes sont incluses uniquement dans Tout
            if (date == null) {

                if (selectedPeriod == -1) {
                    result.add(report);
                }

                continue;
            }

            if (selectedPeriod == -1
                    || date.getTime() >= cutoff) {

                result.add(report);
            }
        }

        return result;
    }

    private long getCutoffTime() {

        if (selectedPeriod == -1) {
            return Long.MIN_VALUE;
        }

        Calendar calendar = Calendar.getInstance();

        calendar.add(
                Calendar.DAY_OF_YEAR,
                -selectedPeriod
        );

        return calendar.getTimeInMillis();
    }

    // Lecture sécurisée de createdAt
    private Date getReportDate(DocumentSnapshot report) {

        Object value = report.get("createdAt");

        if (value instanceof Timestamp) {
            return ((Timestamp) value).toDate();
        }

        if (value instanceof Date) {
            return (Date) value;
        }

        if (value instanceof String) {

            String text = ((String) value).trim();

            String[] formats = {
                    "yyyy-MM-dd'T'HH:mm:ss",
                    "yyyy-MM-dd HH:mm:ss",
                    "yyyy-MM-dd"
            };

            for (String format : formats) {

                try {

                    return new SimpleDateFormat(
                            format,
                            Locale.getDefault()
                    ).parse(text);

                } catch (Exception ignored) {
                    // On essaie le format suivant
                }
            }
        }

        return null;
    }

    // =========================================================
    // HELPERS
    // =========================================================

    private long getLongValue(
            DocumentSnapshot document,
            String field
    ) {

        Object value = document.get(field);

        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        return 0;
    }

    private String formatNumber(long value) {

        return String.format(
                Locale.getDefault(),
                "%,d",
                value
        );
    }

    private String getPeriodSubtitleShort() {

        switch (selectedPeriod) {

            case 7:
                return "7 derniers jours";

            case 30:
                return "30 derniers jours";

            case 90:
                return "3 derniers mois";

            default:
                return "Toutes les données";
        }
    }

    private String getPeriodSubtitle() {

        switch (selectedPeriod) {

            case 7:
                return "Signalements créés sur les 7 derniers jours";

            case 30:
                return "Signalements créés sur les 30 derniers jours";

            case 90:
                return "Signalements créés sur les 3 derniers mois";

            default:
                return "Évolution globale des signalements";
        }
    }

    // Création rapide d'un TextView
    private TextView createText(
            String text,
            int size,
            int color
    ) {

        TextView view = new TextView(this);

        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);

        return view;
    }

    private int dp(int value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics()
                        .density
        );
    }

    // Nettoyage des listeners Firestore
    @Override
    protected void onDestroy() {

        super.onDestroy();

        if (usersListener != null) {
            usersListener.remove();
        }

        if (reportsListener != null) {
            reportsListener.remove();
        }
    }
}
