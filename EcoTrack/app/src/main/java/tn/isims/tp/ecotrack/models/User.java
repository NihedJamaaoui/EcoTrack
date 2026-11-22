package tn.isims.tp.ecotrack.models;

public class User {
    public String uid;
    public String email;
    public String displayName;
    public String role;      // "resident" ou "moderator"
    public long points;
    public long monthlyActions;
    public long weeklyProgress;

    public User() {}

    public boolean isModerator() {
        return "moderator".equals(role);
    }
}