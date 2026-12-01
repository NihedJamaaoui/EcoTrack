
package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.FirebaseFirestore;

import tn.isims.tp.ecotrack.models.RecyclingPoint;

public class RecyclingPointDetailActivity extends AppCompatActivity {

    private TextView tvName, tvAddress, tvHours, tvMaterials;
    private MaterialButton btnItinerary;

    private RecyclingPoint recyclingPoint;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recycling_point_detail);

        bindViews();
        setupActions();
        loadPointDetails();
    }

    private void bindViews() {
        tvName = findViewById(R.id.tvDetailName);
        tvAddress = findViewById(R.id.tvDetailAddress);
        tvHours = findViewById(R.id.tvDetailHours);
        tvMaterials = findViewById(R.id.tvDetailMaterials);
        btnItinerary = findViewById(R.id.btnItinerary);
    }

    private void setupActions() {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        btnItinerary.setEnabled(false);

        btnItinerary.setOnClickListener(v -> openItinerary());
    }

    private void loadPointDetails() {

        String pointId = getIntent().getStringExtra("pointId");

        if (pointId == null || pointId.trim().isEmpty()) {
            Toast.makeText(this,
                    getString(R.string.rp_invalid_id),
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        FirebaseFirestore.getInstance()
                .collection("recyclingPoints")
                .document(pointId)
                .get()
                .addOnSuccessListener(doc -> {

                    if (!doc.exists()) {
                        Toast.makeText(this,
                                getString(R.string.rp_not_found),
                                Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    recyclingPoint = doc.toObject(RecyclingPoint.class);

                    if (recyclingPoint == null) {
                        Toast.makeText(this,
                                getString(R.string.rp_load_error),
                                Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    displayPointDetails();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this,
                            getString(R.string.common_error_prefix) + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void displayPointDetails() {

        tvName.setText(
                recyclingPoint.name != null
                        ? recyclingPoint.name
                        : getString(R.string.rp_default_name)
        );

        tvAddress.setText(
                recyclingPoint.address != null
                        && !recyclingPoint.address.trim().isEmpty()
                        ? recyclingPoint.address
                        : getString(R.string.rp_no_address)
        );

        tvHours.setText(
                recyclingPoint.hours != null
                        && !recyclingPoint.hours.trim().isEmpty()
                        ? recyclingPoint.hours
                        : getString(R.string.rp_no_hours)
        );

        if (recyclingPoint.materials != null
                && !recyclingPoint.materials.isEmpty()) {

            tvMaterials.setText(
                    android.text.TextUtils.join(
                            "  •  ",
                            recyclingPoint.materials
                    )
            );

        } else {
            tvMaterials.setText(getString(R.string.rp_no_materials));
        }

        btnItinerary.setEnabled(recyclingPoint.location != null);
    }

    private void openItinerary() {

        if (recyclingPoint == null || recyclingPoint.location == null) {
            Toast.makeText(this,
                    getString(R.string.rp_unknown_position),
                    Toast.LENGTH_SHORT).show();
            return;
        }

        double latitude = recyclingPoint.location.getLatitude();
        double longitude = recyclingPoint.location.getLongitude();

        String pointName = recyclingPoint.name != null
                ? recyclingPoint.name
                : getString(R.string.rp_default_name);

        // Try Google Maps first
        Uri googleMapsUri = Uri.parse(
                "google.navigation:q=" + latitude + "," + longitude
        );

        Intent googleMapsIntent = new Intent(
                Intent.ACTION_VIEW,
                googleMapsUri
        );

        googleMapsIntent.setPackage("com.google.android.apps.maps");

        if (googleMapsIntent.resolveActivity(getPackageManager()) != null) {
            startActivity(googleMapsIntent);
            return;
        }

        // Fallback: any installed geo application
        Uri geoUri = Uri.parse(
                "geo:" + latitude + "," + longitude
                        + "?q=" + latitude + "," + longitude
                        + "(" + Uri.encode(pointName) + ")"
        );

        Intent geoIntent = new Intent(Intent.ACTION_VIEW, geoUri);

        if (geoIntent.resolveActivity(getPackageManager()) != null) {
            startActivity(geoIntent);
            return;
        }

        // Final fallback: OpenStreetMap in browser
        Uri osmUri = Uri.parse(
                "https://www.openstreetmap.org/?mlat=" + latitude
                        + "&mlon=" + longitude
                        + "#map=17/" + latitude + "/" + longitude
        );

        startActivity(new Intent(Intent.ACTION_VIEW, osmUri));
    }
}
