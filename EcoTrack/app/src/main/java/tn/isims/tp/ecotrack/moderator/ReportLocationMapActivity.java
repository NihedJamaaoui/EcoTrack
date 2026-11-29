package tn.isims.tp.ecotrack.moderator;

import android.os.Bundle;
import android.preference.PreferenceManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.Query;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.util.HashSet;
import java.util.Set;

import tn.isims.tp.ecotrack.R;

public class ReportLocationMapActivity extends AppCompatActivity {

    private MapView mapView;
    private TextView tvMapCategory;
    private FirebaseFirestore db;
    private String targetReportId;

    private static final int MAX_REPORTS = 20;
    private static final int QUERY_LIMIT = 100;

    private final Set<String> displayedReportIds = new HashSet<>();
    private org.osmdroid.util.GeoPoint firstPoint;
    private org.osmdroid.util.GeoPoint targetPoint;
    private int displayedCount = 0;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(
                this,
                PreferenceManager.getDefaultSharedPreferences(this)
        );
        Configuration.getInstance().setUserAgentValue(getPackageName());

        setContentView(R.layout.activity_report_location_map);

        mapView = findViewById(R.id.reportMapView);
        tvMapCategory = findViewById(R.id.tvMapCategory);

        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);

        findViewById(R.id.btnMapBack).setOnClickListener(v -> finish());

        targetReportId = getIntent().getStringExtra("targetReportId");
        if (targetReportId != null && targetReportId.trim().isEmpty()) {
            targetReportId = null;
        }

        if (targetReportId == null) {
            tvMapCategory.setText("Signalements localisés");
        } else {
            tvMapCategory.setText("Signalement sélectionné");
        }

        db = FirebaseFirestore.getInstance();
        loadFirebaseReports();
    }


    // =====================================================
    // PRODUCTION : FIRESTORE REPORTS
    // =====================================================

    private void loadFirebaseReports() {

        db.collection("reports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(QUERY_LIMIT)
                .get()
                .addOnSuccessListener(snapshot -> {

                    displayedReportIds.clear();
                    mapView.getOverlays().clear();
                    firstPoint = null;
                    targetPoint = null;
                    displayedCount = 0;

                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        if (displayedCount >= MAX_REPORTS) break;

                        if (addFirebaseReportMarker(document, false)) {
                            displayedCount++;
                        }
                    }

                    // If the selected report is not among the recent results,
                    // fetch it directly by document ID.
                    if (targetReportId != null
                            && !displayedReportIds.contains(targetReportId)) {

                        fetchTargetReport();
                    } else {
                        finishMapLoading();
                    }
                })
                .addOnFailureListener(error -> {
                    Toast.makeText(
                            this,
                            "Impossible de charger les signalements : " + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }


    private void fetchTargetReport() {

        db.collection("reports")
                .document(targetReportId)
                .get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        addFirebaseReportMarker(document, true);
                    } else {
                        Toast.makeText(
                                this,
                                "Signalement introuvable.",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                    finishMapLoading();
                })
                .addOnFailureListener(error -> {
                    Toast.makeText(
                            this,
                            "Erreur de chargement du signalement : " + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                    finishMapLoading();
                });
    }


    /**
     * Adds a marker only if the document contains a valid Firestore GeoPoint.
     * Returns true when a marker was added.
     */
    private boolean addFirebaseReportMarker(
            DocumentSnapshot document,
            boolean forceTarget
    ) {

        if (document == null || !document.exists()) return false;

        if (displayedReportIds.contains(document.getId())) return false;

        Object locationObject = document.get("location");
        if (!(locationObject instanceof GeoPoint)) return false;

        GeoPoint firebasePoint = (GeoPoint) locationObject;
        org.osmdroid.util.GeoPoint point = new org.osmdroid.util.GeoPoint(
                firebasePoint.getLatitude(),
                firebasePoint.getLongitude()
        );

        String category = document.getString("category");
        String status = document.getString("status");

        if (category == null || category.trim().isEmpty()) {
            category = "Signalement";
        }
        if (status == null || status.trim().isEmpty()) {
            status = "SOUMIS";
        }

        boolean isTarget = forceTarget
                || (targetReportId != null && targetReportId.equals(document.getId()));

        Marker marker = new Marker(mapView);
        marker.setPosition(point);
        marker.setTitle(isTarget ? "★ Signalement sélectionné" : category);
        marker.setSnippet(category + " · " + getStatusLabel(status));
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);

        mapView.getOverlays().add(marker);
        displayedReportIds.add(document.getId());

        if (firstPoint == null) firstPoint = point;
        if (isTarget) {
            targetPoint = point;
            marker.showInfoWindow();
        }

        return true;
    }


    private void finishMapLoading() {

        if (displayedCount == 0 && displayedReportIds.isEmpty()) {
            tvMapCategory.setText("Aucun signalement localisé");
            Toast.makeText(
                    this,
                    "Aucun signalement avec position GPS.",
                    Toast.LENGTH_LONG
            ).show();
        } else if (targetReportId == null) {
            tvMapCategory.setText(displayedReportIds.size() + " signalement(s) localisé(s)");
        }

        centerMap(targetPoint, firstPoint);
        mapView.invalidate();
    }


    // =====================================================
    // MAP CENTERING
    // =====================================================

    private void centerMap(org.osmdroid.util.GeoPoint selectedPoint, org.osmdroid.util.GeoPoint defaultPoint) {

        if (selectedPoint != null) {
            mapView.getController().setZoom(17.0);
            mapView.getController().setCenter(selectedPoint);
        } else if (defaultPoint != null) {
            mapView.getController().setZoom(13.0);
            mapView.getController().setCenter(defaultPoint);
        } else {
            // Tunisia fallback center when there are no geolocated reports.
            mapView.getController().setZoom(6.0);
            mapView.getController().setCenter(new org.osmdroid.util.GeoPoint(34.0, 9.0));
        }
    }


    private String getStatusLabel(String status) {
        switch (status) {
            case "EN_EXAMEN":
                return "En examen";
            case "EN_COURS":
                return "En cours";
            case "RESOLU":
                return "Résolu";
            default:
                return "Nouveau";
        }
    }


    // =====================================================
    // OSMDROID LIFECYCLE
    // =====================================================

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    protected void onPause() {
        if (mapView != null) mapView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (mapView != null) mapView.onDetach();
        super.onDestroy();
    }
}
