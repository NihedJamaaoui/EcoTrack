
package tn.isims.tp.ecotrack.moderator;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import tn.isims.tp.ecotrack.ModeratorDashboardActivity;
import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.adapters.ModeratorReportAdapter;
import tn.isims.tp.ecotrack.models.Report;
import tn.isims.tp.ecotrack.repositories.ReportRepository;

public class ModeratorReportsActivity extends AppCompatActivity {

    // =========================================================
    // VIEWS
    // =========================================================

    private AutoCompleteTextView spStatus;
    private AutoCompleteTextView spCategory;
    private AutoCompleteTextView spDate;
    private AutoCompleteTextView spSort;

    private RecyclerView rvReports;
    private SwipeRefreshLayout swipeRefresh;
    private ProgressBar progressReports;
    private LinearLayout layoutReportsEmpty;

    private TextView tvResultCount;
    private TextView tvActiveFilters;
    private TextView btnResetFilters;

    private TextInputEditText searchInput;

    // =========================================================
    // DATA
    // =========================================================

    private ModeratorReportAdapter adapter;
    private ReportRepository repository;

    private List<Report> currentReports = new ArrayList<>();

    // =========================================================
    // FILTER VALUES
    // =========================================================

    private String selectedStatus = "TOUS";
    private String selectedCategory = "TOUTES";
    private String selectedDate = "TOUTES";
    private String selectedSort = "RECENTS";
    private String currentSearch = "";

    private boolean initializing = true;

    // Empêche les anciens chargements de remplacer les plus récents
    private int loadRequestId = 0;

    // =========================================================
    // ACTIVITY
    // =========================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_moderator_reports);

        initializeViews();
        initializeRecyclerView();
        initializeFilters();
        initializeListeners();

        repository = new ReportRepository();

        updateActiveFilters();

        loadReports();
    }

    // =========================================================
    // INITIALIZE VIEWS
    // =========================================================

    private void initializeViews() {

        spStatus = findViewById(R.id.spStatus);
        spCategory = findViewById(R.id.spCategory);
        spDate = findViewById(R.id.spDate);
        spSort = findViewById(R.id.spSort);

        rvReports = findViewById(R.id.rvModeratorReports);
        swipeRefresh = findViewById(R.id.swipeReports);
        progressReports = findViewById(R.id.progressReports);
        layoutReportsEmpty = findViewById(R.id.layoutReportsEmpty);

        tvResultCount = findViewById(R.id.tvResultCount);
        tvActiveFilters = findViewById(R.id.tvActiveFilters);
        btnResetFilters = findViewById(R.id.btnResetFilters);

        searchInput = findViewById(R.id.etReportSearch);
    }

    // =========================================================
    // RECYCLER VIEW
    // =========================================================

    private void initializeRecyclerView() {

        rvReports.setLayoutManager(
                new LinearLayoutManager(this)
        );

        adapter = new ModeratorReportAdapter(
                new ArrayList<>(),
                this::openReportDetail
        );

        rvReports.setAdapter(adapter);
    }

    // =========================================================
    // FILTER INITIALIZATION
    // =========================================================

    private void initializeFilters() {

        initializing = true;

        // -----------------------------------------------------
        // STATUS OPTIONS
        // -----------------------------------------------------

        String[] statuses = {
                "Tous les statuts",
                "Soumis",
                "En examen",
                "En cours",
                "Résolus"
        };

        ArrayAdapter<String> statusAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        statuses
                );

        spStatus.setAdapter(statusAdapter);

        // -----------------------------------------------------
        // DATE OPTIONS
        // -----------------------------------------------------

        String[] dates = {
                "Toutes les dates",
                "Aujourd'hui",
                "7 derniers jours",
                "30 derniers jours"
        };

        ArrayAdapter<String> dateAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        dates
                );

        spDate.setAdapter(dateAdapter);

        // -----------------------------------------------------
        // SORT OPTIONS
        // -----------------------------------------------------

        String[] sorts = {
                "Plus récents",
                "Plus anciens"
        };

        ArrayAdapter<String> sortAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        sorts
                );

        spSort.setAdapter(sortAdapter);

        // -----------------------------------------------------
        // CATEGORY
        // -----------------------------------------------------

        updateCategoryDropdown();

        // -----------------------------------------------------
        // DEFAULT VALUES
        // -----------------------------------------------------

        spStatus.setText(statuses[0], false);
        spCategory.setText("Toutes catégories", false);
        spDate.setText(dates[0], false);
        spSort.setText(sorts[0], false);

        initializing = false;
    }

    // =========================================================
    // CATEGORY DROPDOWN
    // =========================================================

    private void updateCategoryDropdown() {

        Set<String> categories = new LinkedHashSet<>();

        for (Report report : currentReports) {

            if (report != null
                    && report.category != null
                    && !report.category.trim().isEmpty()) {

                categories.add(report.category.trim());
            }
        }

        List<String> categoryOptions = new ArrayList<>();

        categoryOptions.add("Toutes catégories");
        categoryOptions.addAll(categories);

        ArrayAdapter<String> categoryAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        categoryOptions
                );

        spCategory.setAdapter(categoryAdapter);

        // Si la catégorie actuelle existe encore, la conserver
        boolean categoryExists =
                "TOUTES".equals(selectedCategory);

        for (String category : categories) {

            if (category.equalsIgnoreCase(selectedCategory)) {
                categoryExists = true;
                break;
            }
        }

        if (!categoryExists) {
            selectedCategory = "TOUTES";
        }

        if ("TOUTES".equals(selectedCategory)) {

            spCategory.setText(
                    "Toutes catégories",
                    false
            );

        } else {

            spCategory.setText(
                    selectedCategory,
                    false
            );
        }
    }

    // =========================================================
    // LISTENERS
    // =========================================================

    private void initializeListeners() {

        // -----------------------------------------------------
        // STATUS
        // -----------------------------------------------------

        spStatus.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (initializing) {
                        return;
                    }

                    switch (position) {

                        case 1:
                            selectedStatus = "SOUMIS";
                            break;

                        case 2:
                            selectedStatus = "EN_EXAMEN";
                            break;

                        case 3:
                            selectedStatus = "EN_COURS";
                            break;

                        case 4:
                            selectedStatus = "RESOLU";
                            break;

                        default:
                            selectedStatus = "TOUS";
                            break;
                    }

                    // Filtrage local uniquement
                    adapter.setStatusFilter(selectedStatus);

                    updateUI();
                    updateActiveFilters();
                }
        );

        // -----------------------------------------------------
        // CATEGORY
        // -----------------------------------------------------

        spCategory.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (initializing) {
                        return;
                    }

                    if (position == 0) {

                        selectedCategory = "TOUTES";

                    } else {

                        selectedCategory =
                                parent.getItemAtPosition(position)
                                        .toString();
                    }

                    adapter.setCategory(selectedCategory);

                    updateUI();
                    updateActiveFilters();
                }
        );

        // -----------------------------------------------------
        // DATE
        // -----------------------------------------------------

        spDate.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (initializing) {
                        return;
                    }

                    switch (position) {

                        case 1:
                            selectedDate = "AUJOURDHUI";
                            break;

                        case 2:
                            selectedDate = "7_JOURS";
                            break;

                        case 3:
                            selectedDate = "30_JOURS";
                            break;

                        default:
                            selectedDate = "TOUTES";
                            break;
                    }

                    adapter.setDateFilter(selectedDate);

                    updateUI();
                    updateActiveFilters();
                }
        );

        // -----------------------------------------------------
        // SORT
        // -----------------------------------------------------

        spSort.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (initializing) {
                        return;
                    }

                    selectedSort = position == 1
                            ? "PLUS_ANCIENS"
                            : "RECENTS";

                    adapter.setSort(selectedSort);

                    updateUI();
                    updateActiveFilters();
                }
        );

        // -----------------------------------------------------
        // SEARCH
        // -----------------------------------------------------

        searchInput.addTextChangedListener(
                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(
                            CharSequence s,
                            int start,
                            int count,
                            int after) {
                    }

                    @Override
                    public void onTextChanged(
                            CharSequence s,
                            int start,
                            int before,
                            int count) {

                        currentSearch = s == null
                                ? ""
                                : s.toString();

                        adapter.setSearchQuery(currentSearch);

                        updateUI();
                        updateActiveFilters();
                    }

                    @Override
                    public void afterTextChanged(Editable s) {
                    }
                }
        );

        // -----------------------------------------------------
        // RESET FILTERS
        // -----------------------------------------------------

        btnResetFilters.setOnClickListener(
                v -> resetFilters()
        );

        // -----------------------------------------------------
        // REFRESH
        // -----------------------------------------------------

        swipeRefresh.setOnRefreshListener(
                this::loadReports
        );

        // -----------------------------------------------------
        // BOTTOM NAVIGATION
        // -----------------------------------------------------

        BottomNavigationView bottomNavigation =
                findViewById(R.id.bottomNavigation);

        bottomNavigation.setSelectedItemId(
                R.id.nav_reports
        );

        bottomNavigation.setOnItemSelectedListener(item -> {

            int id = item.getItemId();

            if (id == R.id.nav_dashboard) {

                startActivity(
                        new Intent(
                                ModeratorReportsActivity.this,
                                ModeratorDashboardActivity.class
                        )
                );

                finish();

                return true;

            } else if (id == R.id.nav_reports) {

                return true;

            } else if (id == R.id.nav_analytics) {

                startActivity(
                        new Intent(
                                ModeratorReportsActivity.this,
                                ModeratorAnalyticsActivity.class
                        )
                );

                finish();

                return true;
            }

            return false;
        });
    }

    // =========================================================
    // LOAD REPORTS
    // =========================================================

    private void loadReports() {

        if (repository == null) {
            repository = new ReportRepository();
        }

        final int requestId = ++loadRequestId;

        progressReports.setVisibility(View.VISIBLE);

        // Pendant le chargement
        if (currentReports.isEmpty()) {
            layoutReportsEmpty.setVisibility(View.GONE);
        }

        repository.getReports(
                "TOUS",
                new ReportRepository.ReportsCallback() {

                    @Override
                    public void onSuccess(List<Report> reports) {

                        // Ignorer les anciens appels
                        if (requestId != loadRequestId) {
                            return;
                        }

                        currentReports = reports != null
                                ? new ArrayList<>(reports)
                                : new ArrayList<>();

                        // Mise à jour des données
                        adapter.updateReports(currentReports);

                        // Appliquer les filtres actuels
                        adapter.setStatusFilter(selectedStatus);
                        adapter.setCategory(selectedCategory);
                        adapter.setDateFilter(selectedDate);
                        adapter.setSort(selectedSort);
                        adapter.setSearchQuery(currentSearch);

                        // Mise à jour catégories
                        updateCategoryDropdown();

                        updateUI();
                        updateActiveFilters();

                        progressReports.setVisibility(View.GONE);
                        swipeRefresh.setRefreshing(false);
                    }

                    @Override
                    public void onError(Exception error) {

                        // Ignorer les anciens appels
                        if (requestId != loadRequestId) {
                            return;
                        }

                        // Ne jamais garder les anciennes données
                        currentReports.clear();

                        adapter.updateReports(currentReports);

                        adapter.setStatusFilter(selectedStatus);
                        adapter.setCategory(selectedCategory);
                        adapter.setDateFilter(selectedDate);
                        adapter.setSort(selectedSort);
                        adapter.setSearchQuery(currentSearch);

                        updateCategoryDropdown();

                        updateUI();
                        updateActiveFilters();

                        progressReports.setVisibility(View.GONE);
                        swipeRefresh.setRefreshing(false);

                        Toast.makeText(
                                ModeratorReportsActivity.this,
                                "Erreur de chargement : "
                                        + error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );
    }

    // =========================================================
    // UPDATE UI
    // =========================================================

    private void updateUI() {

        int count = adapter.getFilteredCount();

        tvResultCount.setText(
                count + (count > 1
                        ? " signalements"
                        : " signalement")
        );

        if (count == 0) {

            layoutReportsEmpty.setVisibility(View.VISIBLE);
            rvReports.setVisibility(View.GONE);

        } else {

            layoutReportsEmpty.setVisibility(View.GONE);
            rvReports.setVisibility(View.VISIBLE);
        }
    }

    // =========================================================
    // ACTIVE FILTERS SUMMARY
    // =========================================================

    private void updateActiveFilters() {

        List<String> active = new ArrayList<>();

        if (!"TOUS".equals(selectedStatus)) {
            active.add("Statut");
        }

        if (!"TOUTES".equals(selectedCategory)) {
            active.add("Catégorie");
        }

        if (!"TOUTES".equals(selectedDate)) {
            active.add("Date");
        }

        if (!"RECENTS".equals(selectedSort)) {
            active.add("Tri");
        }

        if (currentSearch != null
                && !currentSearch.trim().isEmpty()) {

            active.add("Recherche");
        }

        if (active.isEmpty()) {

            tvActiveFilters.setText(
                    "Tous les signalements • Plus récents"
            );

        } else {

            tvActiveFilters.setText(
                    active.size()
                            + " filtre(s) actif(s) : "
                            + android.text.TextUtils.join(
                            ", ",
                            active
                    )
            );
        }
    }

    // =========================================================
    // RESET FILTERS
    // =========================================================

    private void resetFilters() {

        selectedStatus = "TOUS";
        selectedCategory = "TOUTES";
        selectedDate = "TOUTES";
        selectedSort = "RECENTS";
        currentSearch = "";

        // Affichage des valeurs par défaut
        spStatus.setText("Tous les statuts", false);
        spCategory.setText("Toutes catégories", false);
        spDate.setText("Toutes les dates", false);
        spSort.setText("Plus récents", false);

        // Effacer la recherche
        searchInput.setText("");

        // Réinitialiser l'Adapter
        adapter.setSearchQuery("");
        adapter.setStatusFilter("TOUS");
        adapter.setCategory("TOUTES");
        adapter.setDateFilter("TOUTES");
        adapter.setSort("RECENTS");

        updateUI();
        updateActiveFilters();

        // Pas besoin de recharger Firestore
    }

    // =========================================================
    // OPEN REPORT DETAIL
    // =========================================================

    private void openReportDetail(Report report) {

        if (report == null || report.id == null) {
            return;
        }

        Intent intent = new Intent(
                this,
                ModeratorReportDetailActivity.class
        );

        intent.putExtra(
                "reportId",
                report.id
        );

        startActivity(intent);
    }
}
