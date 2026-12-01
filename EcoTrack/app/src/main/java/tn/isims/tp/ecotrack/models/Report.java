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

    // Dernier retour privé du modérateur (visible uniquement par le déclarant)
    public String moderatorNote;
    // true quand le modérateur a envoyé un retour que le résident n'a pas encore lu
    public Boolean unreadFeedback;
    // true dès que le modérateur a envoyé au moins un retour
    public Boolean hasFeedback;
    /** true si l'auteur a modifié le signalement (après une demande de correction par ex.). */
    public Boolean editedByResident;
    public Boolean correctionRequested;

    // Firestore stocke un Timestamp → on le mappe directement
    public Timestamp createdAt;
    public Timestamp updatedAt;

    // Champ utilitaire NON stocké dans Firestore (calculé côté app)
    @Exclude
    public long createdAtMillis;

    public Report() {}

    @Exclude
    public boolean hasUnreadFeedback() {
        return Boolean.TRUE.equals(unreadFeedback);
    }

    /** Libellé en français (préférer StatusUtils.label(context, status) pour la traduction). */
    @Exclude
    public String getStatusLabel() {
        if (status == null) return "Soumis";
        switch (status) {
            case "EN_EXAMEN": return "En examen";
            case "EN_COURS": return "En cours";
            case "RESOLU": return "Résolu";
            case "REFUSE": return "Refusé";
            default: return "Soumis";
        }
    }
}
