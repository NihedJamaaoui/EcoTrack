package tn.isims.tp.ecotrack.models;

import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.Timestamp;

public class Report {
    public String id;
    public String userId;
    public String category;
    public String description;
    public String photoUrl;
    public String status;
    public GeoPoint location;

    // Firestore stocke un Timestamp → on le mappe directement
    public Timestamp createdAt;

    // Champ utilitaire NON stocké dans Firestore (calculé côté app)
    @Exclude
    public long createdAtMillis;

    public Report() {}

    public String getStatusLabel() {
        if (status == null) return "Soumis";
        switch (status) {
            case "EN_EXAMEN": return "En examen";
            case "EN_COURS": return "En cours";
            case "RESOLU": return "Résolu";
            default: return "Soumis";
        }
    }
}