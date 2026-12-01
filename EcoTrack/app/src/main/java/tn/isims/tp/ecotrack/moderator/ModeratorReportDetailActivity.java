package tn.isims.tp.ecotrack.moderator;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.Map;

import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.services.ReportModerationService;
import tn.isims.tp.ecotrack.utils.StatusUtils;

/**
 * Détail d'un signalement pour le modérateur.
 *  - Données en TEMPS RÉEL (statut, retours) : synchronisation immédiate avec l'écran du résident
 *  - Statut du signalement : Nouveau → En examen → En cours → Résolu (ou Refusé)
 *  - Retour privé au résident avec icône « Envoyer » + réponses rapides
 *  - Demander une correction (signalement vague) / Refuser avec motif
 */
public class ModeratorReportDetailActivity extends AppCompatActivity {

    private String reportId;
    private String currentStatus = StatusUtils.SOUMIS;
    private GeoPoint reportLocation;
    private String aiCorrectionMessage = "";
    private String loadedReporterId = null;

    private View root;
    private ImageView ivReportPhoto, ivReporterAvatar;
    private View layoutNoPhoto;
    private TextView tvCategory, tvDate, tvStatus, tvDescription, tvReporter, tvLocation, tvActionHint, tvReportRef;
    private View cardLocation;
    private View[] stepDots, stepLines;

    private MaterialButton btnPrimaryAction, btnSecondaryAction, btnRequestCorrection, btnRejectReport;
    private View layoutModerationExtra;
    private MaterialButton btnDeleteClosed;
    private boolean deleting = false;
    private boolean editedByResident = false;

    // Retour privé
    private EditText etFeedback;
    private ImageButton btnSendFeedback;
    private ProgressBar progressSendFeedback;
    private LinearLayout llFeedbackHistory;
    private TextView tvNoFeedback;
    private ChipGroup chipGroupQuickReplies;

    // Analyse IA
    private View cardAIAnalysis, layoutAiDetails;
    private TextView tvAiStatus, tvHumanReviewRequired, tvAiChecks, tvAiExplanation,
            tvAiCorrectionMessage, tvAiConfidence, tvAiToggle;

    private final ReportModerationService moderationService = new ReportModerationService();
    private ListenerRegistration reportListener, feedbackListener;
    private boolean isSaving = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_moderator_report_detail);

        reportId = getIntent().getStringExtra("reportId");
        if (reportId == null || reportId.trim().isEmpty()) {
            Toast.makeText(this, R.string.report_invalid_id, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        initializeViews();
        tn.isims.tp.ecotrack.utils.EdgeToEdge.apply(this, findViewById(R.id.detailHeader), null);
        setupListeners();
        setupQuickReplies();
        tvReportRef.setText(getString(R.string.mod_report_ref,
                reportId.substring(0, Math.min(6, reportId.length())).toUpperCase()));
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (reportId != null) startListening();
    }

    @Override
    protected void onStop() {
        if (reportListener != null) { reportListener.remove(); reportListener = null; }
        if (feedbackListener != null) { feedbackListener.remove(); feedbackListener = null; }
        super.onStop();
    }

    // =====================================================
    // VUES
    // =====================================================

    private void initializeViews() {
        root = findViewById(R.id.rootModeratorDetail);
        ivReportPhoto = findViewById(R.id.ivReportPhoto);
        ivReporterAvatar = findViewById(R.id.ivReporterAvatar);
        layoutNoPhoto = findViewById(R.id.layoutNoPhoto);
        tvCategory = findViewById(R.id.tvDetailCategory);
        tvDate = findViewById(R.id.tvDetailDate);
        tvStatus = findViewById(R.id.tvDetailStatus);
        tvDescription = findViewById(R.id.tvDetailDescription);
        tvReporter = findViewById(R.id.tvDetailReporter);
        tvLocation = findViewById(R.id.tvDetailLocation);
        tvActionHint = findViewById(R.id.tvActionHint);
        tvReportRef = findViewById(R.id.tvReportRef);
        cardLocation = findViewById(R.id.cardLocation);

        stepDots = new View[]{findViewById(R.id.stepDot1), findViewById(R.id.stepDot2),
                findViewById(R.id.stepDot3), findViewById(R.id.stepDot4)};
        stepLines = new View[]{findViewById(R.id.stepLine1), findViewById(R.id.stepLine2),
                findViewById(R.id.stepLine3)};

        btnPrimaryAction = findViewById(R.id.btnPrimaryAction);
        btnSecondaryAction = findViewById(R.id.btnSecondaryAction);
        btnRequestCorrection = findViewById(R.id.btnRequestCorrection);
        btnRejectReport = findViewById(R.id.btnRejectReport);
        layoutModerationExtra = findViewById(R.id.layoutModerationExtra);
        btnDeleteClosed = findViewById(R.id.btnDeleteClosed);
        btnDeleteClosed.setOnClickListener(v -> confirmDeleteReport());

        etFeedback = findViewById(R.id.etModeratorNote);
        btnSendFeedback = findViewById(R.id.btnSendFeedback);
        progressSendFeedback = findViewById(R.id.progressSendFeedback);
        llFeedbackHistory = findViewById(R.id.llFeedbackHistory);
        tvNoFeedback = findViewById(R.id.tvNoFeedback);
        chipGroupQuickReplies = findViewById(R.id.chipGroupQuickReplies);

        cardAIAnalysis = findViewById(R.id.cardAIAnalysis);
        layoutAiDetails = findViewById(R.id.layoutAiDetails);
        tvAiStatus = findViewById(R.id.tvAiStatus);
        tvHumanReviewRequired = findViewById(R.id.tvHumanReviewRequired);
        tvAiChecks = findViewById(R.id.tvAiChecks);
        tvAiExplanation = findViewById(R.id.tvAiExplanation);
        tvAiCorrectionMessage = findViewById(R.id.tvAiCorrectionMessage);
        tvAiConfidence = findViewById(R.id.tvAiConfidence);
        tvAiToggle = findViewById(R.id.tvAiToggle);
    }

    private void setupListeners() {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        cardLocation.setOnClickListener(v -> openLocationMap());

        findViewById(R.id.headerAI).setOnClickListener(v -> {
            boolean show = layoutAiDetails.getVisibility() != View.VISIBLE;
            layoutAiDetails.setVisibility(show ? View.VISIBLE : View.GONE);
            tvAiToggle.setText(show ? R.string.mod_ai_hide : R.string.mod_ai_show);
        });

        btnPrimaryAction.setOnClickListener(v -> {
            if (isSaving) return;
            switch (currentStatus) {
                case StatusUtils.SOUMIS: updateStatus(StatusUtils.EN_EXAMEN, null); break;
                case StatusUtils.EN_EXAMEN: updateStatus(StatusUtils.EN_COURS, null); break;
                case StatusUtils.EN_COURS: confirmResolution(); break;
                default: break;
            }
        });

        btnSecondaryAction.setOnClickListener(v -> {
            if (isSaving) return;
            if (StatusUtils.EN_EXAMEN.equals(currentStatus)) confirmResolution();
            else if (StatusUtils.EN_COURS.equals(currentStatus)) updateStatus(StatusUtils.EN_EXAMEN, null);
        });

        btnRequestCorrection.setOnClickListener(v -> showCorrectionDialog());
        btnRejectReport.setOnClickListener(v -> showRejectDialog());
        btnSendFeedback.setOnClickListener(v -> sendFeedback(
                etFeedback.getText() != null ? etFeedback.getText().toString() : "", "NOTE"));
    }

    private void setupQuickReplies() {
        int[] replies = {R.string.mod_quick_1, R.string.mod_quick_2, R.string.mod_quick_3, R.string.mod_quick_4};
        for (int res : replies) {
            Chip chip = new Chip(this);
            chip.setText(res);
            chip.setChipBackgroundColorResource(R.color.mod_green_light);
            chip.setTextColor(ContextCompat.getColor(this, R.color.mod_green_dark));
            chip.setChipStrokeWidth(0f);
            chip.setEllipsize(android.text.TextUtils.TruncateAt.END);
            chip.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.7f));
            chip.setOnClickListener(v -> {
                etFeedback.setText(getString(res));
                etFeedback.setSelection(etFeedback.getText().length());
                etFeedback.requestFocus();
            });
            chipGroupQuickReplies.addView(chip);
        }
    }

    // =====================================================
    // TEMPS RÉEL
    // =====================================================

    private void startListening() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        if (reportListener == null) {
            reportListener = db.collection("reports").document(reportId)
                    .addSnapshotListener((doc, error) -> {
                        if (error != null) {
                            if (!tn.isims.tp.ecotrack.utils.FirebaseErrors.shouldIgnore(this)) {
                                Toast.makeText(this, tn.isims.tp.ecotrack.utils.FirebaseErrors.message(this, error),
                                        Toast.LENGTH_LONG).show();
                            }
                            return;
                        }
                        if (doc == null || !doc.exists()) {
                            if (deleting) return;
                            Toast.makeText(this, R.string.report_not_found, Toast.LENGTH_LONG).show();
                            finish();
                            return;
                        }
                        displayReport(doc);
                    });
        }
        if (feedbackListener == null) {
            feedbackListener = db.collection("reports").document(reportId).collection("feedback")
                    .orderBy("createdAt", Query.Direction.ASCENDING)
                    .addSnapshotListener((query, error) -> {
                        if (error != null || query == null) return;
                        renderFeedbackHistory(query.getDocuments());
                    });
        }
    }

    // =====================================================
    // AFFICHAGE
    // =====================================================

    private void displayReport(DocumentSnapshot document) {
        String category = document.getString("category");
        tvCategory.setText(category == null || category.trim().isEmpty()
                ? getString(R.string.report_default_title) : category);

        String description = document.getString("description");
        tvDescription.setText(description == null || description.trim().isEmpty()
                ? getString(R.string.mod_no_description) : description);

        Timestamp createdAt = document.getTimestamp("createdAt");
        tvDate.setText(createdAt != null ? formatDate(createdAt.toDate()) : getString(R.string.date_unavailable));

        String userId = document.getString("userId");
        if (userId == null || userId.trim().isEmpty()) {
            tvReporter.setText(R.string.mod_reporter_unknown);
        } else if (!userId.equals(loadedReporterId)) {
            loadedReporterId = userId;
            loadReporter(userId);
        }

        currentStatus = StatusUtils.normalize(document.getString("status"));
        editedByResident = Boolean.TRUE.equals(document.getBoolean("editedByResident"));
        updateStatusUI();

        reportLocation = document.getGeoPoint("location");
        if (reportLocation != null) {
            tvLocation.setText(getString(R.string.mod_location_value,
                    reportLocation.getLatitude(), reportLocation.getLongitude()));
            cardLocation.setEnabled(true);
            cardLocation.setAlpha(1f);
        } else {
            tvLocation.setText(R.string.location_unavailable);
            cardLocation.setEnabled(false);
            cardLocation.setAlpha(0.6f);
        }

        String photoUrl = document.getString("photoUrl");
        if (photoUrl != null && !photoUrl.trim().isEmpty()) {
            layoutNoPhoto.setVisibility(View.GONE);
            Glide.with(this).load(photoUrl).centerCrop()
                    .placeholder(R.color.mod_placeholder).error(R.color.mod_placeholder)
                    .into(ivReportPhoto);
        } else {
            ivReportPhoto.setImageDrawable(null);
            layoutNoPhoto.setVisibility(View.VISIBLE);
        }

        displayAIReview(document);
    }

    private void loadReporter(String userId) {
        FirebaseFirestore.getInstance().collection("users").document(userId).get()
                .addOnSuccessListener(doc -> {
                    String name = doc.exists() ? doc.getString("displayName") : null;
                    String shown = name != null && !name.trim().isEmpty()
                            ? name.trim() : getString(R.string.mod_reporter_default);
                    // Badges du résident (🥉🥈🥇)
                    if (doc.exists()) {
                        Long pts = doc.getLong("points");
                        Object b = doc.get("badges");
                        java.util.List<String> list = new java.util.ArrayList<>();
                        if (b instanceof java.util.List) for (Object o : (java.util.List<?>) b) if (o != null) list.add(o.toString());
                        String medals = tn.isims.tp.ecotrack.utils.BadgeUtils.emojis(list, pts != null ? pts : 0);
                        if (!medals.isEmpty()) shown = shown + "  " + medals;
                    }
                    tvReporter.setText(shown);
                    String photo = doc.exists() ? doc.getString("photoUrl") : null;
                    if (photo != null && !photo.isEmpty()) {
                        ivReporterAvatar.setPadding(0, 0, 0, 0);
                        ivReporterAvatar.setImageTintList(null);
                        Glide.with(this).load(photo).circleCrop().into(ivReporterAvatar);
                    }
                })
                .addOnFailureListener(e -> tvReporter.setText(R.string.mod_reporter_default));
    }

    private void renderFeedbackHistory(List<DocumentSnapshot> messages) {
        llFeedbackHistory.removeAllViews();
        int count = 0;
        for (DocumentSnapshot m : messages) {
            String text = m.getString("message");
            if (text == null || text.trim().isEmpty()) continue;
            count++;
            View item = getLayoutInflater().inflate(R.layout.item_feedback_message, llFeedbackHistory, false);
            TextView tvType = item.findViewById(R.id.tvFeedbackType);
            ((TextView) item.findViewById(R.id.tvFeedbackText)).setText(text.trim());

            String type = m.getString("type");
            int label = 0;
            if ("CORRECTION".equals(type)) label = R.string.feedback_type_correction;
            else if ("STATUS".equals(type)) label = R.string.feedback_type_status;
            else if ("REFUSED".equals(type)) label = R.string.feedback_type_refused;
            if (label != 0) { tvType.setVisibility(View.VISIBLE); tvType.setText(label); }

            String author = m.getString("moderatorName");
            if (author == null || author.trim().isEmpty()) author = getString(R.string.moderator_default_name);
            Timestamp at = m.getTimestamp("createdAt");
            ((TextView) item.findViewById(R.id.tvFeedbackMeta)).setText(getString(R.string.feedback_meta,
                    author, at != null ? formatDate(at.toDate()) : "…"));
            llFeedbackHistory.addView(item);
        }
        tvNoFeedback.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
    }

    private void updateStatusUI() {
        tvStatus.setText(StatusUtils.moderatorLabel(this, currentStatus));
        tvStatus.setTextColor(ContextCompat.getColor(this, StatusUtils.colorRes(currentStatus)));
        tvStatus.setBackgroundResource(StatusUtils.backgroundRes(currentStatus));

        // Frise
        boolean refused = StatusUtils.REFUSE.equals(currentStatus);
        int step = StatusUtils.step(currentStatus);
        int on = ContextCompat.getColor(this, refused ? R.color.status_refused : R.color.mod_green);
        int off = ContextCompat.getColor(this, R.color.mod_border);
        for (int i = 0; i < stepDots.length; i++) {
            stepDots[i].setBackgroundTintList(ColorStateList.valueOf(i < step ? on : off));
        }
        for (int i = 0; i < stepLines.length; i++) {
            stepLines[i].setBackgroundColor(i + 1 < step ? on : off);
        }

        updateActions();
    }

    private void updateActions() {
        btnPrimaryAction.setVisibility(View.VISIBLE);
        btnSecondaryAction.setVisibility(View.GONE);
        layoutModerationExtra.setVisibility(View.VISIBLE);
        btnRequestCorrection.setVisibility(View.VISIBLE);
        btnRejectReport.setVisibility(View.VISIBLE);
        btnDeleteClosed.setVisibility(View.GONE);
        setActionsEnabled(!isSaving);

        switch (currentStatus) {
            case StatusUtils.SOUMIS:
                tvActionHint.setText(R.string.mod_hint_new);
                btnPrimaryAction.setText(R.string.mod_action_start_review);
                btnPrimaryAction.setIconResource(R.drawable.ic_play);
                break;
            case StatusUtils.EN_EXAMEN:
                tvActionHint.setText(R.string.mod_hint_review);
                btnPrimaryAction.setText(R.string.mod_action_start_work);
                btnPrimaryAction.setIconResource(R.drawable.ic_play);
                btnSecondaryAction.setVisibility(View.VISIBLE);
                btnSecondaryAction.setText(R.string.mod_action_mark_resolved);
                break;
            case StatusUtils.EN_COURS:
                tvActionHint.setText(R.string.mod_hint_progress);
                btnPrimaryAction.setText(R.string.mod_action_confirm_resolution);
                btnPrimaryAction.setIconResource(R.drawable.ic_check_circle);
                btnSecondaryAction.setVisibility(View.VISIBLE);
                btnSecondaryAction.setText(R.string.mod_action_back_review);
                // En cours : on termine ou on revient en examen (pas de correction / refus ici)
                layoutModerationExtra.setVisibility(View.GONE);
                break;
            case StatusUtils.RESOLU:
            case StatusUtils.REFUSE:
            default:
                tvActionHint.setText(StatusUtils.RESOLU.equals(currentStatus)
                        ? R.string.mod_hint_resolved : R.string.mod_hint_refused);
                btnPrimaryAction.setVisibility(View.GONE);
                layoutModerationExtra.setVisibility(View.GONE);
                btnDeleteClosed.setVisibility(View.VISIBLE);
                break;
        }
        // Le résident a corrigé son signalement : on le signale au modérateur
        if (editedByResident && (StatusUtils.SOUMIS.equals(currentStatus) || StatusUtils.EN_EXAMEN.equals(currentStatus))) {
            tvActionHint.setText(getString(R.string.report_edited_badge) + "\n" + tvActionHint.getText());
        }
    }

    /** Supprime un signalement clôturé (et ses retours / historique). */
    private void confirmDeleteReport() {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_report_title)
                .setMessage(R.string.mod_delete_report_message)
                .setNegativeButton(R.string.action_cancel_v2, null)
                .setPositiveButton(R.string.action_delete, (d, w) -> deleteReport())
                .show();
    }

    private void deleteReport() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        com.google.firebase.firestore.DocumentReference ref = db.collection("reports").document(reportId);
        btnDeleteClosed.setEnabled(false);
        deleting = true;
        com.google.android.gms.tasks.Tasks.whenAllComplete(
                ref.collection("feedback").get(), ref.collection("history").get())
                .continueWithTask(t -> {
                    com.google.firebase.firestore.WriteBatch batch = db.batch();
                    for (com.google.android.gms.tasks.Task<?> sub : t.getResult()) {
                        if (!sub.isSuccessful()) continue;
                        for (com.google.firebase.firestore.DocumentSnapshot d
                                : ((com.google.firebase.firestore.QuerySnapshot) sub.getResult()).getDocuments()) {
                            batch.delete(d.getReference());
                        }
                    }
                    batch.delete(ref);
                    return batch.commit();
                })
                .addOnSuccessListener(r -> {
                    Toast.makeText(this, R.string.delete_report_done, Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    deleting = false;
                    btnDeleteClosed.setEnabled(true);
                    Toast.makeText(this, tn.isims.tp.ecotrack.utils.FirebaseErrors.message(this, e),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void setActionsEnabled(boolean enabled) {
        btnPrimaryAction.setEnabled(enabled);
        btnSecondaryAction.setEnabled(enabled);
        btnRequestCorrection.setEnabled(enabled);
        btnRejectReport.setEnabled(enabled);
    }

    // =====================================================
    // ACTIONS
    // =====================================================

    private void confirmResolution() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.mod_confirm_resolution_title)
                .setMessage(getString(R.string.mod_confirm_resolution_msg,
                        ReportModerationService.POINTS_FOR_RESOLVED_REPORT))
                .setPositiveButton(R.string.action_confirm, (d, w) -> updateStatus(StatusUtils.RESOLU, null))
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void showRejectDialog() {
        showTextDialog(R.string.mod_reject_title, R.string.mod_reject_hint, "", R.string.mod_reject,
                text -> updateStatus(StatusUtils.REFUSE, text), R.string.mod_reject_reason_required);
    }

    private void showCorrectionDialog() {
        String prefill = aiCorrectionMessage != null && !aiCorrectionMessage.trim().isEmpty()
                ? aiCorrectionMessage.trim() : getString(R.string.mod_correction_default);
        showTextDialog(R.string.mod_correction_title, R.string.mod_correction_hint, prefill, R.string.action_send,
                text -> sendFeedback(text, "CORRECTION"), R.string.mod_feedback_empty_error);
    }

    private interface TextCallback { void onText(String text); }

    /** Petite boîte de saisie réutilisable (refus / correction). Le texte est obligatoire. */
    private void showTextDialog(int title, int hint, String prefill, int positive,
                                TextCallback callback, int requiredError) {
        View container = getLayoutInflater().inflate(R.layout.dialog_text_input, null);
        TextInputLayout til = container.findViewById(R.id.tilDialogInput);
        TextInputEditText et = container.findViewById(R.id.etDialogInput);
        til.setHint(getString(hint));
        et.setText(prefill);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setView(container)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(positive, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = et.getText() != null ? et.getText().toString().trim() : "";
            if (text.isEmpty()) { til.setError(getString(requiredError)); return; }
            dialog.dismiss();
            callback.onText(text);
        }));
        dialog.show();
    }

    private void updateStatus(String newStatus, String note) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) { Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show(); return; }
        if (isSaving) return;
        isSaving = true;
        setActionsEnabled(false);

        moderationService.updateStatus(reportId, newStatus, note, user.getUid(), moderatorName(user), error -> {
            isSaving = false;
            setActionsEnabled(true);
            if (error == null) {
                // L'écran se met à jour tout seul grâce à l'écoute temps réel ; on reste sur la page.
                Snackbar.make(root, getString(R.string.mod_status_updated,
                        StatusUtils.moderatorLabel(this, newStatus)), Snackbar.LENGTH_SHORT).show();
            } else {
                Snackbar.make(root, getString(R.string.mod_update_failed,
                        tn.isims.tp.ecotrack.utils.FirebaseErrors.message(this, error)),
                        Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void sendFeedback(String message, String type) {
        String text = message == null ? "" : message.trim();
        if (text.isEmpty()) {
            etFeedback.setError(getString(R.string.mod_feedback_empty_error));
            return;
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) { Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show(); return; }

        btnSendFeedback.setEnabled(false);
        btnSendFeedback.setImageAlpha(0);
        progressSendFeedback.setVisibility(View.VISIBLE);

        moderationService.sendFeedback(reportId, text, type, user.getUid(), moderatorName(user), error -> {
            btnSendFeedback.setEnabled(true);
            btnSendFeedback.setImageAlpha(255);
            progressSendFeedback.setVisibility(View.GONE);
            if (error == null) {
                if ("NOTE".equals(type)) etFeedback.setText("");
                Snackbar.make(root, R.string.mod_feedback_sent, Snackbar.LENGTH_SHORT).show();
            } else {
                Snackbar.make(root, getString(R.string.mod_update_failed,
                        tn.isims.tp.ecotrack.utils.FirebaseErrors.message(this, error)),
                        Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private String moderatorName(FirebaseUser user) {
        String name = user.getDisplayName();
        return name == null || name.trim().isEmpty() ? getString(R.string.moderator_default_name) : name;
    }

    private String formatDate(Date date) {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
                getResources().getConfiguration().getLocales().get(0)).format(date);
    }

    private void openLocationMap() {
        if (reportLocation == null) {
            Toast.makeText(this, R.string.location_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, ReportLocationMapActivity.class);
        intent.putExtra("latitude", reportLocation.getLatitude());
        intent.putExtra("longitude", reportLocation.getLongitude());
        intent.putExtra("reportCategory", tvCategory.getText().toString());
        intent.putExtra("targetReportId", reportId);
        startActivity(intent);
    }

    // =====================================================
    // ANALYSE IA (logique d'origine conservée)
    // =====================================================

    @SuppressWarnings("unchecked")
    private void displayAIReview(DocumentSnapshot document) {
        Object aiReviewObject = document.get("aiReview");
        if (!(aiReviewObject instanceof Map)) {
            cardAIAnalysis.setVisibility(View.GONE);
            aiCorrectionMessage = "";
            return;
        }
        Map<String, Object> aiReview = (Map<String, Object>) aiReviewObject;
        cardAIAnalysis.setVisibility(View.VISIBLE);

        String overallStatus = getAIValue(aiReview, "overallStatus", "UNCERTAIN");
        switch (overallStatus.toUpperCase()) {
            case "CLEAN":
                styleAiStatus(getString(R.string.ai_badge_clean), "#E1F5E8", "#1B7F43"); break;
            case "FLAGGED":
                styleAiStatus(getString(R.string.ai_badge_flagged), "#FCE4E4", "#B3261E"); break;
            case "UNCERTAIN":
                styleAiStatus(getString(R.string.ai_badge_uncertain), "#FFF3D6", "#8A5700"); break;
            default:
                styleAiStatus(getString(R.string.ai_badge_unknown), "#EEEEEE", "#555555"); break;
        }

        Object human = aiReview.get("humanReviewRequired");
        boolean humanReviewRequired = human instanceof Boolean && (Boolean) human;
        tvHumanReviewRequired.setVisibility(humanReviewRequired ? View.VISIBLE : View.GONE);
        if (humanReviewRequired) {
            tvHumanReviewRequired.setText(getString(R.string.ai_human_review));
        }

        String checks = getString(R.string.ai_text_safety) + translateAIValue(getAIValue(aiReview, "textSafety", "UNCERTAIN"))
                + getString(R.string.ai_description_clarity) + translateAIValue(getAIValue(aiReview, "textClarity", "UNCERTAIN"))
                + getString(R.string.ai_image_safety) + translateAIValue(getAIValue(aiReview, "imageSafety", "UNCERTAIN"))
                + getString(R.string.ai_env_relevance) + translateAIValue(getAIValue(aiReview, "environmentalRelevance", "UNCERTAIN"))
                + getString(R.string.ai_issue_type) + translateEnvironmentalIssue(getAIValue(aiReview, "environmentalIssue", "NONE"))
                + getString(R.string.ai_consistency) + translateAIValue(getAIValue(aiReview, "imageTextConsistency", "UNCERTAIN"));
        String textIssues = getAIValue(aiReview, "textIssues", "");
        if (!textIssues.trim().isEmpty()) checks += getString(R.string.ai_issues_detected) + textIssues;
        tvAiChecks.setText(checks);

        String explanation = getAIValue(aiReview, "explanation", "");
        tvAiExplanation.setText(explanation.trim().isEmpty() ? getString(R.string.ai_no_explanation) : explanation);

        aiCorrectionMessage = getAIValue(aiReview, "correctionMessage", "");
        if (aiCorrectionMessage.trim().isEmpty()) {
            tvAiCorrectionMessage.setVisibility(View.GONE);
        } else {
            tvAiCorrectionMessage.setVisibility(View.VISIBLE);
            tvAiCorrectionMessage.setText(getString(R.string.ai_suggested_correction) + aiCorrectionMessage);
        }

        tvAiConfidence.setText(getString(R.string.ai_confidence) + translateAIValue(getAIValue(aiReview, "confidence", "UNKNOWN")));
    }

    private void styleAiStatus(String text, String bg, String fg) {
        tvAiStatus.setText(text);
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(Color.parseColor(bg));
        d.setCornerRadius(50 * getResources().getDisplayMetrics().density);
        tvAiStatus.setBackground(d);
        tvAiStatus.setTextColor(Color.parseColor(fg));
    }

    private String getAIValue(Map<String, Object> data, String key, String defaultValue) {
        Object value = data.get(key);
        return value == null ? defaultValue : String.valueOf(value);
    }

    private String translateAIValue(String value) {
        if (value == null) return getString(R.string.ai_v_na);
        switch (value.toUpperCase()) {
            case "CLEAN": return getString(R.string.ai_v_clean);
            case "FLAGGED": return getString(R.string.ai_v_flagged);
            case "UNCERTAIN": return getString(R.string.ai_v_uncertain);
            case "CLEAR": return getString(R.string.ai_v_clear);
            case "VAGUE": return getString(R.string.ai_v_vague);
            case "INCOHERENT": return getString(R.string.ai_v_inconsistent);
            case "RELEVANT": return getString(R.string.ai_v_relevant);
            case "NOT_RELEVANT": return getString(R.string.ai_v_not_relevant);
            case "MATCH": return getString(R.string.ai_v_match);
            case "MISMATCH": return getString(R.string.ai_v_mismatch);
            case "LOW": return getString(R.string.ai_v_low);
            case "MEDIUM": return getString(R.string.ai_v_medium);
            case "HIGH": return getString(R.string.ai_v_high);
            case "UNKNOWN": return getString(R.string.ai_v_na);
            default: return value;
        }
    }

    private String translateEnvironmentalIssue(String value) {
        if (value == null) return getString(R.string.ai_v_undetermined);
        switch (value.toUpperCase()) {
            case "GARBAGE": return getString(R.string.ai_v_waste);
            case "POLLUTION": return getString(R.string.ai_v_pollution);
            case "WASTEWATER": return getString(R.string.ai_v_sewage);
            case "ENVIRONMENTAL_DAMAGE": return getString(R.string.ai_v_damage);
            case "OTHER": return getString(R.string.ai_v_other);
            case "NONE": return getString(R.string.ai_v_none);
            default: return value;
        }
    }
}
