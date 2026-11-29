
package tn.isims.tp.ecotrack;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.cloudinary.android.MediaManager;
import com.cloudinary.android.callback.ErrorInfo;
import com.cloudinary.android.callback.UploadCallback;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Map;

import tn.isims.tp.ecotrack.models.User;

public class ProfileActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private ImageView ivAvatar;
    private TextView tvProfileName, tvProfileEmail;
    private TextView tvStatPoints, tvStatBadges, tvStatReports;

    private TextInputLayout tilName, tilEmail;
    private TextInputEditText etName, etEmail;

    private MaterialButton btnSave, btnLogout, btnResetPassword;
    private ProgressBar progressSave;
    private FloatingActionButton fabChangePhoto;

    private MaterialCardView cardProfile, cardStatistics;
    private MaterialCardView cardPersonalInfo, cardPassword;
    private boolean isEditing = false;
    private Uri pendingImageUri;

    private ActivityResultLauncher<String> galleryLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        bindViews();
        setupGalleryLauncher();
        setupListeners();
        setupAnimations();
        loadProfile();
    }

    private void bindViews() {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        ivAvatar = findViewById(R.id.ivAvatar);

        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);

        tvStatPoints = findViewById(R.id.tvStatPoints);
        tvStatBadges = findViewById(R.id.tvStatBadges);
        tvStatReports = findViewById(R.id.tvStatReports);

        tilName = findViewById(R.id.tilName);
        tilEmail = findViewById(R.id.tilEmail);

        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);

        btnSave = findViewById(R.id.btnSave);
        btnLogout = findViewById(R.id.btnLogout);
        btnResetPassword = findViewById(R.id.btnResetPassword);

        progressSave = findViewById(R.id.progressSave);
        fabChangePhoto = findViewById(R.id.fabChangePhoto);

        cardProfile = findViewById(R.id.cardProfile);
        cardStatistics = findViewById(R.id.cardStatistics);
        cardPersonalInfo = findViewById(R.id.cardPersonalInfo);
        cardPassword = findViewById(R.id.cardPassword);
    }

    private void setupGalleryLauncher() {
        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        pendingImageUri = uri;

                        Glide.with(this)
                                .load(uri)
                                .circleCrop()
                                .into(ivAvatar);

                        uploadPhoto();
                    }
                }
        );
    }

    private void setupListeners() {

        fabChangePhoto.setOnClickListener(v ->
                galleryLauncher.launch("image/*")
        );

        btnSave.setOnClickListener(v -> {
            if (!isEditing) {
                setEditMode(true);
            } else {
                saveProfile();
            }
        });

        btnResetPassword.setOnClickListener(v -> sendResetPassword());

        btnLogout.setOnClickListener(v -> confirmLogout());
    }

    private void setEditMode(boolean editing) {

        isEditing = editing;

        etName.setEnabled(editing);
        etEmail.setEnabled(editing);

        etName.setFocusable(editing);
        etName.setFocusableInTouchMode(editing);
        etName.setCursorVisible(editing);

        etEmail.setFocusable(editing);
        etEmail.setFocusableInTouchMode(editing);
        etEmail.setCursorVisible(editing);

        if (editing) {
            btnSave.setText(R.string.enregistrer_les_modifications);

            btnSave.setIconResource(android.R.drawable.ic_menu_save);

            etName.requestFocus();

        } else {
            btnSave.setText(R.string.modifier);

            btnSave.setIconResource(android.R.drawable.ic_menu_edit);
        }

        btnSave.setEnabled(true);
    }

    private void loadProfile() {
        FirebaseUser current = mAuth.getCurrentUser();

        if (current == null) {
            finish();
            return;
        }

        String authEmail = current.getEmail();

        if (authEmail != null) {
            etEmail.setText(authEmail);
            tvProfileEmail.setText(authEmail);
        }

        if (current.getDisplayName() != null) {
            etName.setText(current.getDisplayName());
            tvProfileName.setText(current.getDisplayName());
        }

        if (current.getPhotoUrl() != null) {
            Glide.with(this)
                    .load(current.getPhotoUrl())
                    .circleCrop()
                    .placeholder(R.drawable.ic_ecotrack_logo)
                    .into(ivAvatar);
        }

        loadUserData(current);
        loadReportCount(current.getUid());
    }

    private void loadUserData(FirebaseUser current) {
        db.collection("users")
                .document(current.getUid())
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        return;
                    }

                    User user = doc.toObject(User.class);

                    if (user == null) {
                        return;
                    }

                    String name = user.displayName;

                    if (name == null || name.trim().isEmpty()) {
                        name = current.getDisplayName();

                        if (name == null || name.trim().isEmpty()) {
                            name = current.getEmail() != null
                                    ? current.getEmail().split("@")[0]
                                    : "Utilisateur";
                        }
                    }

                    etName.setText(name);
                    tvProfileName.setText(name);

                    if (user.email != null && !user.email.isEmpty()) {
                        tvProfileEmail.setText(user.email);
                    }

                    animateCounter(tvStatPoints, (int) user.points);

                    int badgeCount = user.badges != null
                            ? user.badges.size()
                            : 0;

                    animateCounter(tvStatBadges, badgeCount);

                    if (user.photoUrl != null && !user.photoUrl.isEmpty()) {
                        Glide.with(this)
                                .load(user.photoUrl)
                                .circleCrop()
                                .placeholder(R.drawable.ic_ecotrack_logo)
                                .into(ivAvatar);
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(
                                this,
                                "Impossible de charger le profil : " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

    private void loadReportCount(String uid) {
        db.collection("reports")
                .whereEqualTo("userId", uid)
                .get()
                .addOnSuccessListener(query ->
                        animateCounter(tvStatReports, query.size())
                )
                .addOnFailureListener(e ->
                        Toast.makeText(
                                this,
                                "Erreur de chargement des signalements",
                                Toast.LENGTH_SHORT
                        ).show()
                );
    }

    private void saveProfile() {
        String newName = etName.getText() != null
                ? etName.getText().toString().trim()
                : "";

        String newEmail = etEmail.getText() != null
                ? etEmail.getText().toString().trim()
                : "";

        tilName.setError(null);
        tilEmail.setError(null);

        if (TextUtils.isEmpty(newName)) {
            tilName.setError("Veuillez saisir votre nom");
            etName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(newEmail)) {
            tilEmail.setError("Veuillez saisir votre adresse e-mail");
            etEmail.requestFocus();
            return;
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(newEmail).matches()) {
            tilEmail.setError("Adresse e-mail invalide");
            etEmail.requestFocus();
            return;
        }

        FirebaseUser current = mAuth.getCurrentUser();

        if (current == null) {
            finish();
            return;
        }

        setLoading(true);

        String uid = current.getUid();
        String oldEmail = current.getEmail();

        UserProfileChangeRequest profileUpdates =
                new UserProfileChangeRequest.Builder()
                        .setDisplayName(newName)
                        .build();

        // Mise à jour du nom dans Firebase Auth.
        current.updateProfile(profileUpdates)
                .addOnSuccessListener(unused -> {

                    // Mise à jour du nom dans Firestore.
                    db.collection("users")
                            .document(uid)
                            .update("displayName", newName)
                            .addOnSuccessListener(aVoid -> {

                                tvProfileName.setText(newName);

                                if (oldEmail != null &&
                                        !oldEmail.equalsIgnoreCase(newEmail)) {

                                    updateEmail(current, newEmail);

                                } else {

                                    setLoading(false);
                                    setEditMode(false);

                                    Toast.makeText(
                                            this,
                                            "Profil mis à jour avec succès",
                                            Toast.LENGTH_SHORT
                                    ).show();
                                }
                            })
                            .addOnFailureListener(e -> {
                                setLoading(false);

                                Toast.makeText(
                                        this,
                                        "Erreur Firestore : " + e.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();
                            });
                })
                .addOnFailureListener(e -> {
                    setLoading(false);

                    Toast.makeText(
                            this,
                            "Erreur de mise à jour : " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void updateEmail(FirebaseUser user, String newEmail) {
        user.verifyBeforeUpdateEmail(newEmail)
                .addOnSuccessListener(unused -> {
                    setLoading(false);
                    setEditMode(false);

                    Toast.makeText(
                            this,
                            "Un e-mail de vérification a été envoyé à "
                                    + newEmail
                                    + ". Confirmez le lien pour finaliser le changement.",
                            Toast.LENGTH_LONG
                    ).show();
                })
                .addOnFailureListener(e -> {
                    setLoading(false);

                    Toast.makeText(
                            this,
                            "Erreur e-mail : " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void uploadPhoto() {
        FirebaseUser current = mAuth.getCurrentUser();

        if (current == null || pendingImageUri == null) {
            return;
        }

        setLoading(true);

        String uid = current.getUid();

        try {
            MediaManager.get()
                    .upload(pendingImageUri)
                    .unsigned("ecotrack_reports")
                    .option("folder", "ecotrack/profiles/" + uid)
                    .option("public_id", "profile_" + uid)
                    .option("overwrite", true)
                    .callback(new UploadCallback() {

                        @Override
                        public void onStart(String requestId) {
                        }

                        @Override
                        public void onProgress(
                                String requestId,
                                long bytes,
                                long totalBytes
                        ) {
                        }

                        @Override
                        public void onSuccess(
                                String requestId,
                                Map resultData
                        ) {
                            String imageUrl = (String) resultData.get("secure_url");

                            if (imageUrl == null || imageUrl.isEmpty()) {
                                runOnUiThread(() -> {
                                    setLoading(false);
                                    Toast.makeText(
                                            ProfileActivity.this,
                                            "URL de la photo indisponible",
                                            Toast.LENGTH_LONG
                                    ).show();
                                });
                                return;
                            }

                            db.collection("users")
                                    .document(uid)
                                    .update("photoUrl", imageUrl)
                                    .addOnSuccessListener(unused -> {

                                        UserProfileChangeRequest request =
                                                new UserProfileChangeRequest.Builder()
                                                        .setPhotoUri(Uri.parse(imageUrl))
                                                        .build();

                                        current.updateProfile(request);

                                        runOnUiThread(() -> {
                                            setLoading(false);

                                            Glide.with(ProfileActivity.this)
                                                    .load(imageUrl)
                                                    .circleCrop()
                                                    .into(ivAvatar);

                                            Toast.makeText(
                                                    ProfileActivity.this,
                                                    "Photo de profil mise à jour",
                                                    Toast.LENGTH_SHORT
                                            ).show();
                                        });
                                    })
                                    .addOnFailureListener(e ->
                                            runOnUiThread(() -> {
                                                setLoading(false);
                                                Toast.makeText(
                                                        ProfileActivity.this,
                                                        "Erreur Firestore : " + e.getMessage(),
                                                        Toast.LENGTH_LONG
                                                ).show();
                                            })
                                    );
                        }

                        @Override
                        public void onError(
                                String requestId,
                                ErrorInfo error
                        ) {
                            runOnUiThread(() -> {
                                setLoading(false);

                                Toast.makeText(
                                        ProfileActivity.this,
                                        "Upload échoué : " + error.getDescription(),
                                        Toast.LENGTH_LONG
                                ).show();
                            });
                        }

                        @Override
                        public void onReschedule(
                                String requestId,
                                ErrorInfo error
                        ) {
                        }
                    })
                    .dispatch();

        } catch (Exception e) {
            setLoading(false);

            Toast.makeText(
                    this,
                    "Erreur Cloudinary : " + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void sendResetPassword() {
        FirebaseUser current = mAuth.getCurrentUser();

        if (current == null || current.getEmail() == null) {
            Toast.makeText(
                    this,
                    "Adresse e-mail introuvable",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        btnResetPassword.setEnabled(false);

        mAuth.sendPasswordResetEmail(current.getEmail())
                .addOnSuccessListener(unused -> {
                    btnResetPassword.setEnabled(true);

                    Toast.makeText(
                            this,
                            "E-mail de réinitialisation envoyé à "
                                    + current.getEmail(),
                            Toast.LENGTH_LONG
                    ).show();
                })
                .addOnFailureListener(e -> {
                    btnResetPassword.setEnabled(true);

                    Toast.makeText(
                            this,
                            "Erreur : " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }


    private void confirmLogout() {

        View dialogView = getLayoutInflater()
                .inflate(R.layout.dialog_logout, null);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogView)
                .create();

        TextView btnCancel = dialogView.findViewById(R.id.btnCancelLogout);
        MaterialButton btnConfirm = dialogView.findViewById(R.id.btnConfirmLogout);

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnConfirm.setOnClickListener(v -> {
            dialog.dismiss();

            mAuth.signOut();

            Intent intent = new Intent(
                    ProfileActivity.this,
                    LoginActivity.class
            );

            intent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK |
                            Intent.FLAG_ACTIVITY_CLEAR_TASK
            );

            startActivity(intent);

            overridePendingTransition(
                    R.anim.slide_in_left,
                    R.anim.slide_out_right
            );

            finish();
        });

        dialog.setOnShowListener(v -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawableResource(
                        android.R.color.transparent
                );

                dialog.getWindow().setDimAmount(0.65f);
            }
        });

        dialog.show();
    }

    private void setLoading(boolean loading) {
        progressSave.setVisibility(loading ? View.VISIBLE : View.GONE);

        btnSave.setEnabled(!loading);
        fabChangePhoto.setEnabled(!loading);
        btnResetPassword.setEnabled(!loading);

        btnSave.setAlpha(loading ? 0.6f : 1f);
        fabChangePhoto.setAlpha(loading ? 0.6f : 1f);
    }

    private void setupAnimations() {
        View[] cards = {
                cardProfile,
                cardStatistics,
                cardPersonalInfo,
                cardPassword,
                btnLogout
        };

        for (int i = 0; i < cards.length; i++) {
            View view = cards[i];

            view.setAlpha(0f);
            view.setTranslationY(35f);

            view.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(i * 90L)
                    .setDuration(450)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }

        ivAvatar.setScaleX(0.85f);
        ivAvatar.setScaleY(0.85f);

        ivAvatar.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(450)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void animateCounter(TextView textView, int target) {
        if (target < 0) {
            target = 0;
        }

        android.animation.ValueAnimator animator =
                android.animation.ValueAnimator.ofInt(0, target);

        animator.setDuration(900);

        animator.addUpdateListener(animation ->
                textView.setText(String.valueOf(animation.getAnimatedValue()))
        );

        animator.start();
    }
}
