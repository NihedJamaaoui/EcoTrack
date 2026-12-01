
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

    private MaterialButton btnSave, btnLogout, btnResetPassword, btnChangePassword;
    private TextView tvProfileRole;
    private ProgressBar progressSave;
    private FloatingActionButton fabChangePhoto;

    private MaterialCardView cardProfile, cardStatistics, cardBadges;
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

    @Override
    protected void onResume() {
        super.onResume();
        // Si le mot de passe a été changé via l'e-mail de réinitialisation → reconnexion
        tn.isims.tp.ecotrack.utils.SessionGuard.check(this);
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
        btnChangePassword = findViewById(R.id.btnChangePassword);
        tvProfileRole = findViewById(R.id.tvProfileRole);

        progressSave = findViewById(R.id.progressSave);
        fabChangePhoto = findViewById(R.id.fabChangePhoto);

        cardProfile = findViewById(R.id.cardProfile);
        cardStatistics = findViewById(R.id.cardStatistics);
        cardBadges = findViewById(R.id.cardBadges);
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

        // Changement du mot de passe dans l'application → reconnexion obligatoire
        btnChangePassword.setOnClickListener(v -> showChangePasswordDialog());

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
                                    : getString(R.string.default_user_name);
                        }
                    }

                    etName.setText(name);
                    tvProfileName.setText(name);

                    if (user.email != null && !user.email.isEmpty()) {
                        tvProfileEmail.setText(user.email);
                    }

                    // Le modérateur n'a ni points ni badges : on adapte le profil
                    if (user.isModerator()) {
                        tvProfileRole.setText(R.string.profile_role_moderator);
                        cardStatistics.setVisibility(View.GONE);
                        cardBadges.setVisibility(View.GONE);
                    } else {
                        tvProfileRole.setText(R.string.profile_role_resident);
                        cardStatistics.setVisibility(View.VISIBLE);
                        cardBadges.setVisibility(View.VISIBLE);
                        // Points gagnés ailleurs (signalement résolu) → badges mis à jour
                        tn.isims.tp.ecotrack.utils.BadgeUtils.sync(current.getUid(), user.badges, user.points);
                    }

                    animateCounter(tvStatPoints, (int) user.points);

                    java.util.List<String> earned =
                            tn.isims.tp.ecotrack.utils.BadgeUtils.merged(user.badges, user.points);
                    int badgeCount = earned.size();
                    renderBadges(earned, user.points);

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
                                getString(R.string.prof_load_error) + e.getMessage(),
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
                                getString(R.string.reports_load_error),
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
            tilName.setError(getString(R.string.prof_enter_name));
            etName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(newEmail)) {
            tilEmail.setError(getString(R.string.prof_enter_email));
            etEmail.requestFocus();
            return;
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(newEmail).matches()) {
            tilEmail.setError(getString(R.string.auth_email_invalid));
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
                                            getString(R.string.prof_updated),
                                            Toast.LENGTH_SHORT
                                    ).show();
                                }
                            })
                            .addOnFailureListener(e -> {
                                setLoading(false);

                                Toast.makeText(
                                        this,
                                        getString(R.string.prof_firestore_error) + e.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();
                            });
                })
                .addOnFailureListener(e -> {
                    setLoading(false);

                    Toast.makeText(
                            this,
                            getString(R.string.prof_update_error) + e.getMessage(),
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
                            getString(R.string.prof_email_verification_sent, newEmail),
                            Toast.LENGTH_LONG
                    ).show();
                })
                .addOnFailureListener(e -> {
                    setLoading(false);

                    Toast.makeText(
                            this,
                            getString(R.string.prof_email_error) + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    /**
     * Envoi de la photo de profil vers Cloudinary.
     * Corrections :
     *  - « overwrite » et « public_id » ne sont pas autorisés avec un upload NON signé
     *    (preset « ecotrack_reports ») → Cloudinary refusait l'envoi ;
     *  - la photo est compressée (comme pour les signalements) avant l'envoi ;
     *  - set(..., merge) au lieu de update() : fonctionne même si le document n'a pas encore ce champ.
     */
    private void uploadPhoto() {
        FirebaseUser current = mAuth.getCurrentUser();
        if (current == null || pendingImageUri == null) return;

        setLoading(true);
        Toast.makeText(this, R.string.photo_preparing, Toast.LENGTH_SHORT).show();

        final String uid = current.getUid();
        final Uri source = pendingImageUri;

        new Thread(() -> {
            java.io.File compressed;
            try {
                compressed = tn.isims.tp.ecotrack.utils.ImageUtils.compressImage(
                        this, source, "profile_" + System.currentTimeMillis() + ".jpg");
            } catch (Exception e) {
                runOnUiThread(() -> onPhotoUploadError(e.getMessage()));
                return;
            }
            final java.io.File file = compressed;
            runOnUiThread(() -> {
                try {
                    MediaManager.get()
                            .upload(Uri.fromFile(file))
                            .unsigned("ecotrack_reports")
                            .option("folder", "ecotrack/profiles/" + uid)
                            .callback(new UploadCallback() {
                                @Override public void onStart(String requestId) { }
                                @Override public void onProgress(String requestId, long bytes, long totalBytes) { }

                                @Override
                                public void onSuccess(String requestId, Map resultData) {
                                    Object url = resultData.get("secure_url");
                                    if (url == null) url = resultData.get("url");
                                    if (url == null) {
                                        runOnUiThread(() -> onPhotoUploadError("URL"));
                                        return;
                                    }
                                    savePhotoUrl(current, uid, url.toString());
                                }

                                @Override
                                public void onError(String requestId, ErrorInfo error) {
                                    runOnUiThread(() -> onPhotoUploadError(error.getDescription()));
                                }

                                @Override public void onReschedule(String requestId, ErrorInfo error) { }
                            })
                            .dispatch();
                } catch (Exception e) {
                    onPhotoUploadError(e.getMessage());
                }
            });
        }).start();
    }

    private void savePhotoUrl(FirebaseUser current, String uid, String imageUrl) {
        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("photoUrl", imageUrl);

        db.collection("users").document(uid)
                .set(data, com.google.firebase.firestore.SetOptions.merge())
                .addOnSuccessListener(unused -> {
                    current.updateProfile(new UserProfileChangeRequest.Builder()
                            .setPhotoUri(Uri.parse(imageUrl)).build());
                    runOnUiThread(() -> {
                        setLoading(false);
                        Glide.with(ProfileActivity.this).load(imageUrl).circleCrop().into(ivAvatar);
                        Toast.makeText(ProfileActivity.this, R.string.photo_updated, Toast.LENGTH_SHORT).show();
                    });
                })
                .addOnFailureListener(e -> runOnUiThread(() -> onPhotoUploadError(e.getMessage())));
    }

    private void onPhotoUploadError(String message) {
        setLoading(false);
        Toast.makeText(this, getString(R.string.photo_upload_failed, message), Toast.LENGTH_LONG).show();
        // On remet l'ancienne photo
        loadProfile();
    }

    // =========================================================
    // CHANGEMENT DU MOT DE PASSE
    // =========================================================

    /** Les 3 badges : gagnés en couleur, à débloquer en gris avec le seuil de points. */
    private void renderBadges(java.util.List<String> earned, long points) {
        android.widget.LinearLayout container = findViewById(R.id.badgesContainer);
        TextView hint = findViewById(R.id.tvBadgesHint);
        container.removeAllViews();
        for (int i = 0; i < tn.isims.tp.ecotrack.utils.BadgeUtils.IDS.length; i++) {
            String id = tn.isims.tp.ecotrack.utils.BadgeUtils.IDS[i];
            boolean ok = earned.contains(id);
            View tile = getLayoutInflater().inflate(R.layout.item_badge, container, false);
            ((TextView) tile.findViewById(R.id.tvBadgeEmoji)).setText(tn.isims.tp.ecotrack.utils.BadgeUtils.EMOJIS[i]);
            String label = tn.isims.tp.ecotrack.utils.BadgeUtils.label(this, id);
            ((TextView) tile.findViewById(R.id.tvBadgeName)).setText(label.substring(label.indexOf(' ') + 1));
            ((TextView) tile.findViewById(R.id.tvBadgeInfo)).setText(ok ? getString(R.string.badge_earned)
                    : getString(R.string.badge_locked, tn.isims.tp.ecotrack.utils.BadgeUtils.THRESHOLDS[i]));
            tile.setAlpha(ok ? 1f : 0.45f);
            container.addView(tile);
        }
        hint.setText(getString(R.string.badges_hint, earned.size()));
    }

    private void showChangePasswordDialog() {
        FirebaseUser current = mAuth.getCurrentUser();
        if (current == null || current.getEmail() == null) return;

        View view = getLayoutInflater().inflate(R.layout.dialog_change_password, null);
        TextInputLayout tilCurrent = view.findViewById(R.id.tilCurrentPassword);
        TextInputLayout tilNew = view.findViewById(R.id.tilNewPassword);
        TextInputLayout tilConfirm = view.findViewById(R.id.tilConfirmNewPassword);
        TextInputEditText etCurrent = view.findViewById(R.id.etCurrentPassword);
        TextInputEditText etNew = view.findViewById(R.id.etNewPassword);
        TextInputEditText etConfirm = view.findViewById(R.id.etConfirmNewPassword);
        ProgressBar progress = view.findViewById(R.id.progressChangePassword);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.change_password_action)
                .setView(view)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null) // géré plus bas (pas de fermeture auto)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String oldPwd = etCurrent.getText() != null ? etCurrent.getText().toString() : "";
            String newPwd = etNew.getText() != null ? etNew.getText().toString() : "";
            String confirm = etConfirm.getText() != null ? etConfirm.getText().toString() : "";

            tilCurrent.setError(null);
            tilNew.setError(null);
            tilConfirm.setError(null);

            if (oldPwd.isEmpty()) { tilCurrent.setError(getString(R.string.password_error_required)); return; }
            if (newPwd.length() < 6) { tilNew.setError(getString(R.string.password_error_short)); return; }
            if (newPwd.equals(oldPwd)) { tilNew.setError(getString(R.string.password_error_same)); return; }
            if (!newPwd.equals(confirm)) { tilConfirm.setError(getString(R.string.password_error_mismatch)); return; }

            progress.setVisibility(View.VISIBLE);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);

            // Firebase exige une connexion récente : on ré-authentifie avec l'ancien mot de passe
            com.google.firebase.auth.AuthCredential credential =
                    com.google.firebase.auth.EmailAuthProvider.getCredential(current.getEmail(), oldPwd);

            current.reauthenticate(credential)
                    .addOnSuccessListener(r -> current.updatePassword(newPwd)
                            .addOnSuccessListener(u -> {
                                dialog.dismiss();
                                // Mot de passe changé → déconnexion et retour à la connexion
                                mAuth.signOut();
                                Toast.makeText(this, R.string.password_changed_relogin, Toast.LENGTH_LONG).show();
                                Intent intent = new Intent(this, LoginActivity.class);
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                startActivity(intent);
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                progress.setVisibility(View.GONE);
                                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                tilNew.setError(e.getMessage());
                            }))
                    .addOnFailureListener(e -> {
                        progress.setVisibility(View.GONE);
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        tilCurrent.setError(getString(R.string.password_error_current));
                    });
        }));
        dialog.show();
    }

    private void sendResetPassword() {
        FirebaseUser current = mAuth.getCurrentUser();

        if (current == null || current.getEmail() == null) {
            Toast.makeText(
                    this,
                    getString(R.string.prof_email_missing),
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
                            getString(R.string.reset_email_sent, current.getEmail()),
                            Toast.LENGTH_LONG
                    ).show();
                })
                .addOnFailureListener(e -> {
                    btnResetPassword.setEnabled(true);

                    Toast.makeText(
                            this,
                            getString(R.string.common_error_prefix) + e.getMessage(),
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
        btnChangePassword.setEnabled(!loading);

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
