package tn.isims.tp.ecotrack.moderator;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import tn.isims.tp.ecotrack.ChallengeDetailActivity;
import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.adapters.ChallengeAdapter;
import tn.isims.tp.ecotrack.models.Challenge;
import tn.isims.tp.ecotrack.utils.ModeratorNav;

/**
 * Modérateur : visualise tous les défis de la communauté (en temps réel),
 * voit le nombre de participants et peut lancer / modifier / supprimer un défi.
 * Il ne peut PAS participer (le bouton « Participer » est masqué dans le détail).
 */
public class ModeratorChallengesActivity extends AppCompatActivity {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private final List<Challenge> allChallenges = new ArrayList<>();
    private final List<Challenge> shownChallenges = new ArrayList<>();
    private ChallengeAdapter adapter;

    private RecyclerView rv;
    private View layoutEmpty;
    private TextView tvEmptyTitle, tvStatActive, tvStatUpcoming, tvStatParticipants;
    private ProgressBar progress;
    private SwipeRefreshLayout swipe;
    private ChipGroup chipGroupFilter;
    private BottomNavigationView bottomNavigation;

    private ListenerRegistration challengesListener, entriesListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_moderator_challenges);

        rv = findViewById(R.id.rvModChallenges);
        layoutEmpty = findViewById(R.id.layoutChallengesEmpty);
        tvEmptyTitle = findViewById(R.id.tvChallengesEmptyTitle);
        tvStatActive = findViewById(R.id.tvStatActive);
        tvStatUpcoming = findViewById(R.id.tvStatUpcoming);
        tvStatParticipants = findViewById(R.id.tvStatParticipants);
        progress = findViewById(R.id.progressChallenges);
        swipe = findViewById(R.id.swipeChallenges);
        chipGroupFilter = findViewById(R.id.chipGroupChallengeFilter);
        bottomNavigation = findViewById(R.id.bottomNavigation);
        ExtendedFloatingActionButton fab = findViewById(R.id.fabCreateChallenge);

        adapter = new ChallengeAdapter(shownChallenges, null, this::openDetail);
        adapter.setModeratorMode(true);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        // Bouton « ⋮ » sur chaque carte : modifier / supprimer
        adapter.setOnModeratorAction(new ChallengeAdapter.OnModeratorAction() {
            @Override public void onEdit(Challenge challenge) { openEdit(challenge); }
            @Override public void onDelete(Challenge challenge) { confirmDelete(challenge); }
        });
        tn.isims.tp.ecotrack.utils.EdgeToEdge.apply(this, findViewById(R.id.challengesHeader), null);

        fab.setOnClickListener(v -> startActivity(new Intent(this, CreateChallengeActivity.class)));
        chipGroupFilter.setOnCheckedStateChangeListener((g, ids) -> applyFilter());
        swipe.setColorSchemeResources(R.color.mod_green);
        swipe.setOnRefreshListener(() -> {
            stopListening();
            startListening();
        });

        ModeratorNav.setup(this, bottomNavigation, R.id.nav_challenges);
    }

    @Override
    protected void onStart() {
        super.onStart();
        startListening();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ModeratorNav.reselect(bottomNavigation, R.id.nav_challenges);
    }

    @Override
    protected void onStop() {
        stopListening();
        super.onStop();
    }

    private void startListening() {
        if (challengesListener == null) {
            challengesListener = db.collection("challenges").addSnapshotListener((snap, error) -> {
                progress.setVisibility(View.GONE);
                swipe.setRefreshing(false);
                if (error != null || snap == null) {
                    if (error != null && !tn.isims.tp.ecotrack.utils.FirebaseErrors.shouldIgnore(this)) {
                        Toast.makeText(this, tn.isims.tp.ecotrack.utils.FirebaseErrors.message(this, error),
                                Toast.LENGTH_LONG).show();
                    }
                    return;
                }
                allChallenges.clear();
                for (DocumentSnapshot d : snap.getDocuments()) {
                    try {
                        Challenge c = d.toObject(Challenge.class);
                        if (c == null) continue;
                        c.id = d.getId();
                        allChallenges.add(c);
                    } catch (Exception ignored) { }
                }
                // En cours → à venir → terminés ; puis les plus récents
                allChallenges.sort((a, b) -> {
                    int ra = a.isFinished() ? 2 : (a.isUpcoming() ? 1 : 0);
                    int rb = b.isFinished() ? 2 : (b.isUpcoming() ? 1 : 0);
                    if (ra != rb) return Integer.compare(ra, rb);
                    long ca = a.createdAt != null ? a.createdAt.toDate().getTime() : 0L;
                    long cb = b.createdAt != null ? b.createdAt.toDate().getTime() : 0L;
                    return Long.compare(cb, ca);
                });
                updateStats();
                applyFilter();
            });
        }

        // Participants par défi
        if (entriesListener == null) {
            entriesListener = db.collection("challengeEntries").addSnapshotListener((snap, error) -> {
                if (error != null || snap == null) return;
                Map<String, Integer> counts = new HashMap<>();
                for (DocumentSnapshot d : snap.getDocuments()) {
                    String id = d.getString("challengeId");
                    if (id == null) continue;
                    Integer n = counts.get(id);
                    counts.put(id, n == null ? 1 : n + 1);
                }
                tvStatParticipants.setText(String.valueOf(snap.size()));
                adapter.setParticipants(counts);
            });
        }
    }

    private void stopListening() {
        if (challengesListener != null) { challengesListener.remove(); challengesListener = null; }
        if (entriesListener != null) { entriesListener.remove(); entriesListener = null; }
    }

    private void updateStats() {
        int active = 0, upcoming = 0;
        for (Challenge c : allChallenges) {
            if (c.isUpcoming()) upcoming++;
            else if (!c.isFinished()) active++;
        }
        tvStatActive.setText(String.valueOf(active));
        tvStatUpcoming.setText(String.valueOf(upcoming));
    }

    private void applyFilter() {
        int checked = chipGroupFilter.getCheckedChipId();
        shownChallenges.clear();
        for (Challenge c : allChallenges) {
            boolean ok;
            if (checked == R.id.chipFilterActive) ok = c.isActive();
            else if (checked == R.id.chipFilterUpcoming) ok = c.isUpcoming();
            else if (checked == R.id.chipFilterFinished) ok = c.isFinished();
            else ok = true;
            if (ok) shownChallenges.add(c);
        }
        adapter.notifyDataSetChanged();
        boolean empty = shownChallenges.isEmpty();
        layoutEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        tvEmptyTitle.setText(allChallenges.isEmpty()
                ? R.string.mod_challenges_empty_title : R.string.filter_empty_title);
    }

    private void openDetail(Challenge c) {
        Intent i = new Intent(this, ChallengeDetailActivity.class);
        i.putExtra("challengeId", c.id);
        i.putExtra("moderatorMode", true);
        startActivity(i);
    }

    private void openEdit(Challenge c) {
        Intent i = new Intent(this, CreateChallengeActivity.class);
        i.putExtra("challengeId", c.id);
        startActivity(i);
    }

    private void showChallengeOptions(Challenge c, View anchor) {
        androidx.appcompat.widget.PopupMenu menu = new androidx.appcompat.widget.PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, R.string.mod_challenge_edit);
        menu.getMenu().add(0, 2, 1, R.string.mod_challenge_delete);
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                Intent i = new Intent(this, CreateChallengeActivity.class);
                i.putExtra("challengeId", c.id);
                startActivity(i);
            } else {
                confirmDelete(c);
            }
            return true;
        });
        menu.show();
    }

    private void confirmDelete(Challenge c) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.mod_challenge_delete)
                .setMessage(getString(R.string.mod_challenge_delete_confirm, c.title))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.mod_challenge_delete, (d, w) ->
                        db.collection("challenges").document(c.id).delete()
                                .addOnSuccessListener(v -> Toast.makeText(this,
                                        R.string.mod_challenge_deleted, Toast.LENGTH_SHORT).show())
                                .addOnFailureListener(e -> Toast.makeText(this,
                                        getString(R.string.mod_update_failed, tn.isims.tp.ecotrack.utils.FirebaseErrors.message(this, e)),
                                        Toast.LENGTH_LONG).show()))
                .show();
    }
}
