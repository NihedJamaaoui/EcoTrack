package tn.isims.tp.ecotrack;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ReportDetailActivity extends AppCompatActivity {

    private FirebaseFirestore db;

    private ImageView ivPhoto;
    private TextView tvCategory, tvDate, tvDescription;
    private TextView tvLocation, tvModeratorNote;
    private TextView tvModeratorNoteLabel, tvStatus;

    private View dot1, dot2, dot3, dot4;
    private View photoPlaceholder;

    private MaterialCardView cardReport;
    private MaterialCardView cardTimeline;
    private MaterialCardView cardModeratorNote;

    private final int GREEN = 0xFF219653;
    private final int GRAY = 0xFFB0BDB4;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report_detail);

        db = FirebaseFirestore.getInstance();

        bindViews();
        setupListeners();
        playEntranceAnimations();

        String reportId = getIntent().getStringExtra("reportId");

        if (reportId == null || reportId.trim().isEmpty()) {
            Toast.makeText(this,
                    "Identifiant du signalement invalide",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        loadReport(reportId);
    }

    private void bindViews() {

        ivPhoto = findViewById(R.id.ivPhoto);
        photoPlaceholder = findViewById(R.id.photoPlaceholder);

        tvCategory = findViewById(R.id.tvCategory);
        tvDate = findViewById(R.id.tvDate);
        tvDescription = findViewById(R.id.tvDescription);
        tvLocation = findViewById(R.id.tvLocation);

        tvModeratorNote = findViewById(R.id.tvModeratorNote);
        tvModeratorNoteLabel = findViewById(R.id.tvModeratorNoteLabel);
        tvStatus = findViewById(R.id.tvStatus);

        dot1 = findViewById(R.id.dot1);
        dot2 = findViewById(R.id.dot2);
        dot3 = findViewById(R.id.dot3);
        dot4 = findViewById(R.id.dot4);

        cardReport = findViewById(R.id.cardReport);
        cardTimeline = findViewById(R.id.cardTimeline);
        cardModeratorNote = findViewById(R.id.cardModeratorNote);
    }

    private void setupListeners() {

        findViewById(R.id.btnBack).setOnClickListener(v -> {
            finish();
            overridePendingTransition(
                    R.anim.activity_enter,
                    R.anim.activity_exit
            );
        });
    }

    private void loadReport(String reportId) {

        db.collection("reports")
                .document(reportId)
                .get()
                .addOnSuccessListener(doc -> {

                    if (!doc.exists()) {
                        Toast.makeText(this,
                                "Signalement introuvable",
                                Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    displayReport(doc);
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(this,
                            "Erreur de chargement : " + e.getMessage(),
                            Toast.LENGTH_LONG).show();

                });
    }

    private void displayReport(
            com.google.firebase.firestore.DocumentSnapshot doc) {

        // CATEGORY
        String category = doc.getString("category");
        tvCategory.setText(
                category != null ? category : "Signalement"
        );

        // DESCRIPTION
        String description = doc.getString("description");
        tvDescription.setText(
                description != null && !description.trim().isEmpty()
                        ? description
                        : "Aucune description disponible."
        );

        // PHOTO
        String photoUrl = doc.getString("photoUrl");

        if (photoUrl != null && !photoUrl.trim().isEmpty()) {

            photoPlaceholder.setVisibility(View.GONE);
            ivPhoto.setVisibility(View.VISIBLE);

            Glide.with(this)
                    .load(photoUrl)
                    .centerCrop()
                    .placeholder(R.color.green_light)
                    .error(R.color.green_light)
                    .into(ivPhoto);

        } else {

            ivPhoto.setVisibility(View.GONE);
            photoPlaceholder.setVisibility(View.VISIBLE);
        }

        // DATE
        Object timestamp = doc.get("createdAt");

        if (timestamp instanceof Timestamp) {

            Date date = ((Timestamp) timestamp).toDate();

            SimpleDateFormat sdf = new SimpleDateFormat(
                    "dd MMMM yyyy à HH:mm",
                    Locale.FRENCH
            );

            tvDate.setText(sdf.format(date));

        } else {
            tvDate.setText("Date non disponible");
        }

        // LOCATION
        GeoPoint location = doc.getGeoPoint("location");

        if (location != null) {

            tvLocation.setText(String.format(
                    Locale.US,
                    "📍 %.5f, %.5f",
                    location.getLatitude(),
                    location.getLongitude()
            ));

        } else {
            tvLocation.setText("Localisation non disponible");
        }

        // MODERATOR NOTE
        String note = doc.getString("moderatorNote");

        if (note != null && !note.trim().isEmpty()) {

            cardModeratorNote.setVisibility(View.VISIBLE);
            tvModeratorNoteLabel.setVisibility(View.VISIBLE);
            tvModeratorNote.setVisibility(View.VISIBLE);

            tvModeratorNote.setText(note);

            cardModeratorNote.setAlpha(0f);
            cardModeratorNote.setTranslationY(25f);

            cardModeratorNote.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(450)
                    .setStartDelay(250)
                    .start();

        } else {

            cardModeratorNote.setVisibility(View.GONE);
        }

        // STATUS
        String status = doc.getString("status");

        updateTimeline(status);
    }

    private void updateTimeline(String status) {

        if (status == null) {
            status = "SOUMIS";
        }

        int activeStep;

        switch (status) {

            case "EN_EXAMEN":
                activeStep = 2;
                tvStatus.setText("En cours d'examen");
                break;

            case "EN_COURS":
                activeStep = 3;
                tvStatus.setText("En cours de traitement");
                break;

            case "RESOLU":
                activeStep = 4;
                tvStatus.setText("Signalement résolu");
                break;

            case "SOUMIS":
            default:
                activeStep = 1;
                tvStatus.setText("Signalement soumis");
                break;
        }

        View[] dots = {dot1, dot2, dot3, dot4};

        for (int i = 0; i < dots.length; i++) {

            int step = i + 1;

            int color = step <= activeStep ? GREEN : GRAY;

            dots[i].setBackgroundTintList(
                    ColorStateList.valueOf(color)
            );

            // Animate each timeline dot
            dots[i].setScaleX(0.5f);
            dots[i].setScaleY(0.5f);
            dots[i].setAlpha(0f);

            dots[i].animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(350)
                    .setStartDelay(i * 120L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }

        tvStatus.setAlpha(0f);
        tvStatus.animate()
                .alpha(1f)
                .setDuration(400)
                .start();
    }

    private void playEntranceAnimations() {

        animateCard(cardReport, 0);
        animateCard(cardTimeline, 120);
    }

    private void animateCard(View view, long delay) {

        if (view == null) return;

        view.setAlpha(0f);
        view.setTranslationY(35f);

        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(500)
                .setStartDelay(delay)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }
}