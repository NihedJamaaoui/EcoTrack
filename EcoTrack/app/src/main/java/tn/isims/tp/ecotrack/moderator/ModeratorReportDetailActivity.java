
package tn.isims.tp.ecotrack.moderator;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;

import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.services.ReportModerationService;

public class ModeratorReportDetailActivity extends AppCompatActivity {

 private String reportId;
 private String currentStatus = "SOUMIS";

 private GeoPoint reportLocation;

 private ImageView ivReportPhoto;

 private TextView tvCategory;
 private TextView tvStatus;
 private TextView tvDescription;
 private TextView tvReporter;
 private TextView tvLocation;
 private TextView tvActionHint;

 private MaterialCardView cardStatus;
 private MaterialCardView cardLocation;

 private TextInputEditText etModeratorNote;

 private MaterialButton btnPrimaryAction;
 private MaterialButton btnSecondaryAction;

 private final ReportModerationService moderationService =
         new ReportModerationService();

 private boolean isSaving = false;

 @Override
 protected void onCreate(Bundle savedInstanceState) {
  super.onCreate(savedInstanceState);

  setContentView(R.layout.activity_moderator_report_detail);

  initializeViews();
  setupListeners();

  reportId = getIntent().getStringExtra("reportId");

  if (reportId == null || reportId.trim().isEmpty()) {

   Toast.makeText(
           this,
           "Identifiant du signalement manquant",
           Toast.LENGTH_LONG
   ).show();

   finish();
   return;
  }

  loadReport();
 }

 // =====================================================
 // INITIALISATION
 // =====================================================

 private void initializeViews() {

  ivReportPhoto = findViewById(R.id.ivReportPhoto);

  tvCategory = findViewById(R.id.tvDetailCategory);
  tvStatus = findViewById(R.id.tvDetailStatus);
  tvDescription = findViewById(R.id.tvDetailDescription);
  tvReporter = findViewById(R.id.tvDetailReporter);
  tvLocation = findViewById(R.id.tvDetailLocation);
  tvActionHint = findViewById(R.id.tvActionHint);

  cardStatus = findViewById(R.id.cardStatus);
  cardLocation = findViewById(R.id.cardLocation);

  etModeratorNote = findViewById(R.id.etModeratorNote);

  btnPrimaryAction = findViewById(R.id.btnPrimaryAction);
  btnSecondaryAction = findViewById(R.id.btnSecondaryAction);
 }

 private void setupListeners() {

  findViewById(R.id.btnBack).setOnClickListener(v -> finish());

  cardLocation.setOnClickListener(v -> openLocationMap());

  btnPrimaryAction.setOnClickListener(v -> {

   if (isSaving) return;

   switch (currentStatus) {

    case "SOUMIS":
     updateStatus("EN_EXAMEN");
     break;

    case "EN_EXAMEN":
     updateStatus("EN_COURS");
     break;

    case "EN_COURS":
     confirmResolution();
     break;
   }
  });

  btnSecondaryAction.setOnClickListener(v -> {

   if (isSaving) return;

   if ("EN_EXAMEN".equals(currentStatus)) {
    confirmResolution();
   }

   else if ("EN_COURS".equals(currentStatus)) {
    updateStatus("EN_EXAMEN");
   }
  });
 }

 // =====================================================
 // CHARGEMENT FIRESTORE
 // =====================================================

 private void loadReport() {

  FirebaseFirestore.getInstance()
          .collection("reports")
          .document(reportId)
          .get()
          .addOnSuccessListener(this::displayReport)
          .addOnFailureListener(e -> {

           Toast.makeText(
                   this,
                   "Erreur de chargement : " + e.getMessage(),
                   Toast.LENGTH_LONG
           ).show();
          });
 }
 private void loadReporterName(String userId) {

  if (userId == null || userId.trim().isEmpty()) {
   tvReporter.setText("Résident");
   return;
  }

  FirebaseFirestore.getInstance()
          .collection("users")
          .document(userId)
          .get()
          .addOnSuccessListener(document -> {

           if (document.exists()) {

            String displayName = document.getString("displayName");

            if (displayName != null && !displayName.trim().isEmpty()) {
             tvReporter.setText(displayName.trim());
            } else {
             tvReporter.setText("Résident");
            }

           } else {
            tvReporter.setText("Résident");
           }
          })
          .addOnFailureListener(error -> {
           tvReporter.setText("Résident");
          });
 }
 private void displayReport(DocumentSnapshot document) {

  if (!document.exists()) {

   Toast.makeText(
           this,
           "Signalement introuvable",
           Toast.LENGTH_LONG
   ).show();

   finish();
   return;
  }

  // CATEGORIE

  String category = document.getString("category");

  if (category == null || category.trim().isEmpty()) {
   category = "Catégorie non renseignée";
  }

  tvCategory.setText(category);

  // DESCRIPTION

  String description = document.getString("description");

  if (description == null || description.trim().isEmpty()) {
   description = "Aucune description fournie.";
  }

  tvDescription.setText(description);

  // DECLARANT

  String userId = document.getString("userId");
  loadReporterName(userId);
  if (userId == null || userId.trim().isEmpty()) {
   userId = "Non renseigné";
  }

  tvReporter.setText(userId);

  // STATUT

  currentStatus = document.getString("status");

  if (currentStatus == null || currentStatus.trim().isEmpty()) {
   currentStatus = "SOUMIS";
  }

  updateStatusUI();

  // LOCALISATION

  reportLocation = document.getGeoPoint("location");

  if (reportLocation != null) {

   tvLocation.setText(
           String.format(
                   java.util.Locale.getDefault(),
                   "Latitude %.5f  •  Longitude %.5f",
                   reportLocation.getLatitude(),
                   reportLocation.getLongitude()
           )
   );

   cardLocation.setEnabled(true);

  } else {

   tvLocation.setText("Localisation non disponible");
   cardLocation.setEnabled(false);
   cardLocation.setAlpha(0.6f);
  }

  // PHOTO

  String photoUrl = document.getString("photoUrl");

  if (photoUrl != null && !photoUrl.trim().isEmpty()) {

   ivReportPhoto.setVisibility(View.VISIBLE);

   Glide.with(this)
           .load(photoUrl)
           .centerCrop()
           .placeholder(R.color.mod_placeholder)
           .error(R.color.mod_placeholder)
           .into(ivReportPhoto);

  } else {

   ivReportPhoto.setVisibility(View.GONE);
  }

  // NOTE EXISTANTE

  String moderatorNote = document.getString("moderatorNote");

  if (moderatorNote != null) {
   etModeratorNote.setText(moderatorNote);
  }

  // =================================================
  // RESIDENT INTEGRATION : AI MODERATION RESULT
  // Keep commented until the Resident/backend module
  // is integrated.
  // =================================================

        /*
        String aiStatus = document.getString("moderationStatus");
        String aiSummary = document.getString("aiSummary");

        TextView tvAiModerationStatus =
                findViewById(R.id.tvAiModerationStatus);

        TextView tvAiModerationDetails =
                findViewById(R.id.tvAiModerationDetails);

        tvAiModerationStatus.setText(aiStatus);
        tvAiModerationDetails.setText(aiSummary);
        */

  // =================================================
  // RESIDENT INTEGRATION : REJECTION
  // Keep commented until the Resident module is ready.
  // =================================================

        /*
        MaterialButton btnRejectReport =
                findViewById(R.id.btnRejectReport);

        btnRejectReport.setOnClickListener(v -> {
            // Rejection workflow
            // Confirm rejection
            // Apply penalty only after confirmed rejection
            // Notify resident
        });
        */

  // =================================================
  // RESIDENT INTEGRATION : CORRECTION REQUEST
  // Keep commented until the Resident module is ready.
  // =================================================

        /*
        MaterialButton btnRequestCorrection =
                findViewById(R.id.btnRequestCorrection);

        btnRequestCorrection.setOnClickListener(v -> {
            // Ask for correction
            // Save correction note
            // Notify resident
        });
        */
 }

 // =====================================================
 // STATUT VISUEL
 // =====================================================
 private void updateStatusUI() {

  String label;
  int backgroundDrawable;
  int textColorResource;

  switch (currentStatus) {

   case "SOUMIS":
    label = "Nouveau";
    backgroundDrawable = R.drawable.bg_status_soumis;
    textColorResource = R.color.status_submitted;
    break;

   case "EN_EXAMEN":
    label = "En examen";
    backgroundDrawable = R.drawable.bg_status_en_examen;
    textColorResource = R.color.status_review;
    break;

   case "EN_COURS":
    label = "En cours";
    backgroundDrawable = R.drawable.bg_status_en_cours;
    textColorResource = R.color.status_progress;
    break;

   case "RESOLU":
    label = "Résolu";
    backgroundDrawable = R.drawable.bg_status_resolu;
    textColorResource = R.color.status_resolved;
    break;

   default:
    label = "Statut inconnu";
    backgroundDrawable = R.drawable.bg_status_soumis;
    textColorResource = R.color.status_submitted;
    break;
  }

  // Texte du badge
  tvStatus.setText(label);

  // Même couleur de texte que dans la liste
  tvStatus.setTextColor(
          androidx.core.content.ContextCompat.getColor(
                  this,
                  textColorResource
          )
  );

  // Réutilisation du drawable existant
  tvStatus.setBackgroundResource(backgroundDrawable);

  updateActions();
 }




 // =====================================================
 // ACTIONS DYNAMIQUES
 // =====================================================

 private void updateActions() {

  btnSecondaryAction.setVisibility(View.GONE);

  btnPrimaryAction.setEnabled(true);
  btnPrimaryAction.setVisibility(View.VISIBLE);

  switch (currentStatus) {

   case "SOUMIS":

    tvActionHint.setText(
            "Le signalement doit être vérifié."
    );

    btnPrimaryAction.setText(
            "Commencer l'examen"
    );

    break;

   case "EN_EXAMEN":

    tvActionHint.setText(
            "Après vérification, choisissez la prochaine étape."
    );

    btnPrimaryAction.setText(
            "Démarrer l'intervention"
    );

    btnSecondaryAction.setVisibility(View.VISIBLE);

    btnSecondaryAction.setText(
            "Marquer comme résolu"
    );

    break;

   case "EN_COURS":

    tvActionHint.setText(
            "L'intervention est en cours."
    );

    btnPrimaryAction.setText(
            "Confirmer la résolution"
    );

    btnSecondaryAction.setVisibility(View.VISIBLE);

    btnSecondaryAction.setText(
            "Revenir en examen"
    );

    break;

   case "RESOLU":

    tvActionHint.setText(
            "Ce signalement a été traité."
    );

    btnPrimaryAction.setVisibility(View.GONE);
    btnSecondaryAction.setVisibility(View.GONE);

    break;

   case "REFUSE":

    tvActionHint.setText(
            "Ce signalement a été refusé."
    );

    btnPrimaryAction.setVisibility(View.GONE);
    btnSecondaryAction.setVisibility(View.GONE);

    break;

   default:

    tvActionHint.setText(
            "État du signalement non reconnu."
    );

    btnPrimaryAction.setVisibility(View.GONE);
    btnSecondaryAction.setVisibility(View.GONE);
    break;
  }
 }

 // =====================================================
 // CONFIRMATION RESOLUTION
 // =====================================================

 private void confirmResolution() {

  new AlertDialog.Builder(this)
          .setTitle("Confirmer la résolution")
          .setMessage(
                  "Voulez-vous confirmer que ce signalement est résolu ?"
          )
          .setPositiveButton(
                  "Confirmer",
                  (dialog, which) -> updateStatus("RESOLU")
          )
          .setNegativeButton(
                  "Annuler",
                  null
          )
          .show();
 }

 // =====================================================
 // MODIFICATION DU STATUT
 // =====================================================

 private void updateStatus(String newStatus) {

  FirebaseAuth auth = FirebaseAuth.getInstance();

  if (auth.getCurrentUser() == null) {

   Toast.makeText(
           this,
           "Session expirée",
           Toast.LENGTH_LONG
   ).show();

   return;
  }

  if (isSaving) return;

  isSaving = true;

  btnPrimaryAction.setEnabled(false);
  btnSecondaryAction.setEnabled(false);

  String moderatorId =
          auth.getCurrentUser().getUid();

  String moderatorName =
          auth.getCurrentUser().getDisplayName();

  if (moderatorName == null || moderatorName.trim().isEmpty()) {
   moderatorName = "Modérateur";
  }

  String note = "";

  if (etModeratorNote.getText() != null) {

   note = etModeratorNote
           .getText()
           .toString()
           .trim();
  }

  moderationService.updateStatus(
          reportId,
          newStatus,
          note,
          moderatorId,
          moderatorName,
          error -> {

           isSaving = false;

           btnPrimaryAction.setEnabled(true);
           btnSecondaryAction.setEnabled(true);

           if (error == null) {

            Toast.makeText(
                    this,
                    "Signalement mis à jour",
                    Toast.LENGTH_SHORT
            ).show();

            finish();

           } else {

            Toast.makeText(
                    this,
                    "Modification impossible : "
                            + error.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
           }
          }
  );
 }

 // =====================================================
 // OUVRIR CARTE
 // =====================================================

 private void openLocationMap() {

  if (reportLocation == null) {

   Toast.makeText(
           this,
           "La localisation n'est pas disponible",
           Toast.LENGTH_SHORT
   ).show();

   return;
  }

  Intent intent = new Intent(
          this,
          ReportLocationMapActivity.class
  );

  intent.putExtra(
          "latitude",
          reportLocation.getLatitude()
  );

  intent.putExtra(
          "longitude",
          reportLocation.getLongitude()
  );

  intent.putExtra(
          "reportCategory",
          tvCategory.getText().toString()
  );

  startActivity(intent);
 }
}
