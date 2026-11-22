package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.FirebaseFirestore;

import tn.isims.tp.ecotrack.models.RecyclingPoint;

public class RecyclingPointDetailActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recycling_point_detail);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        String pointId = getIntent().getStringExtra("pointId");
        if (pointId == null) { finish(); return; }

        TextView tvName = findViewById(R.id.tvDetailName);
        TextView tvAddress = findViewById(R.id.tvDetailAddress);
        TextView tvHours = findViewById(R.id.tvDetailHours);
        TextView tvMaterials = findViewById(R.id.tvDetailMaterials);
        MaterialButton btnItinerary = findViewById(R.id.btnItinerary);

        FirebaseFirestore.getInstance()
                .collection("recyclingPoints").document(pointId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) { finish(); return; }
                    RecyclingPoint p = doc.toObject(RecyclingPoint.class);
                    if (p == null) return;

                    tvName.setText(p.name);
                    tvAddress.setText(p.address);
                    tvHours.setText(p.hours != null ? p.hours : "Horaires non renseignés");
                    tvMaterials.setText(p.materials != null
                            ? String.join(", ", p.materials) : "—");

                    // Bouton itinéraire → ouvre l'app de cartes par défaut
                    btnItinerary.setOnClickListener(v -> {
                        if (p.location == null) {
                            Toast.makeText(this, "Position inconnue", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        Uri gmmIntentUri = Uri.parse("geo:" + p.location.getLatitude()
                                + "," + p.location.getLongitude()
                                + "?q=" + Uri.encode(p.name));
                        Intent mapIntent = new Intent(Intent.ACTION_VIEW, gmmIntentUri);
                        mapIntent.setPackage("com.google.android.apps.maps");
                        if (mapIntent.resolveActivity(getPackageManager()) != null) {
                            startActivity(mapIntent);
                        } else {
                            // Fallback : navigateur
                            startActivity(new Intent(Intent.ACTION_VIEW,
                                    Uri.parse("https://www.openstreetmap.org/?mlat="
                                            + p.location.getLatitude() + "&mlon="
                                            + p.location.getLongitude())));
                        }
                    });
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Erreur : " + e.getMessage(),
                                Toast.LENGTH_SHORT).show());
    }
}