
package tn.isims.tp.ecotrack;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

import java.util.ArrayList;
import java.util.List;

import tn.isims.tp.ecotrack.adapters.RecyclingPointAdapter;
import tn.isims.tp.ecotrack.models.RecyclingPoint;

public class RecyclingMapActivity extends AppCompatActivity {

    private MapView mapView;
    private FirebaseFirestore db;

    private RecyclingPointAdapter adapter;

    private TextView tvPointsCount;
    private ChipGroup chipGroupMaterials;

    private final List<RecyclingPoint> allPoints = new ArrayList<>();
    private final List<RecyclingPoint> filteredPoints = new ArrayList<>();
    private final List<Marker> currentMarkers = new ArrayList<>();

    private MyLocationNewOverlay myLocationOverlay;

    private String selectedMaterial = null;

    private boolean locationRequested = false;
    private boolean firstMapLoad = true;

    // ------------------------------------------------
    // LOCATION PERMISSION
    // ------------------------------------------------

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {

                        boolean fineGranted =
                                Boolean.TRUE.equals(
                                        result.get(Manifest.permission.ACCESS_FINE_LOCATION)
                                );

                        boolean coarseGranted =
                                Boolean.TRUE.equals(
                                        result.get(Manifest.permission.ACCESS_COARSE_LOCATION)
                                );

                        if (fineGranted || coarseGranted) {
                            locationRequested = true;
                            showMyLocation();
                        } else {
                            Toast.makeText(
                                    this,
                                    R.string.location_permission_denied,
                                    Toast.LENGTH_SHORT
                            ).show();
                        }
                    }
            );

    // ------------------------------------------------
    // ON CREATE
    // ------------------------------------------------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(
                        getApplicationContext()
                )
        );

        Configuration.getInstance().setUserAgentValue(getPackageName());

        setContentView(R.layout.activity_recycling_map);

        db = FirebaseFirestore.getInstance();

        initializeViews();
        setupMap();
        setupFilters();
        setupInteractions();

        loadPoints();
    }

    // ------------------------------------------------
    // INITIALIZE VIEWS
    // ------------------------------------------------

    private void initializeViews() {

        mapView = findViewById(R.id.mapView);

        tvPointsCount = findViewById(R.id.tvPointsCount);

        chipGroupMaterials = findViewById(R.id.chipGroupMaterials);

        RecyclerView rvPoints = findViewById(R.id.rvPoints);

        adapter = new RecyclingPointAdapter(
                filteredPoints,
                this::openDetail
        );

        rvPoints.setLayoutManager(
                new LinearLayoutManager(this)
        );

        rvPoints.setAdapter(adapter);
    }

    // ------------------------------------------------
    // MAP CONFIGURATION
    // ------------------------------------------------

    private void setupMap() {

        mapView.setTileSource(TileSourceFactory.MAPNIK);

        mapView.setMultiTouchControls(true);

        mapView.setBuiltInZoomControls(false);

        mapView.getController().setZoom(12.0);

        // Default center: Tunisia
        mapView.getController().setCenter(
                new GeoPoint(36.8065, 10.1815)
        );

        mapView.setTilesScaledToDpi(true);
    }

    // ------------------------------------------------
    // INTERACTIONS
    // ------------------------------------------------

    private void setupInteractions() {

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        findViewById(R.id.btnMyLocation).setOnClickListener(v -> {
            animateButton(v);
            requestLocationPermission();
        });

        findViewById(R.id.btnZoomIn).setOnClickListener(v -> {
            mapView.getController().zoomIn();
        });

        findViewById(R.id.btnZoomOut).setOnClickListener(v -> {
            mapView.getController().zoomOut();
        });
    }

    private void animateButton(View view) {

        view.animate()
                .scaleX(0.94f)
                .scaleY(0.94f)
                .setDuration(80)
                .withEndAction(() ->
                        view.animate()
                                .scaleX(1f)
                                .scaleY(1f)
                                .setDuration(100)
                                .start()
                )
                .start();
    }

    // ------------------------------------------------
    // FILTER CHIPS
    // ------------------------------------------------

    private void setupFilters() {

        chipGroupMaterials.check(R.id.chipAll);

        chipGroupMaterials.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {

                    if (checkedIds.isEmpty()) {
                        selectedMaterial = null;
                        return;
                    }

                    int checkedId = checkedIds.get(0);

                    if (checkedId == R.id.chipAll) {
                        selectedMaterial = null;

                    } else if (checkedId == R.id.chipPapier) {
                        selectedMaterial = "papier";

                    } else if (checkedId == R.id.chipPlastique) {
                        selectedMaterial = "plastique";

                    } else if (checkedId == R.id.chipVerre) {
                        selectedMaterial = "verre";

                    } else if (checkedId == R.id.chipMetal) {
                        selectedMaterial = "metal";

                    } else if (checkedId == R.id.chipElectronique) {
                        selectedMaterial = "electronique";
                    }

                    applyFilter();
                }
        );
    }

    // ------------------------------------------------
    // LOAD FIRESTORE DATA
    // ------------------------------------------------

    private void loadPoints() {

        db.collection("recyclingPoints")
                .get()
                .addOnSuccessListener(query -> {

                    allPoints.clear();

                    for (QueryDocumentSnapshot doc : query) {

                        RecyclingPoint point =
                                doc.toObject(RecyclingPoint.class);

                        point.id = doc.getId();

                        allPoints.add(point);
                    }

                    applyFilter();

                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            this,
                            getString(R.string.error_loading_points)
                                    + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();

                });
    }

    // ------------------------------------------------
    // APPLY FILTER
    // ------------------------------------------------

    private void applyFilter() {

        filteredPoints.clear();

        for (RecyclingPoint point : allPoints) {

            if (selectedMaterial == null ||
                    point.accepts(selectedMaterial)) {

                filteredPoints.add(point);
            }
        }

        adapter.notifyDataSetChanged();

        if (tvPointsCount != null) {

            String countText = getResources().getQuantityString(
                    R.plurals.recycling_points_count,
                    filteredPoints.size(),
                    filteredPoints.size()
            );

            tvPointsCount.setText(countText);
        }

        updateMapMarkers();
    }

    // ------------------------------------------------
    // MAP MARKERS
    // ------------------------------------------------

    private void updateMapMarkers() {

        for (Marker marker : currentMarkers) {
            mapView.getOverlays().remove(marker);
        }

        currentMarkers.clear();

        List<GeoPoint> validPositions = new ArrayList<>();

        for (RecyclingPoint point : filteredPoints) {

            if (point.location == null) {
                continue;
            }

            GeoPoint position = new GeoPoint(
                    point.location.getLatitude(),
                    point.location.getLongitude()
            );

            Marker marker = new Marker(mapView);

            marker.setPosition(position);

            marker.setTitle(point.name);

            marker.setSnippet(point.address);

            marker.setIcon(
                    ContextCompat.getDrawable(
                            this,
                            R.drawable.bg_map_marker
                    )
            );

            marker.setAnchor(
                    Marker.ANCHOR_CENTER,
                    Marker.ANCHOR_BOTTOM
            );

            marker.setOnMarkerClickListener((clickedMarker, map) -> {

                openDetail(point);

                return true;
            });

            mapView.getOverlays().add(marker);

            currentMarkers.add(marker);

            validPositions.add(position);
        }

        mapView.invalidate();

        // Fit map to markers only when valid positions exist.
        if (!validPositions.isEmpty() && firstMapLoad) {

            BoundingBox boundingBox =
                    BoundingBox.fromGeoPoints(validPositions);

            mapView.zoomToBoundingBox(
                    boundingBox,
                    true,
                    80
            );

            firstMapLoad = false;
        }
    }

    // ------------------------------------------------
    // LOCATION
    // ------------------------------------------------

    private void requestLocationPermission() {

        boolean fineGranted =
                ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        boolean coarseGranted =
                ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        if (fineGranted || coarseGranted) {

            locationRequested = true;

            showMyLocation();

        } else {

            locationPermissionLauncher.launch(
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    }
            );
        }
    }

    private void showMyLocation() {

        boolean permissionGranted =
                ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                        ||
                        ContextCompat.checkSelfPermission(
                                this,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED;

        if (!permissionGranted) {
            return;
        }

        if (myLocationOverlay != null) {

            myLocationOverlay.disableMyLocation();

            mapView.getOverlays().remove(myLocationOverlay);
        }

        myLocationOverlay = new MyLocationNewOverlay(
                new GpsMyLocationProvider(this),
                mapView
        );

        myLocationOverlay.enableMyLocation();

        mapView.getOverlays().add(myLocationOverlay);

        myLocationOverlay.runOnFirstFix(() ->
                runOnUiThread(() -> {

                    if (myLocationOverlay == null ||
                            myLocationOverlay.getMyLocation() == null) {
                        return;
                    }

                    GeoPoint userPosition =
                            myLocationOverlay.getMyLocation();

                    mapView.getController().animateTo(userPosition);

                    mapView.getController().setZoom(16.0);

                })
        );

        mapView.invalidate();
    }

    // ------------------------------------------------
    // OPEN DETAIL
    // ------------------------------------------------

    private void openDetail(RecyclingPoint point) {

        Intent intent = new Intent(
                this,
                RecyclingPointDetailActivity.class
        );

        intent.putExtra("pointId", point.id);

        startActivity(intent);

    }

    // ------------------------------------------------
    // LIFECYCLE
    // ------------------------------------------------

    @Override
    protected void onResume() {
        super.onResume();

        mapView.onResume();

        if (locationRequested) {

            boolean granted =
                    ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                            ||
                            ContextCompat.checkSelfPermission(
                                    this,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED;

            if (granted && myLocationOverlay != null) {
                myLocationOverlay.enableMyLocation();
            }
        }
    }

    @Override
    protected void onPause() {

        if (myLocationOverlay != null) {
            myLocationOverlay.disableMyLocation();
        }

        mapView.onPause();

        super.onPause();
    }

    @Override
    protected void onDestroy() {

        if (myLocationOverlay != null) {
            myLocationOverlay.disableMyLocation();
        }

        if (mapView != null) {
            mapView.onDetach();
        }

        super.onDestroy();
    }
}
