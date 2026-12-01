
package tn.isims.tp.ecotrack;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.cloudinary.android.MediaManager;
import com.cloudinary.android.callback.ErrorInfo;
import com.cloudinary.android.callback.UploadCallback;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import tn.isims.tp.ecotrack.models.Challenge;
import tn.isims.tp.ecotrack.models.ChallengeEntry;

public class ChallengeDetailActivity extends AppCompatActivity {

    private static final String BADGE_BRONZE = "Éco-Débutant";
    private static final String BADGE_SILVER = "Éco-Actif";
    private static final String BADGE_GOLD = "Éco-Héros";

    private FirebaseFirestore db;
    private FirebaseAuth mAuth;

    private Challenge challenge;
    private ChallengeEntry entry;

    private String challengeId;
    private String entryDocId;

    private TextView tvTitle, tvReward, tvDescription;
    private TextView tvRules, tvValidation, tvProgressLabel;

    private LinearProgressIndicator progressBar;
    private LinearLayout progressContainer, actionContainer;

    private MaterialButton btnJoin, btnRecordAction;
    private ProgressBar progressAction;

    private FrameLayout photoContainer;
    private ImageView ivProofPreview;
    private View photoPlaceholder;

    private Uri pendingProofUri;

    private ActivityResultLauncher<String> galleryLauncher;

    private boolean isJoining = false;
    private boolean isRecording = false;
    private boolean challengeLoaded = false;
    private boolean entryLoaded = false;

    // Ajouts : informations du défi + mode modérateur (consultation sans participation)
    private View cardDetailCover;
    private ImageView ivDetailCover;
    private TextView tvDetailState, tvDetailPeriod, tvDetailLocation, tvDetailParticipants,
            tvDetailCreator, tvModeratorNotice;
    private boolean isModerator = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_challenge_detail);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        if (mAuth.getCurrentUser() == null) {
            finish();
            return;
        }

        challengeId = getIntent().getStringExtra("challengeId");

        if (challengeId == null || challengeId.trim().isEmpty()) {
            Toast.makeText(this, getString(R.string.cd_not_found), Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        bindViews();
        setupLaunchers();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // Le modérateur peut consulter un défi mais pas y participer
        isModerator = getIntent().getBooleanExtra("moderatorMode", false);
        db.collection("users").document(mAuth.getCurrentUser().getUid()).get()
                .addOnSuccessListener(doc -> {
                    if ("moderator".equalsIgnoreCase(doc.getString("role"))) {
                        isModerator = true;
                        updateUiForEntry();
                    }
                });

        loadChallenge();
        loadEntry();
        loadParticipantsCount();
    }

    /** Nombre de participants (affiché à tous : effet communautaire). */
    private void loadParticipantsCount() {
        db.collection("challengeEntries")
                .whereEqualTo("challengeId", challengeId)
                .get()
                .addOnSuccessListener(q -> {
                    tvDetailParticipants.setVisibility(View.VISIBLE);
                    tvDetailParticipants.setText(getString(R.string.challenge_participants, q.size()));
                })
                .addOnFailureListener(e -> tvDetailParticipants.setVisibility(View.GONE));
    }

    private void bindViews() {

        tvTitle = findViewById(R.id.tvTitle);
        tvReward = findViewById(R.id.tvReward);
        tvDescription = findViewById(R.id.tvDescription);
        tvRules = findViewById(R.id.tvRules);
        tvValidation = findViewById(R.id.tvValidation);
        tvProgressLabel = findViewById(R.id.tvProgressLabel);

        progressBar = findViewById(R.id.progressBar);
        progressContainer = findViewById(R.id.progressContainer);
        actionContainer = findViewById(R.id.actionContainer);

        btnJoin = findViewById(R.id.btnJoin);
        btnRecordAction = findViewById(R.id.btnRecordAction);

        progressAction = findViewById(R.id.progressAction);

        photoContainer = findViewById(R.id.photoContainer);
        ivProofPreview = findViewById(R.id.ivProofPreview);
        photoPlaceholder = findViewById(R.id.photoPlaceholder);

        cardDetailCover = findViewById(R.id.cardDetailCover);
        ivDetailCover = findViewById(R.id.ivDetailCover);
        tvDetailState = findViewById(R.id.tvDetailState);
        tvDetailPeriod = findViewById(R.id.tvDetailPeriod);
        tvDetailLocation = findViewById(R.id.tvDetailLocation);
        tvDetailParticipants = findViewById(R.id.tvDetailParticipants);
        tvDetailCreator = findViewById(R.id.tvDetailCreator);
        tvModeratorNotice = findViewById(R.id.tvModeratorNotice);

        btnJoin.setOnClickListener(v -> joinChallenge());

        btnRecordAction.setOnClickListener(v -> recordAction());

        photoContainer.setOnClickListener(v -> pickProof());
    }

    private void setupLaunchers() {

        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        pendingProofUri = uri;

                        Glide.with(this)
                                .load(uri)
                                .centerCrop()
                                .into(ivProofPreview);

                        ivProofPreview.setVisibility(View.VISIBLE);
                        photoPlaceholder.setVisibility(View.GONE);
                    }
                }
        );
    }

    private void pickProof() {

        if (isRecording) return;

        galleryLauncher.launch("image/*");
    }

    private void loadChallenge() {

        db.collection("challenges")
                .document(challengeId)
                .get()
                .addOnSuccessListener(doc -> {

                    if (!doc.exists()) {
                        Toast.makeText(
                                this,
                                getString(R.string.cd_deleted),
                                Toast.LENGTH_SHORT
                        ).show();

                        finish();
                        return;
                    }

                    challenge = doc.toObject(Challenge.class);

                    if (challenge == null) {
                        finish();
                        return;
                    }

                    challenge.id = doc.getId();

                    challengeLoaded = true;

                    renderChallenge();
                    updateUiForEntry();
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            this,
                            getString(R.string.cd_load_error) + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();

                    finish();
                });
    }

    private void renderChallenge() {

        if (challenge == null) return;

        tvTitle.setText(challenge.title);

        tvReward.setText(getString(R.string.cd_reward_points, challenge.rewardPoints));

        tvDescription.setText(challenge.description);

        tvRules.setText(
                challenge.rules != null
                        ? challenge.rules
                        : getString(R.string.cd_no_rules)
        );

        tvValidation.setText(
                challenge.validationMethod != null
                        ? challenge.validationMethod
                        : getString(R.string.cd_no_validation)
        );

        tvReward.setText(getString(R.string.challenge_reward_points, challenge.rewardPoints));

        // Image, état, période, lieu, auteur
        if (challenge.imageUrl != null && !challenge.imageUrl.trim().isEmpty()) {
            cardDetailCover.setVisibility(View.VISIBLE);
            Glide.with(this).load(challenge.imageUrl).centerCrop()
                    .placeholder(R.color.green_light).into(ivDetailCover);
        } else {
            cardDetailCover.setVisibility(View.GONE);
        }
        tn.isims.tp.ecotrack.utils.ChallengeUi.bindState(tvDetailState, challenge);
        tvDetailPeriod.setText(tn.isims.tp.ecotrack.utils.ChallengeUi.period(this, challenge));
        if (challenge.location != null && !challenge.location.trim().isEmpty()) {
            tvDetailLocation.setVisibility(View.VISIBLE);
            tvDetailLocation.setText(challenge.location.trim());
        } else {
            tvDetailLocation.setVisibility(View.GONE);
        }
        if (challenge.createdByName != null && !challenge.createdByName.trim().isEmpty()) {
            tvDetailCreator.setVisibility(View.VISIBLE);
            tvDetailCreator.setText(getString(R.string.challenge_by_moderator, challenge.createdByName));
        }
    }

    private void loadEntry() {

        String uid = mAuth.getCurrentUser().getUid();

        db.collection("challengeEntries")
                .whereEqualTo("userId", uid)
                .whereEqualTo("challengeId", challengeId)
                .limit(1)
                .get()
                .addOnSuccessListener(query -> {

                    entry = null;
                    entryDocId = null;

                    if (!query.isEmpty()) {

                        DocumentSnapshot doc = query.getDocuments().get(0);

                        entry = doc.toObject(ChallengeEntry.class);

                        if (entry != null) {
                            entry.id = doc.getId();
                            entryDocId = doc.getId();
                        }
                    }

                    entryLoaded = true;

                    updateUiForEntry();
                })
                .addOnFailureListener(e -> {

                    entryLoaded = true;

                    Toast.makeText(
                            this,
                            getString(R.string.challenges_progress_error),
                            Toast.LENGTH_LONG
                    ).show();

                    updateUiForEntry();
                });
    }

    private void updateUiForEntry() {

        if (!challengeLoaded || !entryLoaded) {
            btnJoin.setEnabled(false);
            return;
        }

        btnJoin.setEnabled(true);

        // Modérateur : consultation uniquement
        if (isModerator) {
            tvModeratorNotice.setVisibility(View.VISIBLE);
            btnJoin.setVisibility(View.GONE);
            actionContainer.setVisibility(View.GONE);
            progressContainer.setVisibility(View.GONE);
            return;
        }

        // Défi pas encore commencé ou terminé : inscription impossible
        if (entry == null && challenge != null && !challenge.isActive()) {
            progressContainer.setVisibility(View.GONE);
            actionContainer.setVisibility(View.GONE);
            btnJoin.setVisibility(View.VISIBLE);
            btnJoin.setEnabled(false);
            if (challenge.isUpcoming()) {
                btnJoin.setText(getString(R.string.challenge_not_started,
                        java.text.DateFormat.getDateInstance().format(challenge.startDate)));
            } else {
                btnJoin.setText(R.string.challenge_finished_join);
            }
            return;
        }

        if (entry == null) {

            progressContainer.setVisibility(View.GONE);
            actionContainer.setVisibility(View.GONE);

            btnJoin.setVisibility(View.VISIBLE);
            btnJoin.setText(R.string.challenge_join);
            btnJoin.setEnabled(!isJoining);

            return;
        }

        btnJoin.setVisibility(View.GONE);

        progressContainer.setVisibility(View.VISIBLE);

        int target = Math.max(1, entry.targetCount);
        int current = Math.max(0, entry.progress);

        int percent = Math.min(
                100,
                (int) ((current * 100L) / target)
        );

        progressBar.setProgressCompat(percent, true);

        tvProgressLabel.setText(
                getString(R.string.cd_progress_actions, current, target)
        );

        if (entry.completed) {

            actionContainer.setVisibility(View.GONE);

            tvProgressLabel.setText(getString(R.string.cd_done_credited));

        } else {

            actionContainer.setVisibility(View.VISIBLE);

            btnRecordAction.setEnabled(!isRecording);
        }
    }

    private void joinChallenge() {

        if (isJoining || challenge == null || isModerator || !challenge.isActive()) return;

        if (mAuth.getCurrentUser() == null) {
            finish();
            return;
        }

        isJoining = true;
        btnJoin.setEnabled(false);

        String uid = mAuth.getCurrentUser().getUid();

        // Vérifier à nouveau qu'une inscription n'existe pas.
        db.collection("challengeEntries")
                .whereEqualTo("userId", uid)
                .whereEqualTo("challengeId", challengeId)
                .limit(1)
                .get()
                .addOnSuccessListener(query -> {

                    if (!query.isEmpty()) {

                        isJoining = false;

                        Toast.makeText(
                                this,
                                getString(R.string.cd_already_joined),
                                Toast.LENGTH_SHORT
                        ).show();

                        loadEntry();
                        btnJoin.setEnabled(true);

                        return;
                    }

                    createEntry(uid);
                })
                .addOnFailureListener(e -> {

                    isJoining = false;
                    btnJoin.setEnabled(true);

                    Toast.makeText(
                            this,
                            getString(R.string.common_error_prefix) + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void createEntry(String uid) {

        Map<String, Object> data = new HashMap<>();

        data.put("userId", uid);
        data.put("challengeId", challengeId);
        data.put("challengeTitle", challenge.title);

        data.put("progress", 0);
        data.put("targetCount", challenge.targetCount);

        data.put("completed", false);
        data.put("pointsAwarded", false);

        data.put("proofUrl", null);

        data.put("joinedAt", FieldValue.serverTimestamp());
        data.put("lastActionAt", FieldValue.serverTimestamp());

        db.collection("challengeEntries")
                .add(data)
                .addOnSuccessListener(ref -> {

                    isJoining = false;

                    entryDocId = ref.getId();

                    Toast.makeText(
                            this,
                            getString(R.string.cd_joined),
                            Toast.LENGTH_SHORT
                    ).show();

                    loadEntry();
                })
                .addOnFailureListener(e -> {

                    isJoining = false;
                    btnJoin.setEnabled(true);

                    Toast.makeText(
                            this,
                            getString(R.string.cd_join_error) + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void recordAction() {

        if (isRecording || entry == null || challenge == null) return;

        if (entry.completed) {
            Toast.makeText(
                    this,
                    getString(R.string.cd_already_finished),
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        if (entryDocId == null) {
            Toast.makeText(
                    this,
                    getString(R.string.cd_entry_not_found),
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        isRecording = true;
        setLoading(true);

        if (pendingProofUri != null) {
            uploadProofThenIncrement();
        } else {
            incrementProgress(null);
        }
    }

    private void uploadProofThenIncrement() {

        String uid = mAuth.getCurrentUser().getUid();

        MediaManager.get()
                .upload(pendingProofUri)
                .unsigned("ecotrack_reports")
                .option("folder", "ecotrack/challenges/" + uid)
                .callback(new UploadCallback() {

                    @Override
                    public void onStart(String requestId) {
                    }

                    @Override
                    public void onProgress(
                            String requestId,
                            long bytes,
                            long totalBytes
                    ) {
                    }

                    @Override
                    public void onSuccess(
                            String requestId,
                            Map resultData
                    ) {

                        Object secureUrl = resultData.get("secure_url");

                        if (secureUrl == null) {

                            setLoading(false);

                            Toast.makeText(
                                    ChallengeDetailActivity.this,
                                    getString(R.string.cd_photo_url_missing),
                                    Toast.LENGTH_LONG
                            ).show();

                            return;
                        }

                        incrementProgress(secureUrl.toString());
                    }

                    @Override
                    public void onError(
                            String requestId,
                            ErrorInfo error
                    ) {

                        setLoading(false);

                        Toast.makeText(
                                ChallengeDetailActivity.this,
                                getString(R.string.upload_failed_prefix) + error.getDescription(),
                                Toast.LENGTH_LONG
                        ).show();
                    }

                    @Override
                    public void onReschedule(
                            String requestId,
                            ErrorInfo error
                    ) {
                    }

                })
                .dispatch();
    }

    private void incrementProgress(String proofUrl) {

        String uid = mAuth.getCurrentUser().getUid();

        DocumentReference entryRef = db.collection("challengeEntries")
                .document(entryDocId);

        DocumentReference userRef = db.collection("users")
                .document(uid);

        db.runTransaction(transaction -> {

            DocumentSnapshot entrySnap = transaction.get(entryRef);

            if (!entrySnap.exists()) {
                throw new RuntimeException(getString(R.string.cd_entry_not_found));
            }

            long progress = entrySnap.getLong("progress") != null
                    ? entrySnap.getLong("progress")
                    : 0;

            long target = entrySnap.getLong("targetCount") != null
                    ? entrySnap.getLong("targetCount")
                    : challenge.targetCount;

            boolean alreadyCompleted =
                    Boolean.TRUE.equals(entrySnap.getBoolean("completed"));

            if (alreadyCompleted) {
                throw new RuntimeException(getString(R.string.cd_already_finished));
            }

            if (target <= 0) {
                throw new RuntimeException(getString(R.string.cd_invalid_target));
            }

            long newProgress = progress + 1;

            boolean completed = newProgress >= target;

            Map<String, Object> updates = new HashMap<>();

            updates.put("progress", newProgress);
            updates.put("lastActionAt", FieldValue.serverTimestamp());

            if (proofUrl != null) {
                updates.put("proofUrl", proofUrl);
            }

            if (completed) {
                updates.put("completed", true);
            }

            transaction.update(entryRef, updates);

            if (completed) {

                boolean pointsAwarded =
                        Boolean.TRUE.equals(entrySnap.getBoolean("pointsAwarded"));

                if (!pointsAwarded) {

                    transaction.update(
                            entryRef,
                            "pointsAwarded",
                            true
                    );

                    transaction.update(
                            userRef,
                            "points",
                            FieldValue.increment(challenge.rewardPoints)
                    );
                }
            }

            return completed;

        }).addOnSuccessListener(completed -> {

            isRecording = false;
            setLoading(false);

            pendingProofUri = null;

            ivProofPreview.setImageDrawable(null);
            ivProofPreview.setVisibility(View.GONE);
            photoPlaceholder.setVisibility(View.VISIBLE);

            if (completed) {

                Toast.makeText(
                        this,
                        getString(R.string.cd_completed_points, challenge.rewardPoints),
                        Toast.LENGTH_LONG
                ).show();

                checkAndAwardBadges(uid);

            } else {

                Toast.makeText(
                        this,
                        getString(R.string.cd_action_saved),
                        Toast.LENGTH_SHORT
                ).show();
            }

            // Historique d'activité : alimente « Actions du mois » sur l'accueil
            logChallengeAction(uid, completed);

            // Recharger les données réelles depuis Firestore.
            loadEntry();

        }).addOnFailureListener(e -> {

            isRecording = false;
            setLoading(false);

            Toast.makeText(
                    this,
                    getString(R.string.common_error_prefix) + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();

            // Réactualiser la progression pour éviter un état local incorrect.
            loadEntry();
        });
    }

    /** Ajoute une ligne dans users/{uid}/activities (non bloquant). */
    private void logChallengeAction(String uid, boolean completed) {
        Map<String, Object> activity = new HashMap<>();
        activity.put("type", "CHALLENGE_ACTION");
        activity.put("challengeId", challengeId);
        activity.put("challengeTitle", challenge != null ? challenge.title : null);
        activity.put("points", completed && challenge != null ? challenge.rewardPoints : 0);
        activity.put("createdAt", FieldValue.serverTimestamp());
        db.collection("users").document(uid).collection("activities").add(activity);
    }

    private void checkAndAwardBadges(String uid) {

        DocumentReference userRef = db.collection("users")
                .document(uid);

        userRef.get().addOnSuccessListener(doc -> {

            if (!doc.exists()) return;

            long points = doc.getLong("points") != null
                    ? doc.getLong("points")
                    : 0;

            List<String> badges = (List<String>) doc.get("badges");

            if (badges == null) {
                badges = new ArrayList<>();
            }

            List<String> toAdd = new ArrayList<>();

            if (points >= 100 && !badges.contains(BADGE_BRONZE)) {
                toAdd.add(BADGE_BRONZE);
            }

            if (points >= 500 && !badges.contains(BADGE_SILVER)) {
                toAdd.add(BADGE_SILVER);
            }

            if (points >= 1500 && !badges.contains(BADGE_GOLD)) {
                toAdd.add(BADGE_GOLD);
            }

            if (!toAdd.isEmpty()) {

                userRef.update(
                        "badges",
                        FieldValue.arrayUnion(toAdd.toArray())
                ).addOnSuccessListener(unused -> {

                    Toast.makeText(
                            this,
                            getString(R.string.cd_new_badge, badgeLabels(toAdd)),
                            Toast.LENGTH_LONG
                    ).show();

                }).addOnFailureListener(e -> {

                    Toast.makeText(
                            this,
                            getString(R.string.cd_badge_save_error),
                            Toast.LENGTH_SHORT
                    ).show();
                });
            }

        }).addOnFailureListener(e -> {

            Toast.makeText(
                    this,
                    getString(R.string.cd_badge_check_error),
                    Toast.LENGTH_SHORT
            ).show();
        });
    }

    private String badgeLabels(List<String> ids) {
        List<String> labels = new ArrayList<>();
        for (String id : ids) labels.add(tn.isims.tp.ecotrack.utils.BadgeUtils.label(this, id));
        return String.join(", ", labels);
    }

    private void setLoading(boolean loading) {

        progressAction.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        btnRecordAction.setEnabled(!loading);

        photoContainer.setEnabled(!loading);
    }
}
