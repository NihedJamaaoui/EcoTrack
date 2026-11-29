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
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class MyReportsActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private FirebaseAuth mAuth;

    private RecyclerView rv;
    private SwipeRefreshLayout swipeRefresh;
    private LinearLayout tvEmpty;
    private ProgressBar progressLoading;
    private TextView tvReportsCount;

    private MyReportAdapter adapter;
    private final List<Report> reports = new ArrayList<>();

    private boolean firstLoad = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_reports);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        rv = findViewById(R.id.rvMyReports);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        tvEmpty = findViewById(R.id.tvEmpty);
        progressLoading = findViewById(R.id.progressLoading);
        tvReportsCount = findViewById(R.id.tvReportsCount);

        FloatingActionButton fabAdd = findViewById(R.id.fabAdd);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        fabAdd.setOnClickListener(v -> openReportForm());

        findViewById(R.id.btnEmptyAdd).setOnClickListener(v -> openReportForm());

        swipeRefresh.setColorSchemeResources(R.color.green_primary);
        swipeRefresh.setProgressBackgroundColorSchemeResource(R.color.white);

        adapter = new MyReportAdapter(reports, report -> {
            Intent intent = new Intent(this, ReportDetailActivity.class);
            intent.putExtra("reportId", report.id);
            startActivity(intent);
        });

        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        // Smooth list animation
        rv.setAlpha(0f);
        rv.animate()
                .alpha(1f)
                .setDuration(450)
                .setInterpolator(new DecelerateInterpolator())
                .start();

        swipeRefresh.setOnRefreshListener(this::loadReports);

        loadReports();
    }

    private void openReportForm() {
        Intent intent = new Intent(this, ReportActivity.class);
        startActivity(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Refresh after returning from ReportActivity or ReportDetailActivity.
        if (!firstLoad) {
            loadReports();
        }
    }

    private void loadReports() {

        if (mAuth.getCurrentUser() == null) {
            progressLoading.setVisibility(View.GONE);
            swipeRefresh.setRefreshing(false);
            Toast.makeText(this,
                    "Veuillez vous connecter.",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        if (reports.isEmpty() && !swipeRefresh.isRefreshing()) {
            progressLoading.setVisibility(View.VISIBLE);
        }

        String uid = mAuth.getCurrentUser().getUid();

        db.collection("reports")
                .whereEqualTo("userId", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(query -> {

                    reports.clear();

                    for (QueryDocumentSnapshot doc : query) {

                        Report report = doc.toObject(Report.class);
                        report.id = doc.getId();

                        if (report.createdAt != null) {
                            report.createdAtMillis =
                                    report.createdAt.toDate().getTime();
                        }

                        reports.add(report);
                    }

                    adapter.notifyDataSetChanged();

                    tvReportsCount.setText(String.valueOf(reports.size()));

                    boolean empty = reports.isEmpty();

                    tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
                    rv.setVisibility(empty ? View.GONE : View.VISIBLE);

                    progressLoading.setVisibility(View.GONE);
                    swipeRefresh.setRefreshing(false);

                    firstLoad = false;
                })
                .addOnFailureListener(e -> {

                    progressLoading.setVisibility(View.GONE);
                    swipeRefresh.setRefreshing(false);

                    android.util.Log.e(
                            "FIRESTORE_ERROR",
                            "Erreur chargement signalements",
                            e
                    );

                    Toast.makeText(this,
                            "Erreur de chargement : " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
}