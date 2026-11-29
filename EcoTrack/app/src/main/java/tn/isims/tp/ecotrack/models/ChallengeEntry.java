package tn.isims.tp.ecotrack.models;

import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.ServerTimestamp;
import java.util.Date;

public class ChallengeEntry {
    public String id;
    public String userId;
    public String challengeId;
    public String challengeTitle;
    public int progress;           // nombre d'actions validées
    public int targetCount;        // copie du target du défi
    public boolean completed;
    public boolean pointsAwarded;  // ⚠️ garanti une seule fois
    public String proofUrl;        // dernière preuve uploadée
    @ServerTimestamp
    public Date joinedAt;
    @ServerTimestamp
    public Date lastActionAt;

    public ChallengeEntry() {}

    @Exclude
    public int percent() {
        if (targetCount <= 0) return 0;
        return Math.min(100, (int) ((progress * 100.0) / targetCount));
    }
}