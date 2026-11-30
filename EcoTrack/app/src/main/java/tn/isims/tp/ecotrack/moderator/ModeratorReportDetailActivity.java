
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
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;

import java.util.Map;

import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.services.ReportModerationService;

public class ModeratorReportDetailActivity extends AppCompatActivity {

 // =====================================================
 // VARIABLES
 // =====================================================

 private String reportId;
 private String currentStatus = "SOUMIS";

 private GeoPoint reportLocation;

 // Report information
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

 // AI Analysis
 private MaterialCardView cardAIAnalysis;

 private TextView tvAiStatus;
 private TextView tvHumanReviewRequired;
 private TextView tvAiChecks;
 private TextView tvAiExplanation;
 private TextView tvAiCorrectionMessage;
 private TextView tvAiConfidence;

 // Service
 private final ReportModerationService moderationService =
         new ReportModerationService();

 private boolean isSaving = false;


 // =====================================================
 // ON CREATE
 // =====================================================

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
 // INITIALISATION DES VUES
 // =====================================================

 private void initializeViews() {

  // Report information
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

  // AI Analysis
  cardAIAnalysis = findViewById(R.id.cardAIAnalysis);

  tvAiStatus = findViewById(R.id.tvAiStatus);
  tvHumanReviewRequired =
          findViewById(R.id.tvHumanReviewRequired);

  tvAiChecks = findViewById(R.id.tvAiChecks);
  tvAiExplanation = findViewById(R.id.tvAiExplanation);

  tvAiCorrectionMessage =
          findViewById(R.id.tvAiCorrectionMessage);

  tvAiConfidence = findViewById(R.id.tvAiConfidence);
 }


 // =====================================================
 // LISTENERS
 // =====================================================

 private void setupListeners() {

  findViewById(R.id.btnBack)
          .setOnClickListener(v -> finish());

  cardLocation.setOnClickListener(v -> openLocationMap());

  // PRIMARY ACTION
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

  // SECONDARY ACTION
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


 // =====================================================
 // CHARGEMENT NOM RESIDENT
 // =====================================================

 private void loadReporterName(String userId) {

  if (userId == null || userId.trim().isEmpty()) {

   tvReporter.setText("Résident non identifié");
   return;
  }

  FirebaseFirestore.getInstance()
          .collection("users")
          .document(userId)
          .get()
          .addOnSuccessListener(document -> {

           if (document.exists()) {

            String displayName =
                    document.getString("displayName");

            if (displayName != null
                    && !displayName.trim().isEmpty()) {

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


 // =====================================================
 // AFFICHAGE DU SIGNALEMENT
 // =====================================================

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

  // -----------------------------------------
  // CATEGORIE
  // -----------------------------------------

  String category = document.getString("category");

  if (category == null || category.trim().isEmpty()) {

   category = "Catégorie non renseignée";
  }

  tvCategory.setText(category);


  // -----------------------------------------
  // DESCRIPTION
  // -----------------------------------------

  String description = document.getString("description");

  if (description == null || description.trim().isEmpty()) {

   description = "Aucune description fournie.";
  }

  tvDescription.setText(description);


  // -----------------------------------------
  // RESIDENT
  // -----------------------------------------

  String userId = document.getString("userId");

  if (userId == null || userId.trim().isEmpty()) {

   tvReporter.setText("Résident non identifié");

  } else {

   loadReporterName(userId);
  }


  // -----------------------------------------
  // STATUT
  // -----------------------------------------

  currentStatus = document.getString("status");

  if (currentStatus == null
          || currentStatus.trim().isEmpty()) {

   currentStatus = "SOUMIS";
  }

  updateStatusUI();


  // -----------------------------------------
  // LOCALISATION
  // -----------------------------------------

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
   cardLocation.setAlpha(1f);

  } else {

   tvLocation.setText("Localisation non disponible");

   cardLocation.setEnabled(false);
   cardLocation.setAlpha(0.6f);
  }


  // -----------------------------------------
  // PHOTO
  // -----------------------------------------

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


  // -----------------------------------------
  // NOTE MODERATEUR
  // -----------------------------------------

  String moderatorNote =
          document.getString("moderatorNote");

  if (moderatorNote != null) {

   etModeratorNote.setText(moderatorNote);
  }


  // -----------------------------------------
  // ANALYSE IA
  // -----------------------------------------

  displayAIReview(document);
 }


 // =====================================================
 // AFFICHAGE ANALYSE IA
 // =====================================================

 private void displayAIReview(DocumentSnapshot document) {

  Object aiReviewObject = document.get("aiReview");

  // Aucun résultat IA
  if (!(aiReviewObject instanceof Map)) {

   cardAIAnalysis.setVisibility(View.GONE);
   return;
  }

  Map<String, Object> aiReview =
          (Map<String, Object>) aiReviewObject;

  cardAIAnalysis.setVisibility(View.VISIBLE);


  // -----------------------------------------
  // STATUT GENERAL
  // -----------------------------------------

  String overallStatus =
          getAIValue(
                  aiReview,
                  "overallStatus",
                  "UNCERTAIN"
          );

  switch (overallStatus.toUpperCase()) {

   case "CLEAN":

    tvAiStatus.setText("✓ Analyse IA : Conforme");

    tvAiStatus.setBackgroundColor(
            Color.parseColor("#E1F5E8")
    );

    tvAiStatus.setTextColor(
            Color.parseColor("#1B7F43")
    );

    break;


   case "FLAGGED":

    tvAiStatus.setText("⚠ Analyse IA : Signalé");

    tvAiStatus.setBackgroundColor(
            Color.parseColor("#FCE4E4")
    );

    tvAiStatus.setTextColor(
            Color.parseColor("#B3261E")
    );

    break;


   case "UNCERTAIN":

    tvAiStatus.setText("? Analyse IA : Incertaine");

    tvAiStatus.setBackgroundColor(
            Color.parseColor("#FFF3D6")
    );

    tvAiStatus.setTextColor(
            Color.parseColor("#8A5700")
    );

    break;


   default:

    tvAiStatus.setText("Analyse IA : Inconnue");

    tvAiStatus.setBackgroundColor(Color.LTGRAY);

    tvAiStatus.setTextColor(Color.DKGRAY);

    break;
  }


  // -----------------------------------------
  // VERIFICATION HUMAINE
  // -----------------------------------------

  Object humanReviewObject =
          aiReview.get("humanReviewRequired");

  boolean humanReviewRequired =
          humanReviewObject instanceof Boolean
                  && (Boolean) humanReviewObject;

  if (humanReviewRequired) {

   tvHumanReviewRequired.setVisibility(View.VISIBLE);

   tvHumanReviewRequired.setText(
           "⚠ Vérification humaine requise : "
                   + "l'analyse IA n'est pas suffisamment certaine."
   );

  } else {

   tvHumanReviewRequired.setVisibility(View.GONE);
  }


  // -----------------------------------------
  // RECUPERATION DES ANALYSES
  // -----------------------------------------

  String textSafety =
          getAIValue(
                  aiReview,
                  "textSafety",
                  "UNCERTAIN"
          );

  String textClarity =
          getAIValue(
                  aiReview,
                  "textClarity",
                  "UNCERTAIN"
          );

  String imageSafety =
          getAIValue(
                  aiReview,
                  "imageSafety",
                  "UNCERTAIN"
          );

  String environmentalRelevance =
          getAIValue(
                  aiReview,
                  "environmentalRelevance",
                  "UNCERTAIN"
          );

  String environmentalIssue =
          getAIValue(
                  aiReview,
                  "environmentalIssue",
                  "NONE"
          );

  String imageTextConsistency =
          getAIValue(
                  aiReview,
                  "imageTextConsistency",
                  "UNCERTAIN"
          );

  String textIssues =
          getAIValue(
                  aiReview,
                  "textIssues",
                  ""
          );


  // -----------------------------------------
  // AFFICHAGE DES VERIFICATIONS
  // -----------------------------------------

  String checksText =

          "• Sécurité du texte : "
                  + translateAIValue(textSafety)
                  + "\n\n"

                  + "• Clarté de la description : "
                  + translateAIValue(textClarity)
                  + "\n\n"

                  + "• Sécurité de l'image : "
                  + translateAIValue(imageSafety)
                  + "\n\n"

                  + "• Pertinence environnementale : "
                  + translateAIValue(environmentalRelevance)
                  + "\n\n"

                  + "• Type de problème : "
                  + translateEnvironmentalIssue(
                  environmentalIssue
          )
                  + "\n\n"

                  + "• Cohérence photo / description : "
                  + translateAIValue(
                  imageTextConsistency
          );


  if (!textIssues.trim().isEmpty()) {

   checksText += "\n\n"
           + "• Problèmes détectés : "
           + textIssues;
  }

  tvAiChecks.setText(checksText);


  // -----------------------------------------
  // EXPLICATION IA
  // -----------------------------------------

  String explanation =
          getAIValue(
                  aiReview,
                  "explanation",
                  ""
          );

  if (explanation.trim().isEmpty()) {

   explanation =
           "Aucune explication fournie par l'IA.";
  }

  tvAiExplanation.setText(explanation);


  // -----------------------------------------
  // MESSAGE DE CORRECTION
  // -----------------------------------------

  String correctionMessage =
          getAIValue(
                  aiReview,
                  "correctionMessage",
                  ""
          );

  if (correctionMessage.trim().isEmpty()) {

   tvAiCorrectionMessage.setVisibility(View.GONE);

  } else {

   tvAiCorrectionMessage.setVisibility(View.VISIBLE);

   tvAiCorrectionMessage.setText(
           "Message de correction :\n\n"
                   + correctionMessage
   );
  }


  // -----------------------------------------
  // CONFIANCE IA
  // -----------------------------------------

  String confidence =
          getAIValue(
                  aiReview,
                  "confidence",
                  "UNKNOWN"
          );

  tvAiConfidence.setText(
          "Niveau de confiance : "
                  + translateAIValue(confidence)
  );
 }


 // =====================================================
 // RECUPERER VALEUR MAP
 // =====================================================

 private String getAIValue(
         Map<String, Object> data,
         String key,
         String defaultValue
 ) {

  Object value = data.get(key);

  if (value == null) {

   return defaultValue;
  }

  return String.valueOf(value);
 }


 // =====================================================
 // TRADUCTION DES VALEURS IA
 // =====================================================

 private String translateAIValue(String value) {

  if (value == null) {

   return "Non disponible";
  }

  switch (value.toUpperCase()) {

   case "CLEAN":
    return "Conforme";

   case "FLAGGED":
    return "Problème détecté";

   case "UNCERTAIN":
    return "Incertain";

   case "CLEAR":
    return "Claire";

   case "VAGUE":
    return "Vague";

   case "INCOHERENT":
    return "Incohérente";

   case "RELEVANT":
    return "Pertinent";

   case "NOT_RELEVANT":
    return "Non pertinent";

   case "MATCH":
    return "Correspondance confirmée";

   case "MISMATCH":
    return "Incohérence détectée";

   case "LOW":
    return "Faible";

   case "MEDIUM":
    return "Moyenne";

   case "HIGH":
    return "Élevée";

   case "UNKNOWN":
    return "Non disponible";

   default:
    return value;
  }
 }


 // =====================================================
 // TRADUCTION TYPE PROBLEME ENVIRONNEMENTAL
 // =====================================================

 private String translateEnvironmentalIssue(String value) {

  if (value == null) {

   return "Non déterminé";
  }

  switch (value.toUpperCase()) {

   case "GARBAGE":
    return "Déchets";

   case "POLLUTION":
    return "Pollution";

   case "WASTEWATER":
    return "Eaux usées";

   case "ENVIRONMENTAL_DAMAGE":
    return "Dégâts environnementaux";

   case "OTHER":
    return "Autre problème environnemental";

   case "NONE":
    return "Aucun problème identifié";

   default:
    return value;
  }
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

    backgroundDrawable =
            R.drawable.bg_status_soumis;

    textColorResource =
            R.color.status_submitted;

    break;


   case "EN_EXAMEN":

    label = "En examen";

    backgroundDrawable =
            R.drawable.bg_status_en_examen;

    textColorResource =
            R.color.status_review;

    break;


   case "EN_COURS":

    label = "En cours";

    backgroundDrawable =
            R.drawable.bg_status_en_cours;

    textColorResource =
            R.color.status_progress;

    break;


   case "RESOLU":

    label = "Résolu";

    backgroundDrawable =
            R.drawable.bg_status_resolu;

    textColorResource =
            R.color.status_resolved;

    break;


   case "REFUSE":

    label = "Refusé";

    backgroundDrawable =
            R.drawable.bg_status_soumis;

    textColorResource =
            R.color.status_submitted;

    break;


   default:

    label = "Statut inconnu";

    backgroundDrawable =
            R.drawable.bg_status_soumis;

    textColorResource =
            R.color.status_submitted;

    break;
  }


  // Texte badge
  tvStatus.setText(label);


  // Couleur texte
  tvStatus.setTextColor(
          ContextCompat.getColor(
                  this,
                  textColorResource
          )
  );


  // Background badge
  tvStatus.setBackgroundResource(
          backgroundDrawable
  );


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
                  (dialog, which) ->
                          updateStatus("RESOLU")
          )

          .setNegativeButton(
                  "Annuler",
                  null
          )

          .show();
 }


 // =====================================================
 // MODIFICATION STATUT
 // =====================================================

 private void updateStatus(String newStatus) {

  FirebaseAuth auth =
          FirebaseAuth.getInstance();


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


  if (moderatorName == null
          || moderatorName.trim().isEmpty()) {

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
