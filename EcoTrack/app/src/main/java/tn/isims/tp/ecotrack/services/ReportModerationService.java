package tn.isims.tp.ecotrack.services;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Règles métier de modération.
 *
 * Firestore (mêmes données lues par le résident et le modérateur) :
 *  reports/{id}
 *      status          : SOUMIS → EN_EXAMEN → EN_COURS → RESOLU   (ou REFUSE)
 *      unreadFeedback  : true tant que le déclarant n'a pas lu le dernier retour
 *      hasFeedback, lastFeedbackAt, updatedAt, lastModeratorId, lastModeratorName
 *  reports/{id}/feedback/{msg}   : retours PRIVÉS (lisibles par le déclarant et les modérateurs)
 *  reports/{id}/history/{event}  : journal d'audit (écriture « au mieux », non bloquante)
 *
 * Le texte des retours n'est plus copié dans le document du signalement :
 * les signalements sont visibles par toute la communauté, les retours restent privés.
 */
public class ReportModerationService {

    public interface Result { void onComplete(Exception error); }

    /** Points crédités au déclarant quand son signalement est résolu (une seule fois). */
    public static final int POINTS_FOR_RESOLVED_REPORT = 20;

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public static boolean isAllowedTransition(String from, String to) {
        if (from == null) from = "SOUMIS";
        if (from.equals(to)) return true;
        switch (from) {
            case "SOUMIS": return "EN_EXAMEN".equals(to) || "REFUSE".equals(to);
            case "EN_EXAMEN": return "EN_COURS".equals(to) || "RESOLU".equals(to) || "REFUSE".equals(to);
            case "EN_COURS": return "RESOLU".equals(to) || "EN_EXAMEN".equals(to);
            default: return false; // RESOLU et REFUSE sont définitifs
        }
    }

    /**
     * Change le statut. Si une note est fournie (ex. motif de refus), elle est envoyée
     * comme retour privé dans la MÊME écriture (tout réussit ou rien).
     */
    public void updateStatus(String reportId, String newStatus, String note,
                             String moderatorId, String moderatorName, Result result) {
        if (!Arrays.asList("EN_EXAMEN", "EN_COURS", "RESOLU", "REFUSE").contains(newStatus)) {
            result.onComplete(new IllegalArgumentException("Statut non autorisé"));
            return;
        }
        final String cleanNote = note == null ? "" : note.trim();
        final DocumentReference ref = db.collection("reports").document(reportId);

        ref.get().addOnSuccessListener(snap -> {
            if (!snap.exists()) {
                result.onComplete(new IllegalStateException("Signalement introuvable"));
                return;
            }
            String old = snap.getString("status");
            if (old == null || old.trim().isEmpty()) old = "SOUMIS";
            if (!isAllowedTransition(old, newStatus)) {
                result.onComplete(new IllegalStateException("Transition impossible : " + old + " → " + newStatus));
                return;
            }
            final String oldStatus = old;

            Map<String, Object> updates = new HashMap<>();
            updates.put("status", newStatus);
            updates.put("updatedAt", FieldValue.serverTimestamp());
            updates.put("lastModeratorId", moderatorId);
            updates.put("lastModeratorName", moderatorName);
            if ("RESOLU".equals(newStatus)) updates.put("resolvedAt", FieldValue.serverTimestamp());

            WriteBatch batch = db.batch();
            if (!cleanNote.isEmpty()) {
                updates.put("unreadFeedback", true);
                updates.put("hasFeedback", true);
                updates.put("lastFeedbackAt", FieldValue.serverTimestamp());
                batch.set(ref.collection("feedback").document(),
                        feedbackData(cleanNote, "REFUSE".equals(newStatus) ? "REFUSED" : "STATUS",
                                newStatus, moderatorId, moderatorName));
            }
            batch.update(ref, updates);

            batch.commit().addOnSuccessListener(v -> {
                result.onComplete(null);
                writeHistory(ref, "STATUS_CHANGED", oldStatus, newStatus, cleanNote, moderatorId, moderatorName);
                if ("RESOLU".equals(newStatus)) awardResolvedPoints(ref);
            }).addOnFailureListener(result::onComplete);
        }).addOnFailureListener(result::onComplete);
    }

    /**
     * Retour privé au déclarant SANS changer le statut.
     * @param type "NOTE" ou "CORRECTION" (signalement vague à préciser)
     */
    public void sendFeedback(String reportId, String message, String type,
                             String moderatorId, String moderatorName, Result result) {
        String clean = message == null ? "" : message.trim();
        if (clean.isEmpty()) {
            result.onComplete(new IllegalArgumentException("Message vide"));
            return;
        }
        DocumentReference ref = db.collection("reports").document(reportId);
        WriteBatch batch = db.batch();
        batch.set(ref.collection("feedback").document(),
                feedbackData(clean, type, null, moderatorId, moderatorName));

        Map<String, Object> updates = new HashMap<>();
        updates.put("unreadFeedback", true);
        updates.put("hasFeedback", true);
        updates.put("lastFeedbackAt", FieldValue.serverTimestamp());
        updates.put("updatedAt", FieldValue.serverTimestamp());
        if ("CORRECTION".equals(type)) {
            updates.put("correctionRequested", true);
            updates.put("editedByResident", false);
        }
        batch.update(ref, updates);

        batch.commit().addOnSuccessListener(v -> {
            result.onComplete(null);
            writeHistory(ref, "CORRECTION".equals(type) ? "CORRECTION_REQUESTED" : "FEEDBACK_SENT",
                    null, null, clean, moderatorId, moderatorName);
        }).addOnFailureListener(result::onComplete);
    }

    private Map<String, Object> feedbackData(String message, String type, String status,
                                             String moderatorId, String moderatorName) {
        Map<String, Object> m = new HashMap<>();
        m.put("message", message);
        m.put("type", type);
        if (status != null) m.put("status", status);
        m.put("moderatorId", moderatorId);
        m.put("moderatorName", moderatorName);
        m.put("createdAt", FieldValue.serverTimestamp());
        return m;
    }

    /** Journal d'audit : non bloquant (une règle manquante n'empêche pas la modération). */
    private void writeHistory(DocumentReference ref, String action, String oldStatus, String newStatus,
                              String note, String moderatorId, String moderatorName) {
        Map<String, Object> event = new HashMap<>();
        event.put("action", action);
        if (oldStatus != null) event.put("oldStatus", oldStatus);
        if (newStatus != null) event.put("newStatus", newStatus);
        event.put("note", note == null ? "" : note);
        event.put("moderatorId", moderatorId);
        event.put("moderatorName", moderatorName);
        event.put("createdAt", FieldValue.serverTimestamp());
        ref.collection("history").add(event);
    }

    /** Points au déclarant une seule fois (champ pointsAwarded). Non bloquant. */
    private void awardResolvedPoints(DocumentReference ref) {
        db.runTransaction(tx -> {
            DocumentSnapshot snap = tx.get(ref);
            if (Boolean.TRUE.equals(snap.getBoolean("pointsAwarded"))) return null;
            String userId = snap.getString("userId");
            if (userId == null) return null;
            tx.update(ref, "pointsAwarded", true);
            tx.update(db.collection("users").document(userId), "points",
                    FieldValue.increment(POINTS_FOR_RESOLVED_REPORT));
            return null;
        });
    }
}
