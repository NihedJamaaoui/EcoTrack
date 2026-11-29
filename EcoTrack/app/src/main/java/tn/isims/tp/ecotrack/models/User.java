package tn.isims.tp.ecotrack.models;

public class User {
    public String uid;
    public String email;
    public String displayName;
    public String role;
    public String photoUrl;          // ← AJOUT (URL Cloudinary)
    public long points;
    public long monthlyActions;
    public long weeklyProgress;
    public java.util.List<String> badges;

    public User() {}

    public boolean isModerator() {
        return "moderator".equals(role);
    }
}