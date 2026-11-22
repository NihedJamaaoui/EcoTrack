package tn.isims.tp.ecotrack;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.bumptech.glide.Glide;
import tn.isims.tp.ecotrack.utils.ImageUtils;
import tn.isims.tp.ecotrack.utils.LocationHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import com.cloudinary.android.MediaManager;
import com.cloudinary.android.callback.ErrorInfo;
import com.cloudinary.android.callback.UploadCallback;

public class ReportActivity extends AppCompatActivity {

    private static final String[] CATEGORIES = {
            "Dépôt illégal", "Poubelle débordante", "Déchets", "Autre"
    };

    private ImageView ivPreview, btnRemovePhoto;
    private LinearLayout photoPlaceholder;
    private MaterialAutoCompleteTextView autoCategory;
    private TextInputEditText etDescription;
    private TextView tvLocation;
    private MaterialButton btnSubmit, btnLocate, btnTakePhoto, btnPickGallery;
    private ProgressBar progressSubmit;

    private Uri selectedImageUri;
    private Uri pendingCameraUri;
    private File capturedFile;

    private double latitude = 0, longitude = 0;
    private boolean locationReady = false;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    // Launchers
    private ActivityResultLauncher<String> cameraPermissionLauncher;
    private ActivityResultLauncher<Uri> takePictureLauncher;
    private ActivityResultLauncher<String> galleryLauncher;
    private ActivityResultLauncher<String> locationPermissionLauncher;
    private ActivityResultLauncher<String> galleryPermissionLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        bindViews();
        setupCategoryDropdown();
        setupLaunchers();
        setupListeners();
        fetchLocation();
    }

    private void bindViews() {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        ivPreview = findViewById(R.id.ivPreview);
        btnRemovePhoto = findViewById(R.id.btnRemovePhoto);
        photoPlaceholder = findViewById(R.id.photoPlaceholder);
        autoCategory = findViewById(R.id.autoCategory);
        etDescription = findViewById(R.id.etDescription);
        tvLocation = findViewById(R.id.tvLocation);
        btnSubmit = findViewById(R.id.btnSubmit);
        btnLocate = findViewById(R.id.btnLocate);
        btnTakePhoto = findViewById(R.id.btnTakePhoto);
        btnPickGallery = findViewById(R.id.btnPickGallery);
        progressSubmit = findViewById(R.id.progressSubmit);
    }

    private void setupCategoryDropdown() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                R.layout.item_category, CATEGORIES);
        autoCategory.setAdapter(adapter);
        autoCategory.setDropDownBackgroundDrawable(
                new android.graphics.drawable.ColorDrawable(
                        android.graphics.Color.WHITE
                )
        );
    }

    private void setupLaunchers() {
        cameraPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) launchCamera();
                    else Toast.makeText(this, "Permission caméra refusée", Toast.LENGTH_SHORT).show();
                });

        takePictureLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                success -> {
                    if (success && pendingCameraUri != null) {
                        selectedImageUri = pendingCameraUri;
                        showPreview();
                    }
                });

        galleryPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) galleryLauncher.launch("image/*");
                    else Toast.makeText(this, "Permission galerie refusée", Toast.LENGTH_SHORT).show();
                });

        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        selectedImageUri = uri;
                        showPreview();
                    }
                });

        locationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) fetchLocation();
                    else tvLocation.setText("Permission refusée");
                });
    }

    private void setupListeners() {
        btnTakePhoto.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                launchCamera();
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        btnPickGallery.setOnClickListener(v -> {
            String perm = android.os.Build.VERSION.SDK_INT >= 33
                    ? Manifest.permission.READ_MEDIA_IMAGES
                    : Manifest.permission.READ_EXTERNAL_STORAGE;
            if (ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED) {
                galleryLauncher.launch("image/*");
            } else {
                galleryPermissionLauncher.launch(perm);
            }
        });

        btnRemovePhoto.setOnClickListener(v -> {
            selectedImageUri = null;
            ivPreview.setVisibility(View.GONE);
            btnRemovePhoto.setVisibility(View.GONE);
            photoPlaceholder.setVisibility(View.VISIBLE);
        });

        btnLocate.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) {
                fetchLocation();
            } else {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            }
        });

        btnSubmit.setOnClickListener(v -> submitReport());
    }

    private void launchCamera() {
        try {
            capturedFile = File.createTempFile(
                    "report_",
                    ".jpg",
                    getCacheDir()
            );

            pendingCameraUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    capturedFile
            );

            takePictureLauncher.launch(pendingCameraUri);

        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Erreur caméra : " + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void showPreview() {
        if (selectedImageUri == null) return;
        Glide.with(this).load(selectedImageUri).centerCrop().into(ivPreview);
        ivPreview.setVisibility(View.VISIBLE);
        btnRemovePhoto.setVisibility(View.VISIBLE);
        photoPlaceholder.setVisibility(View.GONE);
    }

    private void fetchLocation() {
        LocationHelper helper = new LocationHelper(this);
        if (!helper.hasPermission(this)) {
            tvLocation.setText("Permission requise");
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            return;
        }
        tvLocation.setText("Récupération de la position...");
        helper.getCurrentLocation(new LocationHelper.Callback() {
            @Override
            public void onLocation(double lat, double lng) {
                latitude = lat;
                longitude = lng;
                locationReady = true;
                tvLocation.setText(String.format("Lat: %.5f, Lng: %.5f", lat, lng));
            }
            @Override
            public void onError(String message) {
                tvLocation.setText("Erreur : " + message);
            }
        });
    }

    private void submitReport() {
        String category = autoCategory.getText().toString().trim();
        String description = etDescription.getText() != null ? etDescription.getText().toString().trim() : "";

        if (TextUtils.isEmpty(category)) {
            Toast.makeText(this, "Choisissez une catégorie", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(description)) {
            Toast.makeText(this, "Ajoutez une description", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!locationReady) {
            Toast.makeText(this, "Position GPS requise", Toast.LENGTH_SHORT).show();
            return;
        }

        FirebaseUser current = mAuth.getCurrentUser();
        if (current == null) {
            Toast.makeText(this, "Session expirée", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        setLoading(true);

        // Si photo → upload d'abord, sinon enregistrer directement
        if (selectedImageUri != null) {
            uploadPhotoAndSave(current.getUid(), category, description);
        } else {
            saveReport(current.getUid(), category, description, null);
        }
    }

    private void uploadPhotoAndSave(String uid, String category, String description) {
        new Thread(() -> {
            try {
                File compressed = ImageUtils.compressImage(this, selectedImageUri, "report.jpg");

                String requestId = MediaManager.get().upload(Uri.fromFile(compressed))
                        .unsigned("ecotrack_reports") // ← votre preset unsigned
                        .option("folder", "ecotrack/reports/" + uid)
                        .callback(new UploadCallback() {
                            @Override
                            public void onStart(String requestId) {}

                            @Override
                            public void onProgress(String requestId, long bytes, long totalBytes) {}

                            @Override
                            public void onSuccess(String requestId, Map resultData) {
                                // Cloudinary renvoie l'URL sécurisée
                                String secureUrl = (String) resultData.get("secure_url");
                                saveReport(uid, category, description, secureUrl);
                                //noinspection ResultOfMethodCallIgnored
                                compressed.delete();
                            }

                            @Override
                            public void onError(String requestId, ErrorInfo error) {
                                runOnUiThread(() -> {
                                    setLoading(false);
                                    Toast.makeText(ReportActivity.this,
                                            "Upload échoué : " + error.getDescription(),
                                            Toast.LENGTH_LONG).show();
                                });
                            }

                            @Override
                            public void onReschedule(String requestId, ErrorInfo error) {}
                        })
                        .dispatch();

            } catch (Exception e) {
                runOnUiThread(() -> {
                    setLoading(false);
                    Toast.makeText(this, "Erreur image : " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void saveReport(String uid, String category, String description, String photoUrl) {
        Map<String, Object> data = new HashMap<>();
        data.put("userId", uid);
        data.put("category", category);
        data.put("description", description);
        data.put("photoUrl", photoUrl);
        data.put("location", new GeoPoint(latitude, longitude));
        data.put("status", "SOUMIS");
        data.put("moderatorNote", null);
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("reports").add(data)
                .addOnSuccessListener(docRef -> {
                    setLoading(false);
                    Toast.makeText(this, "Signalement envoyé ✅", Toast.LENGTH_LONG).show();
                    startActivity(new Intent(this, MyReportsActivity.class));
                    finish();
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(this, "Erreur : " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void setLoading(boolean loading) {
        progressSubmit.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnSubmit.setEnabled(!loading);
    }
}