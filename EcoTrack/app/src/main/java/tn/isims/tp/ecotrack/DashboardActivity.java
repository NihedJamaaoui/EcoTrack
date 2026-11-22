package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import tn.isims.tp.ecotrack.utils.AnimationUtils;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import tn.isims.tp.ecotrack.models.Report;
import tn.isims.tp.ecotrack.models.User;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import tn.isims.tp.ecotrack.adapters.RecentReportAdapter;

public class DashboardActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private TextView tvUserName, tvGreeting, tvHeaderPoints, tvTotalPoints, tvTotalActions,
            tvWeeklyProgressLabel, tvEmptyReports;
    private LinearProgressIndicator progressWeekly;
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView rvRecentReports;
    private RecentReportAdapter adapter;
    private final List<Report> reports = new ArrayList<>();

    private MaterialCardView cardImpact;
    private View header;
    private LinearLayout actionsRow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        bindViews();
        setupRecycler();
        setupSwipe();
        setupBottomNav();
        playEntranceAnimations();
        loadUserData();
        loadRecentReports();
    }

    private void bindViews() {
        header = findViewById(R.id.header);
        cardImpact = findViewById(R.id.cardImpact);
        tvGreeting = findViewById(R.id.tvGreeting);
        tvUserName = findViewById(R.id.tvUserName);
        tvHeaderPoints = findViewById(R.id.tvHeaderPoints);
        tvTotalPoints = findViewById(R.id.tvTotalPoints);
        tvTotalActions = findViewById(R.id.tvTotalActions);
        tvWeeklyProgressLabel = findViewById(R.id.tvWeeklyProgressLabel);
        progressWeekly = findViewById(R.id.progressWeekly);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        rvRecentReports = findViewById(R.id.rvRecentReports);
        tvEmptyReports = findViewById(R.id.tvEmptyReports);
        actionsRow = findViewById(R.id.actionReport).getParent() instanceof android.widget.LinearLayout
                ? (android.widget.LinearLayout) findViewById(R.id.actionReport).getParent()
                : null;

        // Actions rapides
        findViewById(R.id.actionReport).setOnClickListener(v ->
                startActivity(new Intent(this, ReportActivity.class)));
        findViewById(R.id.actionMap).setOnClickListener(v ->
                startActivity(new Intent(this, RecyclingMapActivity.class)));
        findViewById(R.id.actionChallenge).setOnClickListener(v ->
                Toast.makeText(this, "Défis à venir", Toast.LENGTH_SHORT).show());
        findViewById(R.id.btnLogout).setOnClickListener(v -> showLogoutDialog());
    }

    private void setupRecycler() {
        adapter = new RecentReportAdapter(reports, r ->
                Toast.makeText(this, "Détail : " + r.category, Toast.LENGTH_SHORT).show());
        rvRecentReports.setLayoutManager(new LinearLayoutManager(this));
        rvRecentReports.setAdapter(adapter);
    }

    private void setupSwipe() {
        swipeRefresh.setOnRefreshListener(() -> {
            loadUserData();
            loadRecentReports();
        });
    }

    private void setupBottomNav() {
        BottomNavigationView nav = findViewById(R.id.bottomNav);
        nav.setOnItemSelectedListener(item -> {
            if (item.getItemId() == R.id.nav_home) return true;
            if (item.getItemId() == R.id.nav_reports) {
                startActivity(new Intent(this, MyReportsActivity.class));
                return true;
            }
            Toast.makeText(this, "Bientôt disponible", Toast.LENGTH_SHORT).show();
            return false;
        });
    }

    private void showLogoutDialog() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Déconnexion")
                .setMessage("Voulez-vous vraiment vous déconnecter de votre compte ?")
                .setPositiveButton("Déconnexion", (dialog, which) -> logout())
                .setNegativeButton("Annuler", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void logout() {
        mAuth.signOut();

        // Retour à la page Login sans possibilité de revenir au Dashboard
        Intent intent = new Intent(DashboardActivity.this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
    private void playEntranceAnimations() {

        header.startAnimation(
                android.view.animation.AnimationUtils.loadAnimation(
                        this, R.anim.slide_up_fade
                )
        );

        android.view.animation.Animation cardAnim =
                android.view.animation.AnimationUtils.loadAnimation(
                        this, R.anim.slide_up_fade
                );

        cardAnim.setStartOffset(200);
        cardImpact.startAnimation(cardAnim);

        if (actionsRow != null) {
            android.view.animation.Animation actionsAnim =
                    android.view.animation.AnimationUtils.loadAnimation(
                            this, R.anim.slide_up_fade
                    );

            actionsAnim.setStartOffset(400);
            actionsRow.startAnimation(actionsAnim);
        }
    }

    private void loadUserData() {
        FirebaseUser current = mAuth.getCurrentUser();
        if (current == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        db.collection("users").document(current.getUid())
                .get()
                .addOnSuccessListener(doc -> {
                    swipeRefresh.setRefreshing(false);
                    if (doc.exists()) {
                        User user = doc.toObject(User.class);
                        if (user != null) {
                            renderUser(user, current.getEmail());
                        }
                    } else {
                        tvUserName.setText(current.getEmail() != null ? current.getEmail() : "Utilisateur");
                    }
                })
                .addOnFailureListener(e -> {
                    swipeRefresh.setRefreshing(false);
                    Toast.makeText(this, "Erreur chargement profil", Toast.LENGTH_SHORT).show();
                });
    }

    private void renderUser(User user, String emailFallback) {
        String name = user.displayName != null && !user.displayName.isEmpty()
                ? user.displayName
                : (emailFallback != null ? emailFallback.split("@")[0] : "Utilisateur");
        tvUserName.setText(name);

        // Salutation selon l'heure
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greet = hour < 12 ? "Bonjour 👋" : (hour < 18 ? "Bon après-midi 👋" : "Bonsoir 👋");
        tvGreeting.setText(greet);

        // Compteurs animés
        AnimationUtils.animateCounter(tvTotalPoints, 0L, user.points, 1000);
        AnimationUtils.animateCounter(tvHeaderPoints, 0L, user.points, 1000);
        AnimationUtils.animateCounter(tvTotalActions, 0L, user.monthlyActions, 1000);

        // Progression
        int progress = (int) Math.min(100, Math.max(0, user.weeklyProgress));
        progressWeekly.setProgressCompat(progress, true);
        tvWeeklyProgressLabel.setText(progress + "% de l'objectif");
    }

    private void loadRecentReports() {
        db.collection("reports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(5)
                .get()
                .addOnSuccessListener(query -> {
                    swipeRefresh.setRefreshing(false);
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
                    tvEmptyReports.setVisibility(reports.isEmpty() ? View.VISIBLE : View.GONE);
                    rvRecentReports.setVisibility(reports.isEmpty() ? View.GONE : View.VISIBLE);
                })
                .addOnFailureListener(e -> {
                    swipeRefresh.setRefreshing(false);
                    tvEmptyReports.setVisibility(View.VISIBLE);
                });
    }
}