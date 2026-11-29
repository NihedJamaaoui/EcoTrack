package tn.isims.tp.ecotrack.models;

import com.google.firebase.Timestamp;

/** Événement d'audit ajouté dans reports/{id}/history. */
public class ReportHistory {
    public String action, oldStatus, newStatus, note, moderatorId, moderatorName;
    public Timestamp createdAt;
    public ReportHistory() {}
}
