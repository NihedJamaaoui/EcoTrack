package tn.isims.tp.ecotrack.moderator;

import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.util.Pair;

import com.bumptech.glide.Glide;
import com.cloudinary.android.MediaManager;
import com.cloudinary.android.callback.ErrorInfo;
import com.cloudinary.android.callback.UploadCallback;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.io.File;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.utils.ImageUtils;

/**
 * Formulaire du modérateur pour lancer (ou modifier, extra "challengeId") un défi :
 * nom, image, description, lieu, période, objectif, points, méthode de validation, règles.
 * Le défi est enregistré dans la collection « challenges » et apparaît immédiatement chez les résidents.
 */
public class CreateChallengeActivity extends AppCompatActivity {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private TextInputLayout tilTitle, tilDescription, tilPeriod, tilTarget, tilPoints;
    private TextInputEditText etTitle, etDescription, etLocation, etPeriod, etTarget, etPoints, etRules;
    private AutoCompleteTextView acValidation;
    private View coverPlaceholder, cardCoverPreview;
    private ImageView ivCoverPreview;
    private MaterialButton btnPublish;
    private ProgressBar progressPublish;

    private Uri pickedImage;          // nouvelle image choisie
    private String existingImageUrl;  // image déjà enregistrée (mode modification)
    private Date startDate, endDate;
    private String editingId;         // null = création
    private boolean publishing = false;

    private ActivityResultLauncher<String> imagePicker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_challenge);

        bindViews();
        tn.isims.tp.ecotrack.utils.EdgeToEdge.apply(this, findViewById(R.id.createHeader),
                findViewById(R.id.createBottomBar));
        setupValidationDropdown();

        imagePicker = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri == null) return;
            pickedImage = uri;
            showCover(uri, null);
        });

        findViewById(R.id.coverPicker).setOnClickListener(v -> imagePicker.launch("image/*"));
        findViewById(R.id.btnRemoveCover).setOnClickListener(v -> {
            pickedImage = null;
            existingImageUrl = null;
            cardCoverPreview.setVisibility(View.GONE);
            coverPlaceholder.setVisibility(View.VISIBLE);
        });
        etPeriod.setOnClickListener(v -> openPeriodPicker());
        btnPublish.setOnClickListener(v -> publish());
        findViewById(R.id.btnCloseCreate).setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        // Évite de perdre un formulaire rempli par erreur
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (publishing) return;
                if (hasContent()) {
                    new MaterialAlertDialogBuilder(CreateChallengeActivity.this)
                            .setTitle(R.string.create_challenge_discard_title)
                            .setMessage(R.string.create_challenge_discard_message)
                            .setNegativeButton(R.string.action_cancel, null)
                            .setPositiveButton(R.string.create_challenge_discard, (d, w) -> finish())
                            .show();
                } else {
                    finish();
                }
            }
        });

        // Période par défaut : aujourd'hui → dans 14 jours
        Calendar c = Calendar.getInstance();
        startDate = startOfDay(c.getTime());
        c.add(Calendar.DAY_OF_YEAR, 14);
        endDate = endOfDay(c.getTime());
        renderPeriod();

        editingId = getIntent().getStringExtra("challengeId");
        if (editingId != null) loadForEdit();
    }

    private void bindViews() {
        tilTitle = findViewById(R.id.tilChallengeTitle);
        tilDescription = findViewById(R.id.tilChallengeDescription);
        tilPeriod = findViewById(R.id.tilChallengePeriod);
        tilTarget = findViewById(R.id.tilChallengeTarget);
        tilPoints = findViewById(R.id.tilChallengePoints);
        etTitle = findViewById(R.id.etChallengeTitle);
        etDescription = findViewById(R.id.etChallengeDescription);
        etLocation = findViewById(R.id.etChallengeLocation);
        etPeriod = findViewById(R.id.etChallengePeriod);
        etTarget = findViewById(R.id.etChallengeTarget);
        etPoints = findViewById(R.id.etChallengePoints);
        etRules = findViewById(R.id.etChallengeRules);
        acValidation = findViewById(R.id.acChallengeValidation);
        coverPlaceholder = findViewById(R.id.coverPlaceholder);
        cardCoverPreview = findViewById(R.id.cardCoverPreview);
        ivCoverPreview = findViewById(R.id.ivCoverPreview);
        btnPublish = findViewById(R.id.btnPublishChallenge);
        progressPublish = findViewById(R.id.progressPublish);
    }

    private void setupValidationDropdown() {
        String[] methods = {
                getString(R.string.validation_photo),
                getString(R.string.validation_declaration),
                getString(R.string.validation_moderator)
        };
        acValidation.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, methods));
        acValidation.setText(methods[0], false);
    }

    private void showCover(Uri uri, String url) {
        coverPlaceholder.setVisibility(View.GONE);
        cardCoverPreview.setVisibility(View.VISIBLE);
        Glide.with(this).load(uri != null ? uri : url).centerCrop().into(ivCoverPreview);
    }

    // =========================================================
    // PÉRIODE
    // =========================================================

    private void openPeriodPicker() {
        CalendarConstraints constraints = new CalendarConstraints.Builder()
                .setValidator(DateValidatorPointForward.now())
                .build();
        MaterialDatePicker<Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText(R.string.create_challenge_period)
                .setCalendarConstraints(constraints)
                .setSelection(new Pair<>(toUtcMidnight(startDate), toUtcMidnight(endDate)))
                .build();
        picker.addOnPositiveButtonClickListener(sel -> {
            if (sel == null || sel.first == null || sel.second == null) return;
            startDate = startOfDay(fromUtcMidnight(sel.first));
            endDate = endOfDay(fromUtcMidnight(sel.second));
            tilPeriod.setError(null);
            renderPeriod();
        });
        picker.show(getSupportFragmentManager(), "period");
    }

    private void renderPeriod() {
        DateFormat f = DateFormat.getDateInstance(DateFormat.MEDIUM,
                getResources().getConfiguration().getLocales().get(0));
        etPeriod.setText(getString(R.string.challenge_period_range, f.format(startDate), f.format(endDate)));
    }

    /** Le sélecteur de dates travaille en UTC : conversion vers la date locale. */
    private static long toUtcMidnight(Date local) {
        Calendar l = Calendar.getInstance();
        l.setTime(local);
        Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        u.clear();
        u.set(l.get(Calendar.YEAR), l.get(Calendar.MONTH), l.get(Calendar.DAY_OF_MONTH));
        return u.getTimeInMillis();
    }

    private static Date fromUtcMidnight(long utc) {
        Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        u.setTimeInMillis(utc);
        Calendar l = Calendar.getInstance();
        l.clear();
        l.set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH));
        return l.getTime();
    }

    private static Date startOfDay(Date d) {
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTime();
    }

    private static Date endOfDay(Date d) {
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        c.set(Calendar.HOUR_OF_DAY, 23);
        c.set(Calendar.MINUTE, 59);
        c.set(Calendar.SECOND, 59);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTime();
    }

    // =========================================================
    // MODIFICATION D'UN DÉFI EXISTANT
    // =========================================================

    private void loadForEdit() {
        ((TextView) findViewById(R.id.tvCreateTitle)).setText(R.string.create_challenge_edit_title);
        btnPublish.setText(R.string.action_save);
        db.collection("challenges").document(editingId).get().addOnSuccessListener(doc -> {
            if (!doc.exists()) { finish(); return; }
            etTitle.setText(doc.getString("title"));
            etDescription.setText(doc.getString("description"));
            etLocation.setText(doc.getString("location"));
            etRules.setText(doc.getString("rules"));
            String validation = doc.getString("validationMethod");
            if (validation != null) acValidation.setText(validation, false);
            Long target = doc.getLong("targetCount");
            Long points = doc.getLong("rewardPoints");
            if (target != null) etTarget.setText(String.valueOf(target));
            if (points != null) etPoints.setText(String.valueOf(points));
            Timestamp s = doc.getTimestamp("startDate");
            Timestamp e = doc.getTimestamp("endDate");
            if (s != null) startDate = s.toDate();
            if (e != null) endDate = e.toDate();
            renderPeriod();
            existingImageUrl = doc.getString("imageUrl");
            if (existingImageUrl != null && !existingImageUrl.isEmpty()) showCover(null, existingImageUrl);
        });
    }

    // =========================================================
    // PUBLICATION
    // =========================================================

    private boolean hasContent() {
        return !TextUtils.isEmpty(text(etTitle)) || !TextUtils.isEmpty(text(etDescription)) || pickedImage != null;
    }

    private static String text(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }

    private void publish() {
        if (publishing) return;
        tilTitle.setError(null);
        tilDescription.setError(null);
        tilPeriod.setError(null);
        tilTarget.setError(null);
        tilPoints.setError(null);

        String title = text(etTitle);
        String description = text(etDescription);
        int target = parseInt(text(etTarget));
        int points = parseInt(text(etPoints));

        boolean ok = true;
        if (title.length() < 3) { tilTitle.setError(getString(R.string.create_challenge_error_title)); ok = false; }
        if (description.length() < 10) { tilDescription.setError(getString(R.string.create_challenge_error_description)); ok = false; }
        if (endDate == null || startDate == null || endDate.before(startDate)) {
            tilPeriod.setError(getString(R.string.create_challenge_error_period)); ok = false;
        } else if (endDate.getTime() < System.currentTimeMillis()) {
            tilPeriod.setError(getString(R.string.create_challenge_error_past)); ok = false;
        }
        if (target < 1 || target > 100) { tilTarget.setError(getString(R.string.create_challenge_error_target)); ok = false; }
        if (points < 1 || points > 1000) { tilPoints.setError(getString(R.string.create_challenge_error_points)); ok = false; }
        if (!ok) return;

        setPublishing(true);
        if (pickedImage != null) {
            uploadImageThenSave();
        } else {
            save(existingImageUrl);
        }
    }

    private void uploadImageThenSave() {
        new Thread(() -> {
            File file;
            try {
                file = ImageUtils.compressImage(this, pickedImage, "challenge_" + System.currentTimeMillis() + ".jpg");
            } catch (Exception e) {
                runOnUiThread(() -> onError(e.getMessage()));
                return;
            }
            final File compressed = file;
            runOnUiThread(() -> MediaManager.get()
                    .upload(Uri.fromFile(compressed))
                    .unsigned("ecotrack_reports")
                    .option("folder", "ecotrack/challenges")
                    .callback(new UploadCallback() {
                        @Override public void onStart(String requestId) { }
                        @Override public void onProgress(String requestId, long bytes, long totalBytes) { }
                        @Override public void onSuccess(String requestId, Map resultData) {
                            Object url = resultData.get("secure_url");
                            runOnUiThread(() -> save(url != null ? url.toString() : null));
                        }
                        @Override public void onError(String requestId, ErrorInfo error) {
                            runOnUiThread(() -> CreateChallengeActivity.this.onError(error.getDescription()));
                        }
                        @Override public void onReschedule(String requestId, ErrorInfo error) { }
                    })
                    .dispatch());
        }).start();
    }

    private void save(String imageUrl) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) { onError(getString(R.string.session_expired)); return; }

        Map<String, Object> data = new HashMap<>();
        data.put("title", text(etTitle));
        data.put("description", text(etDescription));
        data.put("location", text(etLocation));
        data.put("rules", text(etRules).isEmpty() ? null : text(etRules));
        data.put("validationMethod", acValidation.getText().toString());
        data.put("targetCount", parseInt(text(etTarget)));
        data.put("rewardPoints", parseInt(text(etPoints)));
        data.put("startDate", new Timestamp(startDate));
        data.put("endDate", new Timestamp(endDate));
        data.put("imageUrl", imageUrl);
        data.put("icon", "challenge");
        data.put("updatedAt", FieldValue.serverTimestamp());

        if (editingId == null) {
            String name = user.getDisplayName();
            data.put("createdBy", user.getUid());
            data.put("createdByName", name == null || name.trim().isEmpty()
                    ? getString(R.string.moderator_default_name) : name);
            data.put("createdAt", FieldValue.serverTimestamp());
            db.collection("challenges").add(data)
                    .addOnSuccessListener(ref -> onSaved(R.string.create_challenge_published))
                    .addOnFailureListener(e -> onError(tn.isims.tp.ecotrack.utils.FirebaseErrors.message(this, e)));
        } else {
            db.collection("challenges").document(editingId).set(data, SetOptions.merge())
                    .addOnSuccessListener(v -> onSaved(R.string.create_challenge_updated))
                    .addOnFailureListener(e -> onError(tn.isims.tp.ecotrack.utils.FirebaseErrors.message(this, e)));
        }
    }

    private void onSaved(int message) {
        setPublishing(false);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        finish();
    }

    private void onError(String message) {
        setPublishing(false);
        Toast.makeText(this, getString(R.string.mod_update_failed, message), Toast.LENGTH_LONG).show();
    }

    private void setPublishing(boolean value) {
        publishing = value;
        btnPublish.setEnabled(!value);
        btnPublish.setText(value ? "" : getString(editingId == null
                ? R.string.create_challenge_publish : R.string.action_save));
        btnPublish.setIcon(value ? null : getDrawable(R.drawable.ic_send));
        progressPublish.setVisibility(value ? View.VISIBLE : View.GONE);
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return -1; }
    }
}
