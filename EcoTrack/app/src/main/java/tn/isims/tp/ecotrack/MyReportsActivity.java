package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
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
    private MyReportAdapter adapter;
    private final List<Report> reports = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_reports);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        FloatingActionButton fabAdd = findViewById(R.id.fabAdd);
        fabAdd.setOnClickListener(v ->
                startActivity(new Intent(this, ReportActivity.class)));

        rv = findViewById(R.id.rvMyReports);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        swipeRefresh.setColorSchemeResources(R.color.green_primary);
        tvEmpty = findViewById(R.id.tvEmpty);
        progressLoading = findViewById(R.id.progressLoading);

        adapter = new MyReportAdapter(reports, r -> {
            Intent i = new Intent(this, ReportDetailActivity.class);
            i.putExtra("reportId", r.id);
            startActivity(i);
        });
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        swipeRefresh.setOnRefreshListener(this::loadReports);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadReports();
    }

    private void loadReports() {
        if (mAuth.getCurrentUser() == null) return;
        progressLoading.setVisibility(reports.isEmpty() ? View.VISIBLE : View.GONE);

        db.collection("reports")
                .whereEqualTo("userId", mAuth.getCurrentUser().getUid())
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(query -> {
                    reports.clear();
                    for (QueryDocumentSnapshot doc : query) {
                        Report r = doc.toObject(Report.class);
                        r.id = doc.getId();
                        if (r.createdAt != null) {
                            r.createdAtMillis = r.createdAt.toDate().getTime();
                        }
                        reports.add(r);
                    }
                    adapter.notifyDataSetChanged();
                    progressLoading.setVisibility(View.GONE);
                    swipeRefresh.setRefreshing(false);
                    tvEmpty.setVisibility(reports.isEmpty() ? View.VISIBLE : View.GONE);
                })
                .addOnFailureListener(e -> {
                    progressLoading.setVisibility(View.GONE);
                    swipeRefresh.setRefreshing(false);
                    tvEmpty.setVisibility(View.VISIBLE);
                    android.util.Log.e("FIRESTORE_ERROR", "Erreur chargement signalements", e);
                    Toast.makeText(this, "Erreur : " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }
}