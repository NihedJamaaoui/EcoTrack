package tn.isims.tp.ecotrack.moderator;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.adapters.ReportRowAdapter;
import tn.isims.tp.ecotrack.models.Report;
import tn.isims.tp.ecotrack.utils.EdgeToEdge;
import tn.isims.tp.ecotrack.utils.FirebaseErrors;
import tn.isims.tp.ecotrack.utils.ModeratorNav;
import tn.isims.tp.ecotrack.utils.StatusUtils;

/**
 * File des signalements du modérateur — temps réel.
 * Recherche + filtres (statut, date, catégorie) + tri. Extra optionnel "status" pour ouvrir déjà filtré.
 */
public class ModeratorReportsActivity extends AppCompatActivity {

    private static final String ALL = "__ALL__";

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final List<Report> allReports = new ArrayList<>();
    private final List<Report> shown = new ArrayList<>();
    private ReportRowAdapter adapter;
    private ListenerRegistration listener;

    private EditText etSearch;
    private View btnClearSearch, layoutEmpty;
    private TextView tvSubtitle, tvResultCount;
    private ChipGroup chipGroupStatus, chipGroupDate, chipGroupCategory;
    private MaterialButton btnSort, btnReset;
    private ProgressBar progress;
    private SwipeRefreshLayout swipe;
    private BottomNavigationView bottomNavigation;

    private String selectedCategory = ALL;
    private boolean oldestFirst = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_moderator_reports);
        EdgeToEdge.apply(this, findViewById(R.id.reportsHeader), null);

        etSearch = findViewById(R.id.etReportSearch);
        btnClearSearch = findViewById(R.id.btnClearSearch);
        layoutEmpty = findViewById(R.id.layoutReportsEmpty);
        tvSubtitle = findViewById(R.id.tvReportsSubtitle);
        tvResultCount = findViewById(R.id.tvResultCount);
        chipGroupStatus = findViewById(R.id.chipGroupStatus);
        chipGroupDate = findViewById(R.id.chipGroupDate);
        chipGroupCategory = findViewById(R.id.chipGroupCategory);
        btnSort = findViewById(R.id.btnSort);
        btnReset = findViewById(R.id.btnResetFilters);
        progress = findViewById(R.id.progressReports);
        swipe = findViewById(R.id.swipeReports);
        bottomNavigation = findViewById(R.id.bottomNavigation);

        RecyclerView rv = findViewById(R.id.rvModeratorReports);
        adapter = new ReportRowAdapter(shown, true, r -> {
            Intent intent = new Intent(this, ModeratorReportDetailActivity.class);
            intent.putExtra("reportId", r.id);
            startActivity(intent);
        });
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        // Ouverture déjà filtrée depuis le tableau de bord
        String initialStatus = getIntent().getStringExtra("status");
        if (initialStatus != null) chipGroupStatus.check(chipForStatus(initialStatus));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                btnClearSearch.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                applyFilters();
            }
        });
        btnClearSearch.setOnClickListener(v -> etSearch.setText(""));
        chipGroupStatus.setOnCheckedStateChangeListener((g, ids) -> applyFilters());
        chipGroupDate.setOnCheckedStateChangeListener((g, ids) -> applyFilters());
        btnSort.setOnClickListener(v -> {
            oldestFirst = !oldestFirst;
            btnSort.setText(oldestFirst ? R.string.mod_sort_oldest : R.string.mod_sort_recent);
            applyFilters();
        });
        btnReset.setOnClickListener(v -> {
            etSearch.setText("");
            chipGroupStatus.check(R.id.chipStatusAll);
            chipGroupDate.check(R.id.chipDateAll);
            selectedCategory = ALL;
            oldestFirst = false;
            btnSort.setText(R.string.mod_sort_recent);
            rebuildCategories();
            applyFilters();
        });

        swipe.setColorSchemeResources(R.color.green_primary);
        swipe.setOnRefreshListener(() -> { stopListening(); startListening(); });

        ModeratorNav.setup(this, bottomNavigation, R.id.nav_reports);
        rebuildCategories();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        String status = intent.getStringExtra("status");
        if (status != null) chipGroupStatus.check(chipForStatus(status));
    }

    @Override protected void onStart() { super.onStart(); startListening(); }

    @Override
    protected void onResume() {
        super.onResume();
        ModeratorNav.reselect(bottomNavigation, R.id.nav_reports);
    }

    @Override protected void onStop() { stopListening(); super.onStop(); }

    private void startListening() {
        if (listener != null) return;
        listener = db.collection("reports").addSnapshotListener((snap, e) -> {
            progress.setVisibility(View.GONE);
            swipe.setRefreshing(false);
            if (e != null) {
                // Pas de message après une déconnexion ou à la fermeture de l'écran
                if (!FirebaseErrors.shouldIgnore(this)) {
                    Toast.makeText(this, FirebaseErrors.message(this, e), Toast.LENGTH_LONG).show();
                }
                return;
            }
            if (snap == null) return;
            allReports.clear();
            int news = 0;
            for (DocumentSnapshot d : snap.getDocuments()) {
                Report r = d.toObject(Report.class);
                if (r == null) continue;
                r.id = d.getId();
                Timestamp ts = d.getTimestamp("createdAt");
                r.createdAtMillis = ts != null ? ts.toDate().getTime() : 0L;
                if (StatusUtils.SOUMIS.equals(StatusUtils.normalize(r.status))) news++;
                allReports.add(r);
            }
            tvSubtitle.setText(getString(R.string.mod_reports_subtitle, allReports.size(), news));
            rebuildCategories();
            applyFilters();
        });
    }

    private void stopListening() {
        if (listener != null) { listener.remove(); listener = null; }
    }

    // =========================================================
    // FILTRES
    // =========================================================

    private int chipForStatus(String status) {
        switch (StatusUtils.normalize(status)) {
            case StatusUtils.SOUMIS: return R.id.chipStatusNew;
            case StatusUtils.EN_EXAMEN: return R.id.chipStatusReview;
            case StatusUtils.EN_COURS: return R.id.chipStatusProgress;
            case StatusUtils.RESOLU: return R.id.chipStatusResolved;
            case StatusUtils.REFUSE: return R.id.chipStatusRefused;
            default: return R.id.chipStatusAll;
        }
    }

    private String selectedStatus() {
        int id = chipGroupStatus.getCheckedChipId();
        if (id == R.id.chipStatusNew) return StatusUtils.SOUMIS;
        if (id == R.id.chipStatusReview) return StatusUtils.EN_EXAMEN;
        if (id == R.id.chipStatusProgress) return StatusUtils.EN_COURS;
        if (id == R.id.chipStatusResolved) return StatusUtils.RESOLU;
        if (id == R.id.chipStatusRefused) return StatusUtils.REFUSE;
        return null;
    }

    private long dateLimit() {
        int id = chipGroupDate.getCheckedChipId();
        Calendar c = Calendar.getInstance();
        if (id == R.id.chipDateToday) {
            c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0);
            return c.getTimeInMillis();
        }
        if (id == R.id.chipDate7) { c.add(Calendar.DAY_OF_YEAR, -7); return c.getTimeInMillis(); }
        if (id == R.id.chipDate30) { c.add(Calendar.DAY_OF_YEAR, -30); return c.getTimeInMillis(); }
        return 0L;
    }

    private void rebuildCategories() {
        TreeSet<String> cats = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Report r : allReports) if (r.category != null && !r.category.trim().isEmpty()) cats.add(r.category.trim());
        if (!ALL.equals(selectedCategory) && !cats.contains(selectedCategory)) selectedCategory = ALL;

        chipGroupCategory.setOnCheckedStateChangeListener(null);
        chipGroupCategory.removeAllViews();
        addCategoryChip(getString(R.string.filter_category_all), ALL);
        for (String c : cats) addCategoryChip(c, c);
        chipGroupCategory.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            Chip chip = g.findViewById(ids.get(0));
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

    private void applyFilters() {
        String status = selectedStatus();
        long limit = dateLimit();
        String query = normalize(etSearch.getText() != null ? etSearch.getText().toString() : "");

        shown.clear();
        for (Report r : allReports) {
            if (status != null && !status.equals(StatusUtils.normalize(r.status))) continue;
            if (limit > 0 && r.createdAtMillis < limit) continue;
            if (!ALL.equals(selectedCategory)
                    && (r.category == null || !r.category.trim().equalsIgnoreCase(selectedCategory))) continue;
            if (!query.isEmpty()) {
                String hay = normalize((r.category == null ? "" : r.category) + " "
                        + (r.description == null ? "" : r.description) + " "
                        + StatusUtils.moderatorLabel(this, r.status));
                if (!hay.contains(query)) continue;
            }
            shown.add(r);
        }
        shown.sort((a, b) -> oldestFirst
                ? Long.compare(a.createdAtMillis, b.createdAtMillis)
                : Long.compare(b.createdAtMillis, a.createdAtMillis));
        adapter.notifyDataSetChanged();

        boolean filtered = status != null || limit > 0 || !ALL.equals(selectedCategory) || !query.isEmpty() || oldestFirst;
        btnReset.setVisibility(filtered ? View.VISIBLE : View.GONE);
        tvResultCount.setText(getString(R.string.filter_result_count, shown.size(), allReports.size()));
        layoutEmpty.setVisibility(shown.isEmpty() && progress.getVisibility() != View.VISIBLE ? View.VISIBLE : View.GONE);
    }

    /** Minuscules sans accents pour une recherche tolérante. */
    private static String normalize(String s) {
        String n = Normalizer.normalize(s.toLowerCase(Locale.ROOT).trim(), Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}", "");
    }
}
