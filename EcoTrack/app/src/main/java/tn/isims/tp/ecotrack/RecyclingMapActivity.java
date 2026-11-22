package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.util.ArrayList;
import java.util.List;

import tn.isims.tp.ecotrack.adapters.RecyclingPointAdapter;
import tn.isims.tp.ecotrack.models.RecyclingPoint;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;

import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

public class RecyclingMapActivity extends AppCompatActivity {

    private MapView mapView;
    private FirebaseFirestore db;
    private final List<RecyclingPoint> allPoints = new ArrayList<>();
    private final List<RecyclingPoint> filteredPoints = new ArrayList<>();
    private final List<Marker> currentMarkers = new ArrayList<>();
    private MyLocationNewOverlay myLocationOverlay;
    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        boolean granted = Boolean.TRUE.equals(
                                result.get(Manifest.permission.ACCESS_FINE_LOCATION))
                                || Boolean.TRUE.equals(
                                result.get(Manifest.permission.ACCESS_COARSE_LOCATION));

                        if (granted) {
                            showMyLocation();
                        } else {
                            Toast.makeText(this,
                                    "Permission de localisation refusée",
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
    private RecyclingPointAdapter adapter;
    private TextView tvPointsCount;
    private String selectedMaterial = null; // null = tous

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // IMPORTANT : initialiser osmdroid AVANT setContentView
        Configuration.getInstance().load(this,
                PreferenceManager.getDefaultSharedPreferences(this));
        Configuration.getInstance().setUserAgentValue(getPackageName());

        setContentView(R.layout.activity_recycling_map);

        db = FirebaseFirestore.getInstance();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnMyLocation).setOnClickListener(v -> requestLocationPermission());

        mapView = findViewById(R.id.mapView);
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(13.0);
        // Centrer sur Tunis par défaut (à adapter)
        mapView.getController().setCenter(new GeoPoint(36.8065, 10.1815));

        tvPointsCount = findViewById(R.id.tvPointsCount);
        RecyclerView rv = findViewById(R.id.rvPoints);
        adapter = new RecyclingPointAdapter(filteredPoints, p -> openDetail(p));
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        setupChips();
        loadPoints();
    }

    private void setupChips() {
        Chip chipAll = findViewById(R.id.chipAll);
        Chip chipPapier = findViewById(R.id.chipPapier);
        Chip chipPlastique = findViewById(R.id.chipPlastique);
        Chip chipVerre = findViewById(R.id.chipVerre);
        Chip chipMetal = findViewById(R.id.chipMetal);
        Chip chipElectronique = findViewById(R.id.chipElectronique);

        View.OnClickListener chipListener = v -> {
            Chip c = (Chip) v;
            if (c.getId() == R.id.chipAll) {
                selectedMaterial = null;
            } else if (c.getId() == R.id.chipPapier) {
                selectedMaterial = "papier";
            } else if (c.getId() == R.id.chipPlastique) {
                selectedMaterial = "plastique";
            } else if (c.getId() == R.id.chipVerre) {
                selectedMaterial = "verre";
            } else if (c.getId() == R.id.chipMetal) {
                selectedMaterial = "metal";
            } else if (c.getId() == R.id.chipElectronique) {
                selectedMaterial = "electronique";
            }
            applyFilter();
        };

        chipAll.setOnClickListener(chipListener);
        chipPapier.setOnClickListener(chipListener);
        chipPlastique.setOnClickListener(chipListener);
        chipVerre.setOnClickListener(chipListener);
        chipMetal.setOnClickListener(chipListener);
        chipElectronique.setOnClickListener(chipListener);
    }

    private void requestLocationPermission() {
        if (ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {

            showMyLocation();

        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void showMyLocation() {
        myLocationOverlay = new MyLocationNewOverlay(
                new GpsMyLocationProvider(this), mapView);

        myLocationOverlay.enableMyLocation();
        myLocationOverlay.enableFollowLocation();

        mapView.getOverlays().add(myLocationOverlay);
        mapView.getController().setZoom(16.0);

        mapView.invalidate();
    }

    private void loadPoints() {
        db.collection("recyclingPoints").get()
                .addOnSuccessListener(query -> {
                    allPoints.clear();
                    for (QueryDocumentSnapshot doc : query) {
                        RecyclingPoint p = doc.toObject(RecyclingPoint.class);
                        p.id = doc.getId();
                        allPoints.add(p);
                    }
                    applyFilter();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Erreur chargement : " + e.getMessage(),
                                Toast.LENGTH_SHORT).show());
    }

    private void applyFilter() {
        filteredPoints.clear();
        for (RecyclingPoint p : allPoints) {
            if (selectedMaterial == null || p.accepts(selectedMaterial)) {
                filteredPoints.add(p);
            }
        }
        adapter.notifyDataSetChanged();
        tvPointsCount.setText(filteredPoints.size() + " point(s) trouvé(s)");
        updateMapMarkers();
    }

    private void updateMapMarkers() {
        // Supprimer les anciens marqueurs
        for (Marker m : currentMarkers) {
            mapView.getOverlays().remove(m);
        }
        currentMarkers.clear();

        // Ajouter les nouveaux
        for (RecyclingPoint p : filteredPoints) {
            if (p.location == null) continue;

            Marker marker = new Marker(mapView);
            marker.setPosition(new GeoPoint(
                    p.location.getLatitude(),
                    p.location.getLongitude()));
            marker.setTitle(p.name);
            marker.setSnippet(p.address);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);

            // Click → ouvrir le détail
            marker.setOnMarkerClickListener((m, mv) -> {
                openDetail(p);
                return true;
            });

            mapView.getOverlays().add(marker);
            currentMarkers.add(marker);
        }
        mapView.invalidate();

        // Ajuster la vue si des points existent
        if (!filteredPoints.isEmpty()) {
            org.osmdroid.util.BoundingBox box =
                    org.osmdroid.util.BoundingBox.fromGeoPoints(
                            currentMarkers.stream()
                                    .map(Marker::getPosition)
                                    .collect(java.util.stream.Collectors.toList()));
            mapView.zoomToBoundingBox(box, true, 80);
        }
    }

    private void openDetail(RecyclingPoint p) {
        Intent i = new Intent(this, RecyclingPointDetailActivity.class);
        i.putExtra("pointId", p.id);
        startActivity(i);
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        mapView.onPause();
    }
}