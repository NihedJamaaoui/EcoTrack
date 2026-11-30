package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import tn.isims.tp.ecotrack.adapters.MyReportAdapter;
import tn.isims.tp.ecotrack.models.Report;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class MyReportsActivity extends AppCompatActivity {

    // Firebase
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;

    // UI
    private RecyclerView rv;
    private SwipeRefreshLayout swipeRefresh;
    private LinearLayout tvEmpty;
    private ProgressBar progressLoading;
    private TextView tvReportsCount;

    // Adapter et liste des rapports
    private MyReportAdapter adapter;
    private final List<Report> reports = new ArrayList<>();

    // Permet de savoir si le premier chargement est terminé
    private boolean firstLoad = true;

    // =========================================================
    // ON CREATE
    // =========================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_my_reports);

        // Initialisation Firebase
        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        // Initialisation des composants UI
        rv = findViewById(R.id.rvMyReports);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        tvEmpty = findViewById(R.id.tvEmpty);
        progressLoading = findViewById(R.id.progressLoading);
        tvReportsCount = findViewById(R.id.tvReportsCount);

        FloatingActionButton fabAdd = findViewById(R.id.fabAdd);

        // Bouton retour
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // Ajouter un signalement
        fabAdd.setOnClickListener(v -> openReportForm());

        // Bouton de l'état vide
        findViewById(R.id.btnEmptyAdd)
                .setOnClickListener(v -> openReportForm());

        // Configuration du SwipeRefresh
        swipeRefresh.setColorSchemeResources(R.color.green_primary);
        swipeRefresh.setProgressBackgroundColorSchemeResource(R.color.white);

        // =====================================================
        // ADAPTER
        // =====================================================

        adapter = new MyReportAdapter(reports, report -> {

            Intent intent = new Intent(
                    MyReportsActivity.this,
                    ReportDetailActivity.class
            );

            intent.putExtra("reportId", report.id);

            startActivity(intent);
        });

        // RecyclerView
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        // Animation d'apparition
        rv.setAlpha(0f);

        rv.animate()
                .alpha(1f)
                .setDuration(450)
                .setInterpolator(new DecelerateInterpolator())
                .start();

        // Actualisation avec Swipe
        swipeRefresh.setOnRefreshListener(this::loadReports);

        // Premier chargement
        loadReports();
    }

    // =========================================================
    // OUVRIR LE FORMULAIRE
    // =========================================================

    private void openReportForm() {

        Intent intent = new Intent(
                MyReportsActivity.this,
                ReportActivity.class
        );

        startActivity(intent);
    }

    // =========================================================
    // RECHARGER LORSQU'ON REVIENT À LA PAGE
    // =========================================================

    @Override
    protected void onResume() {
        super.onResume();

        // Éviter un double chargement lors de la première ouverture
        if (!firstLoad) {
            loadReports();
        }
    }

    // =========================================================
    // CHARGEMENT DES SIGNALEMENTS
    // =========================================================

    private void loadReports() {

        // -----------------------------------------------------
        // 1. Vérifier l'utilisateur connecté
        // -----------------------------------------------------

        if (mAuth.getCurrentUser() == null) {

            progressLoading.setVisibility(View.GONE);
            swipeRefresh.setRefreshing(false);

            Toast.makeText(
                    this,
                    "Veuillez vous connecter.",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return;
        }

        // -----------------------------------------------------
        // 2. Afficher le chargement
        // -----------------------------------------------------

        if (reports.isEmpty() && !swipeRefresh.isRefreshing()) {
            progressLoading.setVisibility(View.VISIBLE);
        }

        // -----------------------------------------------------
        // 3. Récupérer l'UID de l'utilisateur connecté
        // -----------------------------------------------------

        String uid = mAuth.getCurrentUser().getUid();

        android.util.Log.d(
                "MY_REPORTS",
                "UID utilisateur connecté : " + uid
        );

        // -----------------------------------------------------
        // 4. Requête Firestore
        // -----------------------------------------------------

        db.collection("reports")
                .whereEqualTo("userId", uid)
                .get()

                // ------------------------------------------------
                // SUCCESS
                // ------------------------------------------------
                .addOnSuccessListener(query -> {

                    reports.clear();

                    android.util.Log.d(
                            "MY_REPORTS",
                            "Nombre de documents trouvés : "
                                    + query.size()
                    );

                    // ------------------------------------------------
                    // 5. Parcourir les documents
                    // ------------------------------------------------

                    for (QueryDocumentSnapshot doc : query) {

                        try {

                            Report report = doc.toObject(Report.class);

                            // ID Firestore du rapport
                            report.id = doc.getId();

                            // ------------------------------------------------
                            // 6. Convertir la date en millisecondes
                            // ------------------------------------------------

                            if (report.createdAt != null) {

                                report.createdAtMillis =
                                        report.createdAt.toDate().getTime();

                            } else {

                                // Si la date n'existe pas
                                report.createdAtMillis = 0;
                            }

                            // Ajouter le rapport à la liste
                            reports.add(report);

                            android.util.Log.d(
                                    "MY_REPORTS",
                                    "Rapport chargé : " + doc.getId()
                            );

                        } catch (Exception ex) {

                            android.util.Log.e(
                                    "MY_REPORTS",
                                    "Erreur conversion document "
                                            + doc.getId(),
                                    ex
                            );
                        }
                    }

                    // ------------------------------------------------
                    // 7. Trier les rapports par date
                    // ------------------------------------------------

                    // Plus récent -> plus ancien
                    reports.sort((report1, report2) ->
                            Long.compare(
                                    report2.createdAtMillis,
                                    report1.createdAtMillis
                            )
                    );

                    // ------------------------------------------------
                    // 8. Actualiser le RecyclerView
                    // ------------------------------------------------

                    adapter.notifyDataSetChanged();

                    // ------------------------------------------------
                    // 9. Actualiser le compteur
                    // ------------------------------------------------

                    tvReportsCount.setText(
                            String.valueOf(reports.size())
                    );

                    // ------------------------------------------------
                    // 10. Gérer l'état vide
                    // ------------------------------------------------

                    boolean empty = reports.isEmpty();

                    if (empty) {

                        tvEmpty.setVisibility(View.VISIBLE);
                        rv.setVisibility(View.GONE);

                    } else {

                        tvEmpty.setVisibility(View.GONE);
                        rv.setVisibility(View.VISIBLE);
                    }

                    // ------------------------------------------------
                    // 11. Terminer le chargement
                    // ------------------------------------------------

                    progressLoading.setVisibility(View.GONE);
                    swipeRefresh.setRefreshing(false);

                    // Le premier chargement est terminé
                    firstLoad = false;

                    android.util.Log.d(
                            "MY_REPORTS",
                            "Chargement terminé. Total : "
                                    + reports.size()
                    );

                })

                // ------------------------------------------------
                // FAILURE
                // ------------------------------------------------
                .addOnFailureListener(e -> {

                    progressLoading.setVisibility(View.GONE);
                    swipeRefresh.setRefreshing(false);

                    android.util.Log.e(
                            "FIRESTORE_ERROR",
                            "Erreur de chargement des signalements",
                            e
                    );

                    Toast.makeText(
                            MyReportsActivity.this,
                            "Erreur de chargement : "
                                    + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }
}