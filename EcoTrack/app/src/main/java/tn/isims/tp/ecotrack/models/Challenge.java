package tn.isims.tp.ecotrack.models;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;

import java.util.Date;

/**
 * Défi communautaire.
 * Créé par un modérateur (CreateChallengeActivity) et affiché aux résidents.
 */
public class Challenge {
    public String id;
    public String title;
    public String description;
    public String rules;
    public String validationMethod;
    public int rewardPoints;
    public int targetCount;        // nombre d'actions attendues
    public String badgeId;         // badge accordé à la fin (optionnel)
    public String icon;            // ex: "recycle", "tree", "bike"

    // Ajouts : informations affichées aux résidents
    public String imageUrl;        // image de couverture (Cloudinary)
    public String location;        // lieu du défi (texte libre : quartier, parc, plage…)
    public Double latitude;        // position optionnelle
    public Double longitude;
    public String createdBy;       // uid du modérateur
    public String createdByName;
    public Timestamp createdAt;

    // Période du défi (null = pas de limite)
    public Date startDate;
    public Date endDate;

    public Challenge() {}

    @Exclude
    public boolean isActive() {
        long now = System.currentTimeMillis();
        if (startDate != null && startDate.getTime() > now) return false;
        if (endDate != null && endDate.getTime() < now) return false;
        return true;
    }

    @Exclude
    public boolean isUpcoming() {
        return startDate != null && startDate.getTime() > System.currentTimeMillis();
    }

    @Exclude
    public boolean isFinished() {
        return endDate != null && endDate.getTime() < System.currentTimeMillis();
    }
}
