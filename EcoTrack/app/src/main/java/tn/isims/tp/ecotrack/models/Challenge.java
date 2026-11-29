package tn.isims.tp.ecotrack.models;

import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.ServerTimestamp;
import java.util.Date;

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
    @ServerTimestamp
    public Date startDate;
    @ServerTimestamp
    public Date endDate;

    public Challenge() {}

    @Exclude
    public boolean isActive() {
        long now = System.currentTimeMillis();
        if (startDate != null && startDate.getTime() > now) return false;
        if (endDate != null && endDate.getTime() < now) return false;
        return true;
    }
}