package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TreeSet;

import tn.isims.tp.ecotrack.adapters.MyReportAdapter;
import tn.isims.tp.ecotrack.adapters.ReportRowAdapter;
import tn.isims.tp.ecotrack.models.Report;
import tn.isims.tp.ecotrack.utils.FirebaseErrors;
import tn.isims.tp.ecotrack.utils.SessionGuard;
import tn.isims.tp.ecotrack.utils.StatusUtils;

/**
 * Signalements en temps réel avec deux onglets :
 *  - « Mes signalements » : ceux du résident connecté
 *  - « Communauté » : tous les signalements des résidents
 * Filtres : catégorie, date et statut. Extra optionnel « scope » = "community".
 */
public class MyReportsActivity extends AppCompatActivity {

    private static final String ALL = "__ALL__";

    private FirebaseFirestore db;
    private FirebaseAuth mAuth;

    private RecyclerView rv;
    private SwipeRefreshLayout swipeRefresh;
    private LinearLayout tvEmpty;
    private TextView tvEmptyTitle, tvEmptyMessage;
    private ProgressBar progressLoading;
    private TextView tvReportsCount, tvFilterSummary;
    private ChipGroup chipGroupCategory, chipGroupDate, chipGroupStatus;
    private TabLayout tabsScope;
    private TextView tvHeaderTitle, tvHeaderSubtitle, tvReportsCountLabel;
    private boolean communityMode = false;
    private ReportRowAdapter communityAdapter;
    private MaterialButton btnResetFilters, btnEmptyAdd;

    private MyReportAdapter adapter;
    /** Tous les signalements de l'utilisateur. */
    private final List<Report> allReports = new ArrayList<>();
    /** Signalements affichés après filtrage (liste utilisée par l'adapter). */
    private final List<Report> shownReports = new ArrayList<>();

    private String selectedCategory = ALL;
    private ListenerRegistration reportsListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_reports);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        rv = findViewById(R.id.rvMyReports);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        tvEmpty = findViewById(R.id.tvEmpty);
        tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
        progressLoading = findViewById(R.id.progressLoading);
        tvReportsCount = findViewById(R.id.tvReportsCount);
        tvFilterSummary = findViewById(R.id.tvFilterSummary);
        chipGroupCategory = findViewById(R.id.chipGroupCategory);
        chipGroupDate = findViewById(R.id.chipGroupDate);
        chipGroupStatus = findViewById(R.id.chipGroupStatus);
        tabsScope = findViewById(R.id.tabsScope);
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle);
        tvHeaderSubtitle = findViewById(R.id.tvHeaderSubtitle);
        tvReportsCountLabel = findViewById(R.id.tvReportsCountLabel);
        btnResetFilters = findViewById(R.id.btnResetFilters);
        btnEmptyAdd = findViewById(R.id.btnEmptyAdd);
        FloatingActionButton fabAdd = findViewById(R.id.fabAdd);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        fabAdd.setOnClickListener(v -> openReportForm());
        btnEmptyAdd.setOnClickListener(v -> openReportForm());

        swipeRefresh.setColorSchemeResources(R.color.green_primary);
        swipeRefresh.setProgressBackgroundColorSchemeResource(R.color.white);
        swipeRefresh.setOnRefreshListener(() -> {
            stopListening();
            startListening();
        });

        adapter = new MyReportAdapter(shownReports, this::openDetail);
        communityAdapter = new ReportRowAdapter(shownReports, false, this::openDetail);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);
        rv.setAlpha(0f);
        rv.animate().alpha(1f).setDuration(450).setInterpolator(new DecelerateInterpolator()).start();

        // Filtres
        chipGroupDate.setOnCheckedStateChangeListener((group, ids) -> applyFilters());
        chipGroupStatus.setOnCheckedStateChangeListener((group, ids) -> applyFilters());
        chipGroupCategory.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            Chip chip = group.findViewById(ids.get(0));
            selectedCategory = chip != null && chip.getTag() != null ? (String) chip.getTag() : ALL;
            applyFilters();
        });
        btnResetFilters.setOnClickListener(v -> {
            selectedCategory = ALL;
            chipGroupDate.check(R.id.chipDateAll);
            chipGroupStatus.check(R.id.chipStatusAll);
            rebuildCategoryChips();
            applyFilters();
        });

        // Onglets « Mes signalements » / « Communauté »
        communityMode = "community".equals(getIntent().getStringExtra("scope"));
        TabLayout.Tab initial = tabsScope.getTabAt(communityMode ? 1 : 0);
        if (initial != null) initial.select();
        tabsScope.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) { setCommunityMode(tab.getPosition() == 1); }
            @Override public void onTabUnselected(TabLayout.Tab tab) { }
            @Override public void onTabReselected(TabLayout.Tab tab) { rv.smoothScrollToPosition(0); }
        });
        updateScopeUi();

        rebuildCategoryChips();
        progressLoading.setVisibility(View.VISIBLE);
    }

    private void openDetail(Report report) {
        Intent intent = new Intent(this, ReportDetailActivity.class);
        intent.putExtra("reportId", report.id);
        startActivity(intent);
    }

    private void setCommunityMode(boolean community) {
        if (communityMode == community) return;
        communityMode = community;
        allReports.clear();
        shownReports.clear();
        updateScopeUi();
        progressLoading.setVisibility(View.VISIBLE);
        stopListening();
        startListening();
    }

    private void updateScopeUi() {
        tvHeaderTitle.setText(communityMode ? R.string.reports_community_title : R.string.mes_signalements);
        tvHeaderSubtitle.setText(communityMode ? R.string.reports_community_subtitle
                : R.string.suivez_vos_contributions_environnementales);
        tvReportsCountLabel.setText(communityMode ? R.string.reports_community_count_label
                : R.string.signalements_enregistr_s);
        rv.setAdapter(communityMode ? communityAdapter : adapter);
    }

    @Override
    protected void onStart() {
        super.onStart();
        startListening();
    }

    @Override
    protected void onResume() {
        super.onResume();
        SessionGuard.check(this);
    }

    @Override
    protected void onStop() {
        stopListening();
        super.onStop();
    }

    private void openReportForm() {
        startActivity(new Intent(this, ReportActivity.class));
    }

    // =========================================================
    // TEMPS RÉEL
    // =========================================================

    private void startListening() {
        if (mAuth.getCurrentUser() == null) {
            SessionGuard.goToLogin(this, false);
            return;
        }
        if (reportsListener != null) return;

        String uid = mAuth.getCurrentUser().getUid();
        com.google.firebase.firestore.Query q = communityMode
                ? db.collection("reports")
                : db.collection("reports").whereEqualTo("userId", uid);
        reportsListener = q.addSnapshotListener((query, error) -> {
                    progressLoading.setVisibility(View.GONE);
                    swipeRefresh.setRefreshing(false);

                    if (error != null || query == null) {
                        if (error != null && !FirebaseErrors.shouldIgnore(this)) {
                            android.widget.Toast.makeText(this,
                                    FirebaseErrors.message(this, error),
                                    android.widget.Toast.LENGTH_LONG).show();
                        }
                        return;
                    }

                    allReports.clear();
                    for (DocumentSnapshot doc : query.getDocuments()) {
                        try {
                            Report report = doc.toObject(Report.class);
                            if (report == null) continue;
                            report.id = doc.getId();
                            Timestamp ts = doc.getTimestamp("createdAt");
                            report.createdAtMillis = ts != null ? ts.toDate().getTime() : 0L;
                            allReports.add(report);
                        } catch (Exception ex) {
                            android.util.Log.e("MY_REPORTS", "Conversion " + doc.getId(), ex);
                        }
                    }
                    // Plus récent → plus ancien
                    allReports.sort((a, b) -> Long.compare(b.createdAtMillis, a.createdAtMillis));

                    tvReportsCount.setText(String.valueOf(allReports.size()));
                    rebuildCategoryChips();
                    applyFilters();
                });
    }

    private void stopListening() {
        if (reportsListener != null) {
            reportsListener.remove();
            reportsListener = null;
        }
    }

    // =========================================================
    // FILTRES
    // =========================================================

    /** Crée une puce par catégorie trouvée dans les signalements (+ « Toutes »). */
    private void rebuildCategoryChips() {
        TreeSet<String> categories = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Report r : allReports) {
            if (r.category != null && !r.category.trim().isEmpty()) categories.add(r.category.trim());
        }
        if (!ALL.equals(selectedCategory) && !categories.contains(selectedCategory)) {
            selectedCategory = ALL;
        }

        chipGroupCategory.setOnCheckedStateChangeListener(null);
        chipGroupCategory.removeAllViews();
        addCategoryChip(getString(R.string.filter_category_all), ALL);
        for (String c : categories) addCategoryChip(c, c);
        chipGroupCategory.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            Chip chip = group.findViewById(ids.get(0));
            selectedCategory = chip != null && chip.getTag() != null ? (String) chip.getTag() : ALL;
            applyFilters();
        });
    }

    private void addCategoryChip(String label, String value) {
        Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_filter_chip, chipGroupCategory, false);
        chip.setId(View.generateViewId());
        chip.setText(label);
        chip.setTag(value);
        chipGroupCategory.addView(chip);
        if (value.equals(selectedCategory)) chip.setChecked(true);
    }

    private long dateLimitMillis() {
        int checked = chipGroupDate.getCheckedChipId();
        Calendar c = Calendar.getInstance();
        if (checked == R.id.chipDate7) {
            c.add(Calendar.DAY_OF_YEAR, -7);
            return c.getTimeInMillis();
        }
        if (checked == R.id.chipDate30) {
            c.add(Calendar.DAY_OF_YEAR, -30);
            return c.getTimeInMillis();
        }
        if (checked == R.id.chipDateYear) {
            c.set(Calendar.DAY_OF_YEAR, 1);
            c.set(Calendar.HOUR_OF_DAY, 0);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            return c.getTimeInMillis();
        }
        return 0L;
    }

    /** Statut choisi (null = tous). */
    private String selectedStatus() {
        int id = chipGroupStatus.getCheckedChipId();
        if (id == R.id.chipStatusSubmitted) return StatusUtils.SOUMIS;
        if (id == R.id.chipStatusReview) return StatusUtils.EN_EXAMEN;
        if (id == R.id.chipStatusProgress) return StatusUtils.EN_COURS;
        if (id == R.id.chipStatusResolved) return StatusUtils.RESOLU;
        if (id == R.id.chipStatusRefused) return StatusUtils.REFUSE;
        return null;
    }

    private void applyFilters() {
        long limit = dateLimitMillis();
        String status = selectedStatus();
        shownReports.clear();
        for (Report r : allReports) {
            boolean categoryOk = ALL.equals(selectedCategory)
                    || (r.category != null && r.category.trim().equalsIgnoreCase(selectedCategory));
            boolean dateOk = limit == 0L || r.createdAtMillis >= limit;
            boolean statusOk = status == null || status.equals(StatusUtils.normalize(r.status));
            if (categoryOk && dateOk && statusOk) shownReports.add(r);
        }
        if (communityMode) communityAdapter.notifyDataSetChanged();
        else adapter.notifyDataSetChanged();

        boolean filtered = !ALL.equals(selectedCategory) || limit != 0L || status != null;
        btnResetFilters.setVisibility(filtered ? View.VISIBLE : View.GONE);
        tvFilterSummary.setText(filtered
                ? getString(R.string.filter_result_count, shownReports.size(), allReports.size())
                : getString(R.string.filter_title));

        boolean empty = shownReports.isEmpty();
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        rv.setVisibility(empty ? View.GONE : View.VISIBLE);

        if (empty && !allReports.isEmpty()) {
            // Des signalements existent mais aucun ne correspond aux filtres
            tvEmptyTitle.setText(R.string.filter_empty_title);
            tvEmptyMessage.setText(R.string.filter_empty_message);
            btnEmptyAdd.setVisibility(View.GONE);
        } else if (communityMode) {
            tvEmptyTitle.setText(R.string.aucun_signalement);
            tvEmptyMessage.setText(R.string.reports_community_empty);
            btnEmptyAdd.setVisibility(View.VISIBLE);
        } else {
            tvEmptyTitle.setText(R.string.aucun_signalement);
            tvEmptyMessage.setText(R.string.vous_n_avez_pas_encore_effectu_de_signalement_nappuyez_sur_pour_contribuer_un_environnement_plus_propre);
            btnEmptyAdd.setVisibility(View.VISIBLE);
        }
    }
}
