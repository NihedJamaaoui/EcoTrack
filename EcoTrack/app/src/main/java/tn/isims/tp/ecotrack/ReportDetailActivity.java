package tn.isims.tp.ecotrack;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ReportDetailActivity extends AppCompatActivity {

    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report_detail);

        db = FirebaseFirestore.getInstance();
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        String reportId = getIntent().getStringExtra("reportId");
        if (reportId == null) { finish(); return; }

        ImageView ivPhoto = findViewById(R.id.ivPhoto);
        TextView tvCategory = findViewById(R.id.tvCategory);
        TextView tvDate = findViewById(R.id.tvDate);
        TextView tvDescription = findViewById(R.id.tvDescription);
        TextView tvLocation = findViewById(R.id.tvLocation);
        TextView tvModeratorNote = findViewById(R.id.tvModeratorNote);
        TextView tvModeratorNoteLabel = findViewById(R.id.tvModeratorNoteLabel);
        View dot1 = findViewById(R.id.dot1);
        View dot2 = findViewById(R.id.dot2);
        View dot3 = findViewById(R.id.dot3);
        View dot4 = findViewById(R.id.dot4);

        db.collection("reports").document(reportId).get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) { finish(); return; }

                    tvCategory.setText(doc.getString("category"));
                    tvDescription.setText(doc.getString("description"));

                    String photoUrl = doc.getString("photoUrl");
                    if (photoUrl != null && !photoUrl.isEmpty()) {
                        ivPhoto.setVisibility(View.VISIBLE);
                        Glide.with(this).load(photoUrl).centerCrop().into(ivPhoto);
                    }

                    Object ts = doc.get("createdAt");
                    if (ts instanceof com.google.firebase.Timestamp) {
                        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy à HH:mm", Locale.FRENCH);
                        tvDate.setText(sdf.format(((com.google.firebase.Timestamp) ts).toDate()));
                    }

                    GeoPoint loc = doc.getGeoPoint("location");
                    if (loc != null) {
                        tvLocation.setText(String.format("📍 %.5f, %.5f", loc.getLatitude(), loc.getLongitude()));
                    }

                    String note = doc.getString("moderatorNote");
                    if (note != null && !note.isEmpty()) {
                        tvModeratorNoteLabel.setVisibility(View.VISIBLE);
                        tvModeratorNote.setVisibility(View.VISIBLE);
                        tvModeratorNote.setText(note);
                    }

                    String status = doc.getString("status");
                    updateTimeline(status, dot1, dot2, dot3, dot4);
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Erreur : " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void updateTimeline(String status, View d1, View d2, View d3, View d4) {
        int active = 0xFF2E7D32;
        int inactive = 0xFF9E9E9E;
        d1.setBackgroundTintList(android.content.res.ColorStateList.valueOf(active));
        if (status == null) status = "SOUMIS";

        switch (status) {
            case "EN_EXAMEN":
                d2.setBackgroundTintList(android.content.res.ColorStateList.valueOf(active));
                break;
            case "EN_COURS":
                d2.setBackgroundTintList(android.content.res.ColorStateList.valueOf(active));
                d3.setBackgroundTintList(android.content.res.ColorStateList.valueOf(active));
                break;
            case "RESOLU":
                d2.setBackgroundTintList(android.content.res.ColorStateList.valueOf(active));
                d3.setBackgroundTintList(android.content.res.ColorStateList.valueOf(active));
                d4.setBackgroundTintList(android.content.res.ColorStateList.valueOf(active));
                break;
        }
    }
}