
package tn.isims.tp.ecotrack.repositories;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;

import tn.isims.tp.ecotrack.models.Report;

public class ReportRepository {

    public interface ReportsCallback {
        void onSuccess(List<Report> reports);
        void onError(Exception error);
    }

    public interface CountCallback {
        void onSuccess(int count);
        void onError(Exception error);
    }

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    // Récupérer tous les signalements
    public void getReports(String status, ReportsCallback callback) {

        // Le statut sera filtré localement dans l'Adapter.
        db.collection("reports")
                .get()
                .addOnSuccessListener(snapshot ->
                        callback.onSuccess(map(snapshot)))
                .addOnFailureListener(callback::onError);
    }

    // Écoute en temps réel
    public ListenerRegistration listenReports(
            String status,
            ReportsCallback callback) {

        // Le statut sera filtré localement.
        return db.collection("reports")
                .addSnapshotListener((snapshot, error) -> {

                    if (error != null) {
                        callback.onError(error);
                    } else if (snapshot != null) {
                        callback.onSuccess(map(snapshot));
                    }
                });
    }

    // Compter les signalements
    public void getCount(String status, CountCallback callback) {

        if (status == null
                || status.isEmpty()
                || "TOUS".equals(status)) {

            db.collection("reports")
                    .get()
                    .addOnSuccessListener(snapshot ->
                            callback.onSuccess(snapshot.size()))
                    .addOnFailureListener(callback::onError);

        } else {

            db.collection("reports")
                    .whereEqualTo("status", status)
                    .get()
                    .addOnSuccessListener(snapshot ->
                            callback.onSuccess(snapshot.size()))
                    .addOnFailureListener(callback::onError);
        }
    }

    // Récupérer un signalement
    public void getReport(
            String id,
            com.google.android.gms.tasks.OnSuccessListener<DocumentSnapshot> success,
            com.google.android.gms.tasks.OnFailureListener failure) {

        db.collection("reports")
                .document(id)
                .get()
                .addOnSuccessListener(success)
                .addOnFailureListener(failure);
    }

    public FirebaseFirestore db() {
        return db;
    }

    // Conversion Firestore -> Report
    private List<Report> map(QuerySnapshot snapshot) {

        List<Report> out = new ArrayList<>();

        for (DocumentSnapshot d : snapshot.getDocuments()) {

            Report r = d.toObject(Report.class);

            if (r == null) {
                continue;
            }

            r.id = d.getId();

            if (r.status == null || r.status.trim().isEmpty()) {
                r.status = "SOUMIS";
            }

            // Conversion correcte du Timestamp Firebase
            Timestamp timestamp = d.getTimestamp("createdAt");

            if (timestamp != null) {
                r.createdAtMillis = timestamp.toDate().getTime();
            } else {
                r.createdAtMillis = 0L;
            }

            out.add(r);
        }

        return out;
    }
}
