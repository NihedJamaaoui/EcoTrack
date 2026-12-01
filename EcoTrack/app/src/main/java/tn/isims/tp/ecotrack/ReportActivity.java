package tn.isims.tp.ecotrack;

import android.Manifest;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.airbnb.lottie.LottieAnimationView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.FutureTarget;
import com.cloudinary.android.MediaManager;
import com.cloudinary.android.callback.ErrorInfo;
import com.cloudinary.android.callback.UploadCallback;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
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

import tn.isims.tp.ecotrack.models.AIAnalysisResult;
import tn.isims.tp.ecotrack.services.AIContentModerationService;
import tn.isims.tp.ecotrack.utils.AIAnalysisParser;
import tn.isims.tp.ecotrack.utils.ImageUtils;
import tn.isims.tp.ecotrack.utils.LocationHelper;

public class ReportActivity extends AppCompatActivity {

    private static final String TAG = "ReportActivity";

    private String[] getCategories() {
        return new String[]{
                getString(R.string.cat_illegal_dump),
                getString(R.string.cat_overflowing_bin),
                getString(R.string.cat_waste),
                getString(R.string.cat_other)
        };
    }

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
    private MaterialCardView cardReportForm;
    private MaterialCardView cardLocation;
    private LottieAnimationView lottieReport;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private ActivityResultLauncher<String> cameraPermissionLauncher;
    private ActivityResultLauncher<Uri> takePictureLauncher;
    private ActivityResultLauncher<String> galleryLauncher;
    private ActivityResultLauncher<String> locationPermissionLauncher;
    private ActivityResultLauncher<String> galleryPermissionLauncher;

    private AIContentModerationService aiService;
    private AIAnalysisResult lastAIResult;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        aiService = new AIContentModerationService(this);

        bindViews();
        setupCategoryDropdown();
        setupLaunchers();
        setupListeners();
        setupVisualEffects();
        fetchLocation();
    }

    private void bindViews() {
        findViewById(R.id.btnBack).setOnClickListener(v -> {
            finish();
            overridePendingTransition(R.anim.activity_enter, R.anim.activity_exit);
        });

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
        cardReportForm = findViewById(R.id.cardReportForm);
        cardLocation = findViewById(R.id.cardLocation);
        lottieReport = findViewById(R.id.lottieReport);
    }

    private void setupCategoryDropdown() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, R.layout.item_category, getCategories());
        autoCategory.setAdapter(adapter);
        autoCategory.setDropDownBackgroundDrawable(
                new android.graphics.drawable.ColorDrawable(android.graphics.Color.WHITE));
    }

    private void setupVisualEffects() {
        if (lottieReport != null) {
            try {
                lottieReport.setAnimation("eco_leaf.json");
                lottieReport.setRepeatCount(com.airbnb.lottie.LottieDrawable.INFINITE);
                lottieReport.playAnimation();
            } catch (Exception e) {
                lottieReport.setVisibility(View.GONE);
                Log.e(TAG, "Lottie animation could not be loaded", e);
            }
        }
    }

    private void setupLaunchers() {
        cameraPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    if (granted) launchCamera();
                    else Toast.makeText(this, getString(R.string.rep_perm_camera), Toast.LENGTH_SHORT).show();
                });

        takePictureLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicture(), success -> {
                    if (success && pendingCameraUri != null) {
                        selectedImageUri = pendingCameraUri;
                        showPreview();
                    }
                });

        galleryPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    if (granted) galleryLauncher.launch("image/*");
                    else Toast.makeText(this, getString(R.string.rep_perm_gallery), Toast.LENGTH_SHORT).show();
                });

        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(), uri -> {
                    if (uri != null) {
                        selectedImageUri = uri;
                        showPreview();
                    }
                });

        locationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    if (granted) fetchLocation();
                    else tvLocation.setText(getString(R.string.rep_perm_denied));
                });
    }

    private void setupListeners() {
        btnTakePhoto.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                launchCamera();
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        btnPickGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));

        btnRemovePhoto.setOnClickListener(v -> removePhoto());

        btnLocate.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                fetchLocation();
            } else {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            }
        });

        btnSubmit.setOnClickListener(v -> submitReport());
    }

    private void launchCamera() {
        try {
            capturedFile = File.createTempFile("report_", ".jpg", getCacheDir());
            pendingCameraUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", capturedFile);
            takePictureLauncher.launch(pendingCameraUri);
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.rep_camera_error) + e.getMessage(), Toast.LENGTH_LONG).show();
            Log.e(TAG, "Camera launch failed", e);
        }
    }

    private void showPreview() {
        if (selectedImageUri == null) return;

        Glide.with(this).load(selectedImageUri).centerCrop().into(ivPreview);
        photoPlaceholder.setVisibility(View.GONE);
        ivPreview.setVisibility(View.VISIBLE);
        btnRemovePhoto.setVisibility(View.VISIBLE);

        ivPreview.setAlpha(0f);
        ivPreview.setScaleX(0.96f);
        ivPreview.setScaleY(0.96f);
        ivPreview.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(300).start();
        btnRemovePhoto.animate().scaleX(1f).scaleY(1f).setDuration(220).start();
    }

    private void removePhoto() {
        selectedImageUri = null;
        Glide.with(this).clear(ivPreview);
        ivPreview.setVisibility(View.GONE);
        btnRemovePhoto.setVisibility(View.GONE);
        photoPlaceholder.setVisibility(View.VISIBLE);
    }

    private void fetchLocation() {
        LocationHelper helper = new LocationHelper(this);
        if (!helper.hasPermission(this)) {
            tvLocation.setText(getString(R.string.rep_perm_required));
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            return;
        }

        tvLocation.setText(getString(R.string.rep_locating));
        helper.getCurrentLocation(new LocationHelper.Callback() {
            @Override
            public void onLocation(double lat, double lng) {
                latitude = lat;
                longitude = lng;
                locationReady = true;
                tvLocation.setText(String.format(java.util.Locale.US, "Lat: %.5f, Lng: %.5f", lat, lng));
            }

            @Override
            public void onError(String message) {
                locationReady = false;
                tvLocation.setText(getString(R.string.common_error_prefix) + message);
            }
        });
    }

    // Validation puis analyse IA multimodale (description + photo)
    private void submitReport() {
        String category = autoCategory.getText().toString().trim();
        String description = etDescription.getText() != null
                ? etDescription.getText().toString().trim() : "";

        if (TextUtils.isEmpty(category)) {
            Toast.makeText(this, getString(R.string.rep_choose_category), Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(description)) {
            Toast.makeText(this, getString(R.string.rep_add_description), Toast.LENGTH_SHORT).show();
            return;
        }
        if (!locationReady) {
            Toast.makeText(this, getString(R.string.rep_gps_required), Toast.LENGTH_SHORT).show();
            return;
        }
        if (selectedImageUri == null) {
            Toast.makeText(this, getString(R.string.rep_photo_required_ai), Toast.LENGTH_LONG).show();
            return;
        }

        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, getString(R.string.session_expired_short), Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        analyzeBeforeSubmit(currentUser.getUid(), category, description);
    }

    private void analyzeBeforeSubmit(String uid, String category, String description) {
        setLoading(true, getString(R.string.rep_ai_running));
        final Uri imageUriToAnalyze = selectedImageUri;

        new Thread(() -> {
            FutureTarget<Bitmap> target = null;
            try {
                target = Glide.with(getApplicationContext())
                        .asBitmap()
                        .load(imageUriToAnalyze)
                        .submit(1024, 1024);

                Bitmap bitmap = target.get();
                if (bitmap == null) throw new IllegalStateException(getString(R.string.rep_image_empty));

                String appLanguage = getResources()
                        .getConfiguration()
                        .getLocales()
                        .get(0)
                        .getLanguage();
                // L'analyseService doit préparer les données de l'image avant son appel réseau.
                aiService.analyzeReport(bitmap, description, appLanguage,
                        new AIContentModerationService.AnalysisCallback() {
                            @Override
                            public void onSuccess(String jsonResult) {
                                try {
                                    AIAnalysisResult result = AIAnalysisParser.parse(jsonResult);
                                    lastAIResult = result;
                                    handleAIResult(uid, category, description, result);
                                } catch (Exception parseError) {
                                    runOnUiThread(() -> {
                                        setLoading(false, null);
                                        showAIError(getString(R.string.rep_ai_invalid));
                                    });
                                    Log.e(TAG, "AI response parsing failed", parseError);
                                }
                            }

                            @Override
                            public void onError(String errorMessage) {
                                runOnUiThread(() -> {
                                    setLoading(false, null);
                                    showAIError(getString(R.string.rep_ai_failed, errorMessage));
                                });
                            }
                        });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setLoading(false, null);
                    Toast.makeText(ReportActivity.this,
                            getString(R.string.rep_image_prepare_failed), Toast.LENGTH_LONG).show();
                });
                Log.e(TAG, "Image preparation failed", e);
            } finally {
                if (target != null) Glide.with(getApplicationContext()).clear(target);
            }
        }).start();
    }


    private void showAIError(String message) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.rep_ai_unavailable))
                .setMessage(message)
                .setPositiveButton(getString(R.string.action_retry), (dialog, which) -> {
                    FirebaseUser user = mAuth.getCurrentUser();
                    if (user != null && selectedImageUri != null) {
                        String category = autoCategory.getText().toString().trim();
                        String description = etDescription.getText() != null
                                ? etDescription.getText().toString().trim() : "";
                        analyzeBeforeSubmit(user.getUid(), category, description);
                    }
                })
                .setNegativeButton(getString(R.string.action_cancel_v2), null)
                .show();
    }


    private void handleAIResult(String uid, String category, String description,
                                AIAnalysisResult result) {
        runOnUiThread(() -> {
            setLoading(false, null);
            String status = result.getOverallStatus();

            if ("CLEAN".equalsIgnoreCase(status)) {
                Toast.makeText(this, getString(R.string.rep_ai_ok_sending),
                        Toast.LENGTH_SHORT).show();
                setLoading(true, getString(R.string.rep_sending));
                uploadPhotoAndSave(uid, category, description, result);
                return;
            }

            if ("FLAGGED".equalsIgnoreCase(status)) {
                String correction = result.getCorrectionMessage();
                if (TextUtils.isEmpty(correction)) {
                    correction = getString(R.string.rep_ai_fix_default);
                }
                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle(getString(R.string.rep_ai_fix_title))
                        .setMessage(getString(R.string.rep_ai_flagged_msg, correction))
                        .setPositiveButton(getString(R.string.action_edit_v2), (dialog, which) -> {
                            // L'utilisateur reste dans le formulaire.
                        })
                        .setCancelable(false)
                        .show();
                return;
            }

            if ("UNCERTAIN".equalsIgnoreCase(status)) {
                String explanation = result.getExplanation();
                if (TextUtils.isEmpty(explanation)) {
                    explanation = getString(R.string.rep_ai_uncertain_default);
                }
                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle(getString(R.string.rep_ai_check_title))
                        .setMessage(getString(R.string.rep_ai_uncertain_msg, explanation))
                        .setPositiveButton(getString(R.string.action_submit_v2), (dialog, which) -> {
                            setLoading(true, getString(R.string.rep_sending));
                            uploadPhotoAndSave(uid, category, description, result);
                        })
                        .setNegativeButton(getString(R.string.action_edit_v2), null)
                        .setCancelable(false)
                        .show();
                return;
            }

            Toast.makeText(this, getString(R.string.rep_ai_unknown),
                    Toast.LENGTH_LONG).show();
        });
    }

    private void uploadPhotoAndSave(String uid, String category, String description,
                                    AIAnalysisResult aiResult) {
        final Uri imageToUpload = selectedImageUri;
        if (imageToUpload == null) {
            setLoading(false, null);
            Toast.makeText(this, getString(R.string.rep_photo_missing), Toast.LENGTH_SHORT).show();
            return;
        }

        new Thread(() -> {
            File compressed = null;
            try {
                compressed = ImageUtils.compressImage(this, imageToUpload, "report.jpg");
                if (compressed == null || !compressed.exists()) {
                    throw new IllegalStateException(getString(R.string.rep_compress_failed));
                }
                File finalCompressed = compressed;
                MediaManager.get().upload(Uri.fromFile(finalCompressed))
                        .unsigned("ecotrack_reports")
                        .option("folder", "ecotrack/reports/" + uid)
                        .callback(new UploadCallback() {
                            @Override
                            public void onStart(String requestId) {
                                runOnUiThread(() -> setLoading(true, getString(R.string.rep_uploading)));
                            }

                            @Override
                            public void onProgress(String requestId, long bytes, long totalBytes) {
                                // ProgressBar indeterminate: aucune mise à jour nécessaire.
                            }

                            @Override
                            public void onSuccess(String requestId, Map resultData) {
                                String secureUrl = (String) resultData.get("secure_url");
                                if (TextUtils.isEmpty(secureUrl)) {
                                    runOnUiThread(() -> {
                                        setLoading(false, null);
                                        Toast.makeText(ReportActivity.this,
                                                getString(R.string.rep_no_url),
                                                Toast.LENGTH_LONG).show();
                                    });
                                    finalCompressed.delete();
                                    return;
                                }
                                saveReport(uid, category, description, secureUrl, aiResult);
                                finalCompressed.delete();
                            }

                            @Override
                            public void onError(String requestId, ErrorInfo error) {
                                runOnUiThread(() -> {
                                    setLoading(false, null);
                                    Toast.makeText(ReportActivity.this,
                                            getString(R.string.upload_failed_prefix) + error.getDescription(),
                                            Toast.LENGTH_LONG).show();
                                });
                                finalCompressed.delete();
                            }

                            @Override
                            public void onReschedule(String requestId, ErrorInfo error) {
                                Log.w(TAG, "Cloudinary upload rescheduled: " + error.getDescription());
                            }
                        })
                        .dispatch();
            } catch (Exception e) {
                if (compressed != null) compressed.delete();
                runOnUiThread(() -> {
                    setLoading(false, null);
                    Toast.makeText(ReportActivity.this,
                            getString(R.string.rep_image_error) + e.getMessage(), Toast.LENGTH_LONG).show();
                });
                Log.e(TAG, "Photo upload preparation failed", e);
            }
        }).start();
    }

    private void saveReport(String uid, String category, String description,
                            String photoUrl, AIAnalysisResult aiResult) {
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

        if (aiResult != null) {
            data.put("aiReview", createAIReviewMap(aiResult));
        }

        db.collection("reports").add(data)
                .addOnSuccessListener(docRef -> {
                    setLoading(false, null);
                    Toast.makeText(this, getString(R.string.rep_sent), Toast.LENGTH_LONG).show();
                    startActivity(new android.content.Intent(this, MyReportsActivity.class));
                    finish();
                })
                .addOnFailureListener(e -> {
                    setLoading(false, null);
                    Toast.makeText(this, getString(R.string.common_error_prefix) + e.getMessage(), Toast.LENGTH_LONG).show();
                    Log.e(TAG, "Firestore save failed", e);
                });
    }

    private Map<String, Object> createAIReviewMap(AIAnalysisResult result) {
        Map<String, Object> aiReview = new HashMap<>();
        aiReview.put("overallStatus", result.getOverallStatus());
        aiReview.put("textSafety", result.getTextSafety());
        aiReview.put("textClarity", result.getTextClarity());
        aiReview.put("textIssues", result.getTextIssues());
        aiReview.put("imageSafety", result.getImageSafety());
        aiReview.put("environmentalRelevance", result.getEnvironmentalRelevance());
        aiReview.put("environmentalIssue", result.getEnvironmentalIssue());
        aiReview.put("imageTextConsistency", result.getImageTextConsistency());
        aiReview.put("recommendation", result.getRecommendation());
        aiReview.put("explanation", result.getExplanation());
        aiReview.put("correctionMessage", result.getCorrectionMessage());
        aiReview.put("confidence", result.getConfidence());
        aiReview.put("humanReviewRequired", "UNCERTAIN".equalsIgnoreCase(result.getOverallStatus()));
        aiReview.put("analyzedAt", FieldValue.serverTimestamp());
        return aiReview;
    }

    private void setLoading(boolean loading, String customText) {
        if (progressSubmit != null) {
            progressSubmit.setVisibility(loading ? View.VISIBLE : View.GONE);
        }
        btnSubmit.setEnabled(!loading);
        btnTakePhoto.setEnabled(!loading);
        btnPickGallery.setEnabled(!loading);
        btnLocate.setEnabled(!loading);
        btnRemovePhoto.setEnabled(!loading);

        btnSubmit.setText(loading
                ? (customText != null ? customText : getString(R.string.common_in_progress))
                : getString(R.string.soumettre_le_signalement));
        btnSubmit.animate().alpha(loading ? 0.75f : 1f).setDuration(180).start();
    }

    private void setLoading(boolean loading) {
        setLoading(loading, null);
    }
}
