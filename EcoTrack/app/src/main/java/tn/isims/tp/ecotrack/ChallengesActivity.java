
package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import tn.isims.tp.ecotrack.adapters.ChallengeAdapter;
import tn.isims.tp.ecotrack.models.Challenge;
import tn.isims.tp.ecotrack.models.ChallengeEntry;

public class ChallengesActivity extends AppCompatActivity {

    private static final String TAG = "EcoTrackChallenges";

    private FirebaseFirestore db;
    private FirebaseAuth mAuth;

    private RecyclerView rv;
    private SwipeRefreshLayout swipeRefresh;
    private LinearLayout tvEmpty;
    private ProgressBar progressLoading;

    private final List<Challenge> challenges = new ArrayList<>();

    private final Map<String, ChallengeEntry> entriesMap =
            new HashMap<>();

    private ChallengeAdapter adapter;

    private boolean initialLoadPending = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_challenges);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        rv = findViewById(R.id.rvChallenges);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        tvEmpty = findViewById(R.id.tvEmpty);
        progressLoading = findViewById(R.id.progressLoading);

        adapter = new ChallengeAdapter(
                challenges,
                entriesMap,
                challenge -> {
                    Intent intent = new Intent(
                            this,
                            ChallengeDetailActivity.class
                    );

                    intent.putExtra("challengeId", challenge.id);
                    startActivity(intent);
                }
        );

        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        rv.setItemAnimator(
                new androidx.recyclerview.widget.DefaultItemAnimator()
        );

        swipeRefresh.setColorSchemeResources(
                R.color.green_primary,
                R.color.green_dark
        );

        swipeRefresh.setOnRefreshListener(this::loadData);

        // Les défis sont créés par le modérateur (les règles Firestore interdisent
        // l'écriture par un résident) : plus d'initialisation automatique ici.
        initialLoadPending = false;
        loadData();
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Refresh when returning from ChallengeDetailActivity.
        if (!initialLoadPending && adapter != null) {
            loadData();
        }
    }

    private void loadData() {

        String uid = mAuth.getCurrentUser() != null
                ? mAuth.getCurrentUser().getUid()
                : null;

        if (uid == null) {
            finish();
            return;
        }

        if (challenges.isEmpty()) {
            progressLoading.setVisibility(View.VISIBLE);
        }

        db.collection("challenges")
                .get()
                .addOnSuccessListener(query -> {

                    challenges.clear();

                    for (QueryDocumentSnapshot doc : query) {

                        Challenge challenge =
                                doc.toObject(Challenge.class);

                        challenge.id = doc.getId();

                        challenges.add(challenge);
                    }

                    // En cours d'abord, puis à venir, puis terminés ; les plus récents en premier
                    challenges.sort((a, b) -> {
                        int ra = a.isFinished() ? 2 : (a.isUpcoming() ? 1 : 0);
                        int rb = b.isFinished() ? 2 : (b.isUpcoming() ? 1 : 0);
                        if (ra != rb) return Integer.compare(ra, rb);
                        long ca = a.createdAt != null ? a.createdAt.toDate().getTime() : 0L;
                        long cb = b.createdAt != null ? b.createdAt.toDate().getTime() : 0L;
                        return Long.compare(cb, ca);
                    });

                    loadMyEntries(uid);
                })
                .addOnFailureListener(e -> {

                    stopLoading();

                    Log.e(TAG, "Error loading challenges", e);

                    Toast.makeText(
                            this,
                            getString(R.string.challenges_load_error),
                            Toast.LENGTH_SHORT
                    ).show();

                    updateEmptyState();
                });
    }

    private void loadMyEntries(String uid) {

        // Toutes les inscriptions : nombre de participants par défi + ma progression
        db.collection("challengeEntries")
                .get()
                .addOnSuccessListener(query -> {

                    entriesMap.clear();
                    java.util.Map<String, Integer> participants = new java.util.HashMap<>();

                    for (QueryDocumentSnapshot doc : query) {

                        String challengeId = doc.getString("challengeId");
                        if (challengeId == null) continue;
                        Integer n = participants.get(challengeId);
                        participants.put(challengeId, n == null ? 1 : n + 1);

                        if (!uid.equals(doc.getString("userId"))) continue;

                        ChallengeEntry entry =
                                doc.toObject(ChallengeEntry.class);

                        entry.id = doc.getId();
                        entriesMap.put(challengeId, entry);
                    }

                    adapter.setParticipants(participants);
                    adapter.notifyDataSetChanged();

                    stopLoading();
                    updateEmptyState();
                })
                .addOnFailureListener(e -> {

                    stopLoading();

                    Log.e(TAG, "Error loading challenge entries", e);

                    Toast.makeText(
                            this,
                            getString(R.string.challenges_progress_error),
                            Toast.LENGTH_SHORT
                    ).show();

                    // Still display the challenges.
                    entriesMap.clear();
                    adapter.notifyDataSetChanged();
                    updateEmptyState();
                });
    }

    private void stopLoading() {
        progressLoading.setVisibility(View.GONE);
        swipeRefresh.setRefreshing(false);
    }

    private void updateEmptyState() {

        boolean empty = challenges.isEmpty();

        tvEmpty.setVisibility(
                empty ? View.VISIBLE : View.GONE
        );

        rv.setVisibility(
                empty ? View.GONE : View.VISIBLE
        );
    }

    // -----------------------------------------
    // SEED INITIAL CHALLENGES
    // -----------------------------------------

    private void seedChallengesIfEmpty(Runnable onComplete) {

        Log.d(TAG, "Checking challenges collection...");

        db.collection("challenges")
                .limit(1)
                .get()
                .addOnSuccessListener(query -> {

                    if (!query.isEmpty()) {

                        Log.d(TAG, "Challenges already exist.");

                        onComplete.run();
                        return;
                    }

                    Log.d(TAG, "Creating initial challenges...");

                    WriteBatch batch = db.batch();

                    Date endDate = new Date(
                            System.currentTimeMillis()
                                    + 30L * 24 * 3600 * 1000
                    );

                    addChallengeToBatch(
                            batch,
                            "10 bouteilles recyclées",
                            "Collectez et déposez 10 bouteilles plastiques dans un point de recyclage.",
                            "Chaque bouteille déposée dans un point agréé. Photo de preuve.",
                            "Une photo par dépôt.",
                            50,
                            10,
                            "recycle",
                            endDate
                    );

                    addChallengeToBatch(
                            batch,
                            "Semaine sans voiture",
                            "Utilisez les transports en commun ou le vélo pendant 7 jours.",
                            "Pas de voiture personnelle. Photos quotidiennes.",
                            "7 photos (une par jour).",
                            100,
                            7,
                            "bike",
                            endDate
                    );

                    addChallengeToBatch(
                            batch,
                            "Nettoyage de quartier",
                            "Participez à 3 actions de nettoyage collectif.",
                            "Rejoignez les événements de nettoyage organisés localement.",
                            "Photo de groupe à chaque événement.",
                            150,
                            3,
                            "tree",
                            endDate
                    );

                    batch.commit()
                            .addOnSuccessListener(unused -> {

                                Log.d(TAG, "Initial challenges created.");

                                onComplete.run();
                            })
                            .addOnFailureListener(e -> {

                                Log.e(TAG, "Seed failed", e);

                                Toast.makeText(
                                        this,
                                        getString(R.string.challenges_load_error),
                                        Toast.LENGTH_SHORT
                                ).show();

                                onComplete.run();
                            });
                })
                .addOnFailureListener(e -> {

                    Log.e(TAG, "Seed check failed", e);

                    onComplete.run();
                });
    }

    private void addChallengeToBatch(
            WriteBatch batch,
            String title,
            String description,
            String rules,
            String validation,
            int reward,
            int target,
            String icon,
            Date endDate) {

        Map<String, Object> data = new HashMap<>();

        data.put("title", title);
        data.put("description", description);
        data.put("rules", rules);
        data.put("validationMethod", validation);
        data.put("rewardPoints", reward);
        data.put("targetCount", target);
        data.put("icon", icon);

        data.put(
                "startDate",
                FieldValue.serverTimestamp()
        );

        data.put("endDate", endDate);

        com.google.firebase.firestore.DocumentReference document =
                db.collection("challenges").document();

        batch.set(document, data);
    }
}
