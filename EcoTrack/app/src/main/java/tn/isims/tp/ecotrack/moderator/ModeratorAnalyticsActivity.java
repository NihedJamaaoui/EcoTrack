package tn.isims.tp.ecotrack.moderator;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.utils.EdgeToEdge;
import tn.isims.tp.ecotrack.utils.ModeratorNav;
import tn.isims.tp.ecotrack.utils.StatusUtils;

/**
 * Analyses de la communauté (temps réel, période au choix).
 *
 * Définitions affichées à l'écran :
 *  - Signalements : créés pendant la période (+ variation vs période précédente)
 *  - Taux de résolution : résolus / (total − refusés)
 *  - Délai moyen : temps entre la création et la résolution (signalements résolus)
 *  - Actions communautaires : signalements + actions de défi enregistrées pendant la période
 *  - Participation : résidents ayant agi pendant la période / résidents inscrits
 */
public class ModeratorAnalyticsActivity extends AppCompatActivity {

    private static final long DAY = 86_400_000L;
    private static final int[] CATEGORY_COLORS = {
            R.color.green_primary, R.color.status_progress, R.color.status_review,
            R.color.status_refused, R.color.status_submitted, R.color.green_dark
    };

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final List<DocumentSnapshot> reports = new ArrayList<>();
    private final List<DocumentSnapshot> users = new ArrayList<>();
    private final List<DocumentSnapshot> entries = new ArrayList<>();
    private final List<DocumentSnapshot> activities = new ArrayList<>();
    private final List<DocumentSnapshot> challenges = new ArrayList<>();
    private boolean activitiesAvailable = false;
    private final List<ListenerRegistration> listeners = new ArrayList<>();

    private TabLayout tabsPeriod;
    private BottomNavigationView bottomNavigation;
    private View kpiReports, kpiResolution, kpiDelay, kpiActions;
    private TrendChartView trendChart;
    private TextView tvTrendSubtitle, tvParticipationRate, tvActiveLine, tvNewLine, tvPointsLine, tvChallengesLine;
    private LinearLayout statusStackBar, statusRows, categoryContainer, topContributors;
    private CircularProgressIndicator ringParticipation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_moderator_analytics);
        EdgeToEdge.apply(this, findViewById(R.id.analyticsHeader), null);

        tabsPeriod = findViewById(R.id.tabsPeriod);
        TabLayout.Tab defaultTab = tabsPeriod.getTabAt(1); // 30 jours par défaut
        if (defaultTab != null) defaultTab.select();
        bottomNavigation = findViewById(R.id.bottomNavigation);
        kpiReports = findViewById(R.id.kpiReports);
        kpiResolution = findViewById(R.id.kpiResolution);
        kpiDelay = findViewById(R.id.kpiDelay);
        kpiActions = findViewById(R.id.kpiActions);
        trendChart = findViewById(R.id.trendChart);
        tvTrendSubtitle = findViewById(R.id.tvTrendSubtitle);
        statusStackBar = findViewById(R.id.statusStackBar);
        statusRows = findViewById(R.id.statusRowsContainer);
        categoryContainer = findViewById(R.id.categoryContainer);
        topContributors = findViewById(R.id.topContributorsContainer);
        ringParticipation = findViewById(R.id.ringParticipation);
        tvParticipationRate = findViewById(R.id.tvParticipationRate);
        tvActiveLine = findViewById(R.id.tvCommunityActiveLine);
        tvNewLine = findViewById(R.id.tvCommunityNewLine);
        tvPointsLine = findViewById(R.id.tvCommunityPointsLine);
        tvChallengesLine = findViewById(R.id.tvCommunityChallengesLine);

        setupKpi(kpiReports, R.drawable.ic_report, R.string.an_kpi_reports);
        setupKpi(kpiResolution, R.drawable.ic_check_circle, R.string.an_kpi_resolution);
        setupKpi(kpiDelay, R.drawable.ic_calendar, R.string.an_kpi_delay);
        setupKpi(kpiActions, R.drawable.ic_trending_up, R.string.an_kpi_actions);

        tabsPeriod.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) { render(); }
            @Override public void onTabUnselected(TabLayout.Tab tab) { }
            @Override public void onTabReselected(TabLayout.Tab tab) { }
        });
        ModeratorNav.setup(this, bottomNavigation, R.id.nav_analytics);
    }

    @Override
    protected void onStart() {
        super.onStart();
        listeners.add(db.collection("reports").addSnapshotListener((s, e) -> {
            if (s == null) return;
            reports.clear(); reports.addAll(s.getDocuments()); render();
        }));
        listeners.add(db.collection("users").addSnapshotListener((s, e) -> {
            if (s == null) return;
            users.clear(); users.addAll(s.getDocuments()); render();
        }));
        listeners.add(db.collection("challengeEntries").addSnapshotListener((s, e) -> {
            if (s == null) return;
            entries.clear(); entries.addAll(s.getDocuments()); render();
        }));
        listeners.add(db.collection("challenges").addSnapshotListener((s, e) -> {
            if (s == null) return;
            challenges.clear(); challenges.addAll(s.getDocuments()); render();
        }));
        // Actions de défi enregistrées (users/{uid}/activities) — nécessite la règle « collection group »
        listeners.add(db.collectionGroup("activities").addSnapshotListener((s, e) -> {
            if (e != null || s == null) { activitiesAvailable = false; return; }
            activitiesAvailable = true;
            activities.clear(); activities.addAll(s.getDocuments()); render();
        }));
    }

    @Override
    protected void onResume() {
        super.onResume();
        ModeratorNav.reselect(bottomNavigation, R.id.nav_analytics);
    }

    @Override
    protected void onStop() {
        for (ListenerRegistration l : listeners) l.remove();
        listeners.clear();
        super.onStop();
    }

    private void setupKpi(View card, int icon, int label) {
        ((ImageView) card.findViewById(R.id.ivKpiIcon)).setImageResource(icon);
        ((TextView) card.findViewById(R.id.tvKpiLabel)).setText(label);
    }

    private void setKpi(View card, String value, String hint) {
        ((TextView) card.findViewById(R.id.tvKpiValue)).setText(value);
        ((TextView) card.findViewById(R.id.tvKpiHint)).setText(hint);
    }

    // =========================================================
    // PÉRIODE
    // =========================================================

    /** Durée de la période en jours (0 = tout). */
    private int periodDays() {
        switch (tabsPeriod.getSelectedTabPosition()) {
            case 0: return 7;
            case 2: return 90;
            case 3: return 0;
            default: return 30;
        }
    }

    private static long millis(DocumentSnapshot d, String field) {
        Timestamp t = d.getTimestamp(field);
        return t != null ? t.toDate().getTime() : 0L;
    }

    // =========================================================
    // CALCULS + AFFICHAGE
    // =========================================================

    private void render() {
        int days = periodDays();
        long now = System.currentTimeMillis();
        long start = days == 0 ? 0L : now - days * DAY;
        long prevStart = days == 0 ? 0L : start - days * DAY;
        NumberFormat nf = NumberFormat.getInstance();

        // ---- Signalements de la période ----
        List<DocumentSnapshot> inPeriod = new ArrayList<>();
        int previous = 0;
        for (DocumentSnapshot d : reports) {
            long c = millis(d, "createdAt");
            if (c >= start) inPeriod.add(d);
            else if (days > 0 && c >= prevStart) previous++;
        }

        int total = inPeriod.size(), submitted = 0, review = 0, progress = 0, resolved = 0, refused = 0;
        long delaySum = 0; int delayCount = 0;
        Map<String, Integer> categories = new HashMap<>();
        Map<String, Integer> reportsByUser = new HashMap<>();
        Set<String> activeUsers = new HashSet<>();

        for (DocumentSnapshot d : inPeriod) {
            String status = StatusUtils.normalize(d.getString("status"));
            switch (status) {
                case StatusUtils.EN_EXAMEN: review++; break;
                case StatusUtils.EN_COURS: progress++; break;
                case StatusUtils.RESOLU: resolved++; break;
                case StatusUtils.REFUSE: refused++; break;
                default: submitted++; break;
            }
            long created = millis(d, "createdAt");
            long resolvedAt = millis(d, "resolvedAt");
            if (StatusUtils.RESOLU.equals(status) && resolvedAt > created && created > 0) {
                delaySum += resolvedAt - created; delayCount++;
            }
            String cat = d.getString("category");
            cat = cat == null || cat.trim().isEmpty() ? getString(R.string.an_category_other) : cat.trim();
            categories.put(cat, categories.getOrDefault(cat, 0) + 1);
            String uid = d.getString("userId");
            if (uid != null) {
                reportsByUser.put(uid, reportsByUser.getOrDefault(uid, 0) + 1);
                activeUsers.add(uid);
            }
        }

        // ---- Actions de défi pendant la période ----
        int challengeActions = 0;
        if (activitiesAvailable) {
            for (DocumentSnapshot a : activities) {
                if (!"CHALLENGE_ACTION".equals(a.getString("type"))) continue;
                if (millis(a, "createdAt") < start) continue;
                challengeActions++;
                // users/{uid}/activities/{id} → parent du parent = l'utilisateur
                if (a.getReference().getParent().getParent() != null) {
                    activeUsers.add(a.getReference().getParent().getParent().getId());
                }
            }
        } else {
            // Repli : progression des inscriptions dont la dernière action est dans la période
            for (DocumentSnapshot e : entries) {
                if (millis(e, "lastActionAt") < start) continue;
                Long p = e.getLong("progress");
                challengeActions += p != null ? p : 0;
                String uid = e.getString("userId");
                if (uid != null && p != null && p > 0) activeUsers.add(uid);
            }
        }

        // ---- KPI ----
        String trend;
        if (days == 0) trend = getString(R.string.an_hint_all_time);
        else if (previous == 0) trend = getString(R.string.an_hint_no_previous);
        else {
            int diff = Math.round((total - previous) * 100f / previous);
            trend = getString(diff >= 0 ? R.string.an_hint_up : R.string.an_hint_down, Math.abs(diff));
        }
        setKpi(kpiReports, nf.format(total), trend);

        int handled = total - refused;
        setKpi(kpiResolution, handled > 0 ? Math.round(resolved * 100f / handled) + "%" : "—",
                getString(R.string.an_hint_resolution, resolved, handled));

        if (delayCount > 0) {
            float avgDays = delaySum / (float) delayCount / DAY;
            setKpi(kpiDelay, avgDays < 1
                            ? getString(R.string.an_value_hours, Math.max(1, Math.round(avgDays * 24)))
                            : getString(R.string.an_value_days, String.format(Locale.getDefault(), "%.1f", avgDays)),
                    getString(R.string.an_hint_delay, delayCount));
        } else {
            setKpi(kpiDelay, "—", getString(R.string.an_hint_delay_none));
        }

        setKpi(kpiActions, nf.format(total + challengeActions),
                getString(R.string.an_hint_actions, total, challengeActions));

        // ---- Statuts ----
        renderStatuses(total, new int[]{submitted, review, progress, resolved, refused});

        // ---- Catégories ----
        renderCategories(categories, total);

        // ---- Tendance ----
        renderTrend(days, now);

        // ---- Communauté ----
        renderCommunity(activeUsers, reportsByUser, start);
    }

    private void renderStatuses(int total, int[] counts) {
        String[] statuses = {StatusUtils.SOUMIS, StatusUtils.EN_EXAMEN, StatusUtils.EN_COURS,
                StatusUtils.RESOLU, StatusUtils.REFUSE};
        statusStackBar.removeAllViews();
        statusRows.removeAllViews();
        for (int i = 0; i < statuses.length; i++) {
            int color = ContextCompat.getColor(this, StatusUtils.colorRes(statuses[i]));
            int percent = total > 0 ? Math.round(counts[i] * 100f / total) : 0;

            if (counts[i] > 0) {
                View seg = new View(this);
                seg.setBackgroundColor(color);
                statusStackBar.addView(seg, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.MATCH_PARENT, counts[i]));
            }
            addBarRow(statusRows, StatusUtils.moderatorLabel(this, statuses[i]), counts[i], percent, color);
        }
    }

    private void renderCategories(Map<String, Integer> categories, int total) {
        categoryContainer.removeAllViews();
        if (categories.isEmpty()) {
            addEmptyText(categoryContainer, R.string.an_no_data);
            return;
        }
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(categories.entrySet());
        sorted.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        for (int i = 0; i < Math.min(6, sorted.size()); i++) {
            Map.Entry<String, Integer> e = sorted.get(i);
            int percent = total > 0 ? Math.round(e.getValue() * 100f / total) : 0;
            int color = ContextCompat.getColor(this, CATEGORY_COLORS[i % CATEGORY_COLORS.length]);
            addBarRow(categoryContainer, e.getKey(), e.getValue(), percent, color);
        }
    }

    /** Une ligne : point coloré, libellé, « n · p % », barre remplie à p %. */
    private void addBarRow(LinearLayout parent, String label, int count, int percent, int color) {
        View row = getLayoutInflater().inflate(R.layout.item_analytics_bar_row, parent, false);
        row.findViewById(R.id.barDot).setBackgroundTintList(ColorStateList.valueOf(color));
        ((TextView) row.findViewById(R.id.tvBarLabel)).setText(label);
        ((TextView) row.findViewById(R.id.tvBarValue)).setText(getString(R.string.an_count_percent, count, percent));
        LinearProgressIndicator bar = row.findViewById(R.id.barProgress);
        bar.setIndicatorColor(color);
        bar.setProgressCompat(percent, true);
        parent.addView(row);
    }

    private void addEmptyText(LinearLayout parent, int text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        tv.setPadding(0, 16, 0, 8);
        parent.addView(tv);
    }

    private void renderTrend(int days, long now) {
        int buckets;
        long bucketSize;
        SimpleDateFormat fmt;
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        if (days == 7) { buckets = 7; bucketSize = DAY; fmt = new SimpleDateFormat("EEE", locale); }
        else if (days == 30) { buckets = 6; bucketSize = 5 * DAY; fmt = new SimpleDateFormat("d MMM", locale); }
        else if (days == 90) { buckets = 6; bucketSize = 15 * DAY; fmt = new SimpleDateFormat("d MMM", locale); }
        else { buckets = 6; bucketSize = 30 * DAY; fmt = new SimpleDateFormat("MMM", locale); }

        // Fin de la période = fin d'aujourd'hui
        Calendar end = Calendar.getInstance();
        end.set(Calendar.HOUR_OF_DAY, 23); end.set(Calendar.MINUTE, 59); end.set(Calendar.SECOND, 59);
        long endMs = end.getTimeInMillis();
        long startMs = endMs - buckets * bucketSize;

        int[] values = new int[buckets];
        String[] labels = new String[buckets];
        for (int i = 0; i < buckets; i++) {
            labels[i] = fmt.format(startMs + (i + 1) * bucketSize - 1);
        }
        for (DocumentSnapshot d : reports) {
            long c = millis(d, "createdAt");
            if (c < startMs || c > endMs) continue;
            int idx = (int) ((c - startMs) / bucketSize);
            if (idx >= 0 && idx < buckets) values[idx]++;
        }
        trendChart.setData(values, labels);
        tvTrendSubtitle.setText(days == 7 ? R.string.an_trend_daily
                : days == 0 ? R.string.an_trend_monthly : R.string.an_trend_grouped);
    }

    private void renderCommunity(Set<String> activeUsers, Map<String, Integer> reportsByUser, long start) {
        NumberFormat nf = NumberFormat.getInstance();
        Map<String, String> names = new LinkedHashMap<>();
        Map<String, Long> points = new HashMap<>();
        Map<String, List<String>> badges = new HashMap<>();
        long totalPoints = 0;
        int newResidents = 0;
        for (DocumentSnapshot u : users) {
            String role = u.getString("role");
            if (role != null && role.equalsIgnoreCase("moderator")) continue;
            String name = u.getString("displayName");
            if (name == null || name.trim().isEmpty()) {
                String email = u.getString("email");
                name = email != null ? email.split("@")[0] : getString(R.string.mod_reporter_default);
            }
            names.put(u.getId(), name.trim());
            Long p = u.getLong("points");
            points.put(u.getId(), p != null ? p : 0);
            Object b = u.get("badges");
            if (b instanceof List) {
                List<String> list = new ArrayList<>();
                for (Object o : (List<?>) b) if (o != null) list.add(o.toString());
                badges.put(u.getId(), list);
            }
            totalPoints += p != null ? p : 0;
            if (millis(u, "createdAt") >= start && start > 0) newResidents++;
        }
        activeUsers.retainAll(names.keySet());

        int residents = names.size();
        int rate = residents > 0 ? Math.round(activeUsers.size() * 100f / residents) : 0;
        ringParticipation.setProgressCompat(rate, true);
        tvParticipationRate.setText(rate + "%");
        tvActiveLine.setText(getString(R.string.an_active_line, activeUsers.size(), residents));
        tvNewLine.setText(start > 0
                ? getString(R.string.an_new_residents, newResidents)
                : getString(R.string.an_total_residents, residents));
        tvPointsLine.setText(getString(R.string.an_points_line, nf.format(totalPoints)));

        // Défis : en cours + taux de réussite des inscriptions
        long now = System.currentTimeMillis();
        int activeChallenges = 0;
        for (DocumentSnapshot c : challenges) {
            long s = millis(c, "startDate"), e = millis(c, "endDate");
            if ((s == 0 || s <= now) && (e == 0 || e >= now)) activeChallenges++;
        }
        int completed = 0;
        for (DocumentSnapshot e : entries) if (Boolean.TRUE.equals(e.getBoolean("completed"))) completed++;
        int completion = entries.isEmpty() ? 0 : Math.round(completed * 100f / entries.size());
        tvChallengesLine.setText(getString(R.string.an_challenges_line, activeChallenges, entries.size(), completion));

        // Top 5 contributeurs (points, puis nombre de signalements)
        List<String> ids = new ArrayList<>(names.keySet());
        ids.sort((a, b) -> {
            int cmp = Long.compare(points.get(b), points.get(a));
            if (cmp != 0) return cmp;
            return Integer.compare(reportsByUser.getOrDefault(b, 0), reportsByUser.getOrDefault(a, 0));
        });
        topContributors.removeAllViews();
        int shown = 0;
        for (String id : ids) {
            if (shown >= 5) break;
            long pts = points.get(id);
            int reps = reportsByUser.getOrDefault(id, 0);
            if (pts == 0 && reps == 0) continue;
            shown++;
            View row = getLayoutInflater().inflate(R.layout.item_contributor_row, topContributors, false);
            String name = names.get(id);
            ((TextView) row.findViewById(R.id.tvRank)).setText(String.valueOf(shown));
            ((TextView) row.findViewById(R.id.tvInitials)).setText(initials(name));
            String medals = tn.isims.tp.ecotrack.utils.BadgeUtils.emojis(badges.get(id), pts);
            ((TextView) row.findViewById(R.id.tvContributorName)).setText(
                    medals.isEmpty() ? name : name + "  " + medals);
            ((TextView) row.findViewById(R.id.tvContributorStats)).setText(
                    getString(R.string.an_contributor_stats, reps));
            ((TextView) row.findViewById(R.id.tvContributorPoints)).setText(
                    getString(R.string.challenge_reward_pts, (int) pts).replace("+", ""));
            topContributors.addView(row);
        }
        if (shown == 0) addEmptyText(topContributors, R.string.an_no_contributors);
    }

    private static String initials(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] parts = name.trim().split("\\s+");
        String r = parts[0].substring(0, 1);
        if (parts.length > 1) r += parts[1].substring(0, 1);
        return r.toUpperCase();
    }
}
