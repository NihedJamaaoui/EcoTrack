package tn.isims.tp.ecotrack;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import tn.isims.tp.ecotrack.utils.SessionGuard;
import tn.isims.tp.ecotrack.utils.StatusUtils;

/**
 * Détail d'un signalement côté résident.
 * Tout est en TEMPS RÉEL : dès que le modérateur change le statut ou envoie un retour privé,
 * l'écran se met à jour sans recharger.
 */
public class ReportDetailActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private String reportId;

    private ImageView ivPhoto;
    private TextView tvCategory, tvDate, tvDescription;
    private TextView tvLocation, tvModeratorNote, tvStatus, tvRefusedInfo;
    private LinearLayout llFeedbackMessages;

    private View dot1, dot2, dot3, dot4;
    private View photoPlaceholder;

    private MaterialCardView cardReport, cardTimeline, cardModeratorNote;

    private ListenerRegistration reportListener;
    private ListenerRegistration feedbackListener;

    private String lastStatus = null;
    private boolean noteCardShown = false;
    private boolean hasFeedbackMessages = false;
    private String legacyNote = null;
    private boolean isOwner = false;
    private boolean deleting = false;
    private DocumentSnapshot currentDoc;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report_detail);

        db = FirebaseFirestore.getInstance();

        bindViews();
        findViewById(R.id.btnBack).setOnClickListener(v -> {
            finish();
            overridePendingTransition(R.anim.activity_enter, R.anim.activity_exit);
        });
        playEntranceAnimations();

        reportId = getIntent().getStringExtra("reportId");
        if (reportId == null || reportId.trim().isEmpty()) {
            Toast.makeText(this, R.string.report_invalid_id, Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (reportId != null) startListening();
    }

    @Override
    protected void onResume() {
        super.onResume();
        SessionGuard.check(this);
    }

    @Override
    protected void onStop() {
        if (reportListener != null) { reportListener.remove(); reportListener = null; }
        if (feedbackListener != null) { feedbackListener.remove(); feedbackListener = null; }
        super.onStop();
    }

    private void bindViews() {
        ivPhoto = findViewById(R.id.ivPhoto);
        photoPlaceholder = findViewById(R.id.photoPlaceholder);
        tvCategory = findViewById(R.id.tvCategory);
        tvDate = findViewById(R.id.tvDate);
        tvDescription = findViewById(R.id.tvDescription);
        tvLocation = findViewById(R.id.tvLocation);
        tvModeratorNote = findViewById(R.id.tvModeratorNote);
        tvStatus = findViewById(R.id.tvStatus);
        tvRefusedInfo = findViewById(R.id.tvRefusedInfo);
        llFeedbackMessages = findViewById(R.id.llFeedbackMessages);
        dot1 = findViewById(R.id.dot1);
        dot2 = findViewById(R.id.dot2);
        dot3 = findViewById(R.id.dot3);
        dot4 = findViewById(R.id.dot4);
        cardReport = findViewById(R.id.cardReport);
        cardTimeline = findViewById(R.id.cardTimeline);
        cardModeratorNote = findViewById(R.id.cardModeratorNote);
    }

    // =========================================================
    // TEMPS RÉEL
    // =========================================================

    private void startListening() {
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
                            Toast.makeText(this, R.string.report_not_found, Toast.LENGTH_SHORT).show();
                            finish();
                            return;
                        }
                        // Les retours du modérateur sont privés : visibles seulement par l'auteur
                        com.google.firebase.auth.FirebaseUser me =
                                com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                        isOwner = me != null && me.getUid().equals(doc.getString("userId"));
                        currentDoc = doc;
                        displayReport(doc);
                        updateOwnerActions(doc);
                        if (isOwner) {
                            markFeedbackAsRead(doc);
                            startFeedbackListener();
                        } else {
                            legacyNote = null;
                            updateNoteCard();
                        }
                    });
        }
    }

    /** Historique des retours privés envoyés par le modérateur (auteur uniquement). */
    private void startFeedbackListener() {
        if (feedbackListener == null) {
            feedbackListener = db.collection("reports").document(reportId)
                    .collection("feedback")
                    .orderBy("createdAt", Query.Direction.ASCENDING)
                    .addSnapshotListener((query, error) -> {
                        if (error != null || query == null) return; // on garde l'ancien format
                        renderFeedback(query.getDocuments());
                    });
        }
    }

    // =========================================================
    // MODIFIER / SUPPRIMER (auteur uniquement)
    // =========================================================

    /**
     * Modifier : tant que le signalement est « Soumis » ou « En examen »
     * (notamment après une demande de correction du modérateur).
     * Supprimer : tant qu'il n'est pas « En cours » ni « Résolu ».
     */
    private void updateOwnerActions(DocumentSnapshot doc) {
        View card = findViewById(R.id.cardOwnerActions);
        String status = StatusUtils.normalize(doc.getString("status"));
        boolean canEdit = isOwner && (StatusUtils.SOUMIS.equals(status) || StatusUtils.EN_EXAMEN.equals(status));
        boolean canDelete = canEdit || (isOwner && StatusUtils.REFUSE.equals(status));
        card.setVisibility(canEdit || canDelete ? View.VISIBLE : View.GONE);
        if (!(canEdit || canDelete)) return;

        boolean correction = canEdit && Boolean.TRUE.equals(doc.getBoolean("correctionRequested"));
        findViewById(R.id.tvCorrectionBanner).setVisibility(correction ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.tvOwnerActionsHint)).setText(canEdit
                ? R.string.owner_actions_hint : R.string.owner_actions_hint_refused);

        View btnEdit = findViewById(R.id.btnEditReport);
        btnEdit.setVisibility(canEdit ? View.VISIBLE : View.GONE);
        btnEdit.setOnClickListener(v -> showEditDialog());
        findViewById(R.id.btnDeleteReport).setOnClickListener(v -> confirmDelete());
    }

    private void showEditDialog() {
        if (currentDoc == null) return;
        View view = getLayoutInflater().inflate(R.layout.dialog_edit_report, null);
        com.google.android.material.textfield.MaterialAutoCompleteTextView category =
                view.findViewById(R.id.autoEditCategory);
        com.google.android.material.textfield.TextInputLayout tilDescription = view.findViewById(R.id.tilEditDescription);
        com.google.android.material.textfield.TextInputEditText description = view.findViewById(R.id.etEditDescription);

        String[] categories = {getString(R.string.cat_illegal_dump), getString(R.string.cat_overflowing_bin),
                getString(R.string.cat_waste), getString(R.string.cat_other)};
        category.setAdapter(new android.widget.ArrayAdapter<>(this, R.layout.item_category, categories));
        category.setText(currentDoc.getString("category"), false);
        description.setText(currentDoc.getString("description"));

        androidx.appcompat.app.AlertDialog dialog = new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.edit_report_title)
                .setView(view)
                .setNegativeButton(R.string.action_cancel_v2, null)
                .setPositiveButton(R.string.action_save, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String cat = category.getText() != null ? category.getText().toString().trim() : "";
                    String desc = description.getText() != null ? description.getText().toString().trim() : "";
                    if (desc.isEmpty()) {
                        tilDescription.setError(getString(R.string.rep_add_description));
                        return;
                    }
                    java.util.Map<String, Object> updates = new java.util.HashMap<>();
                    if (!cat.isEmpty()) updates.put("category", cat);
                    updates.put("description", desc);
                    updates.put("correctionRequested", false);
                    updates.put("editedByResident", true);
                    updates.put("residentEditedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
                    v.setEnabled(false);
                    currentDoc.getReference().update(updates)
                            .addOnSuccessListener(r -> {
                                dialog.dismiss();
                                Toast.makeText(this, R.string.edit_report_saved, Toast.LENGTH_LONG).show();
                            })
                            .addOnFailureListener(e -> {
                                v.setEnabled(true);
                                Toast.makeText(this, tn.isims.tp.ecotrack.utils.FirebaseErrors.message(this, e),
                                        Toast.LENGTH_LONG).show();
                            });
                }));
        dialog.show();
    }

    private void confirmDelete() {
        if (currentDoc == null) return;
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_report_title)
                .setMessage(R.string.delete_report_message)
                .setNegativeButton(R.string.action_cancel_v2, null)
                .setPositiveButton(R.string.action_delete, (d, w) -> {
                    deleting = true;
                    currentDoc.getReference().delete()
                            .addOnSuccessListener(r -> {
                                Toast.makeText(this, R.string.delete_report_done, Toast.LENGTH_SHORT).show();
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                deleting = false;
                                Toast.makeText(this, tn.isims.tp.ecotrack.utils.FirebaseErrors.message(this, e),
                                        Toast.LENGTH_LONG).show();
                            });
                })
                .show();
    }

    /** Le résident a vu le retour : on retire le badge « nouveau retour ». */
    private void markFeedbackAsRead(DocumentSnapshot doc) {
        if (Boolean.TRUE.equals(doc.getBoolean("unreadFeedback"))) {
            doc.getReference().update("unreadFeedback", false)
                    .addOnFailureListener(e -> { /* pas bloquant */ });
        }
    }

    // =========================================================
    // AFFICHAGE
    // =========================================================

    private void displayReport(DocumentSnapshot doc) {
        String category = doc.getString("category");
        tvCategory.setText(category != null ? category : getString(R.string.report_default_title));

        String description = doc.getString("description");
        tvDescription.setText(description != null && !description.trim().isEmpty()
                ? description : getString(R.string.no_description_available));

        String photoUrl = doc.getString("photoUrl");
        if (photoUrl != null && !photoUrl.trim().isEmpty()) {
            photoPlaceholder.setVisibility(View.GONE);
            ivPhoto.setVisibility(View.VISIBLE);
            Glide.with(this).load(photoUrl).centerCrop()
                    .placeholder(R.color.green_light).error(R.color.green_light).into(ivPhoto);
        } else {
            ivPhoto.setVisibility(View.GONE);
            photoPlaceholder.setVisibility(View.VISIBLE);
        }

        Timestamp ts = doc.getTimestamp("createdAt");
        tvDate.setText(ts != null ? formatDate(ts.toDate()) : getString(R.string.date_unavailable));

        GeoPoint location = doc.getGeoPoint("location");
        tvLocation.setText(location != null
                ? String.format(Locale.US, "📍 %.5f, %.5f", location.getLatitude(), location.getLongitude())
                : getString(R.string.location_unavailable));

        // Ancien format : un seul retour stocké dans « moderatorNote »
        legacyNote = isOwner ? doc.getString("moderatorNote") : null;
        updateNoteCard();

        updateTimeline(doc.getString("status"));
    }

    private void renderFeedback(List<DocumentSnapshot> messages) {
        llFeedbackMessages.removeAllViews();
        hasFeedbackMessages = false;
        for (DocumentSnapshot m : messages) {
            String text = m.getString("message");
            if (text == null || text.trim().isEmpty()) continue;
            hasFeedbackMessages = true;

            View item = getLayoutInflater().inflate(R.layout.item_feedback_message, llFeedbackMessages, false);
            TextView tvType = item.findViewById(R.id.tvFeedbackType);
            TextView tvText = item.findViewById(R.id.tvFeedbackText);
            TextView tvMeta = item.findViewById(R.id.tvFeedbackMeta);

            tvText.setText(text.trim());

            String type = m.getString("type");
            int typeLabel = 0;
            if ("CORRECTION".equals(type)) typeLabel = R.string.feedback_type_correction;
            else if ("STATUS".equals(type)) typeLabel = R.string.feedback_type_status;
            else if ("REFUSED".equals(type)) typeLabel = R.string.feedback_type_refused;
            if (typeLabel != 0) {
                tvType.setVisibility(View.VISIBLE);
                tvType.setText(typeLabel);
            }

            String author = m.getString("moderatorName");
            if (author == null || author.trim().isEmpty()) author = getString(R.string.moderator_default_name);
            Timestamp at = m.getTimestamp("createdAt");
            tvMeta.setText(getString(R.string.feedback_meta, author,
                    at != null ? formatDate(at.toDate()) : "…"));

            llFeedbackMessages.addView(item);
        }
        updateNoteCard();
    }

    /** Affiche la carte « Retour privé » si au moins un retour existe. */
    private void updateNoteCard() {
        boolean showLegacy = !hasFeedbackMessages && legacyNote != null && !legacyNote.trim().isEmpty();
        tvModeratorNote.setVisibility(showLegacy ? View.VISIBLE : View.GONE);
        if (showLegacy) tvModeratorNote.setText(legacyNote.trim());

        boolean visible = hasFeedbackMessages || showLegacy;
        cardModeratorNote.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible && !noteCardShown) {
            noteCardShown = true;
            cardModeratorNote.setAlpha(0f);
            cardModeratorNote.setTranslationY(25f);
            cardModeratorNote.animate().alpha(1f).translationY(0f).setDuration(450).setStartDelay(150).start();
        }
    }

    private void updateTimeline(String rawStatus) {
        String status = StatusUtils.normalize(rawStatus);
        boolean changed = !status.equals(lastStatus);
        lastStatus = status;

        tvStatus.setText(StatusUtils.label(this, status));
        tvStatus.setTextColor(ContextCompat.getColor(this, StatusUtils.colorRes(status)));
        tvRefusedInfo.setVisibility(StatusUtils.REFUSE.equals(status) ? View.VISIBLE : View.GONE);

        int activeStep = StatusUtils.step(status);
        int active = ContextCompat.getColor(this, StatusUtils.REFUSE.equals(status)
                ? R.color.status_refused : R.color.green_primary);
        int inactive = 0xFFB0BDB4;

        View[] dots = {dot1, dot2, dot3, dot4};
        for (int i = 0; i < dots.length; i++) {
            dots[i].setBackgroundTintList(ColorStateList.valueOf(i + 1 <= activeStep ? active : inactive));
            if (changed) {
                dots[i].setScaleX(0.5f);
                dots[i].setScaleY(0.5f);
                dots[i].setAlpha(0f);
                dots[i].animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(350)
                        .setStartDelay(i * 120L).setInterpolator(new DecelerateInterpolator()).start();
            }
        }
        if (changed) {
            tvStatus.setAlpha(0f);
            tvStatus.animate().alpha(1f).setDuration(400).start();
        }
    }

    private String formatDate(Date date) {
        return DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT,
                getResources().getConfiguration().getLocales().get(0)).format(date);
    }

    private void playEntranceAnimations() {
        animateCard(cardReport, 0);
        animateCard(cardTimeline, 120);
    }

    private void animateCard(View view, long delay) {
        if (view == null) return;
        view.setAlpha(0f);
        view.setTranslationY(35f);
        view.animate().alpha(1f).translationY(0f).setDuration(500).setStartDelay(delay)
                .setInterpolator(new DecelerateInterpolator()).start();
    }
}
