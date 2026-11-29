package tn.isims.tp.ecotrack.services;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** Règles métier de modération. Les changements sont enregistrés avec un événement d'historique. */
public class ReportModerationService {
    public interface Result { void onComplete(Exception error); }
    private final FirebaseFirestore db=FirebaseFirestore.getInstance();
    public static boolean isAllowedTransition(String from,String to) {
        if(from==null) from="SOUMIS";
        if(from.equals(to)) return true;
        switch(from) {
            case "SOUMIS": return "EN_EXAMEN".equals(to);
            case "EN_EXAMEN": return "EN_COURS".equals(to) || "RESOLU".equals(to);
            case "EN_COURS": return "RESOLU".equals(to) || "EN_EXAMEN".equals(to);
            case "RESOLU": return false;
            default: return false;
        }
    }
    public void updateStatus(String reportId,String newStatus,String note,String moderatorId,String moderatorName,Result result) {
        if(!Arrays.asList("EN_EXAMEN","EN_COURS","RESOLU").contains(newStatus)){result.onComplete(new IllegalArgumentException("Statut non autorisé"));return;}
        DocumentReference ref=db.collection("reports").document(reportId);
        db.runTransaction(tx -> {
            com.google.firebase.firestore.DocumentSnapshot snap=tx.get(ref);
            if(!snap.exists()) throw new IllegalStateException("Signalement introuvable");
            String old=snap.getString("status"); if(old==null)old="SOUMIS";
            if(!isAllowedTransition(old,newStatus)) throw new IllegalStateException("Transition impossible : "+old+" → "+newStatus);
            Map<String,Object> updates=new HashMap<>(); updates.put("status",newStatus); updates.put("updatedAt", FieldValue.serverTimestamp());
            if(note!=null) updates.put("moderatorNote",note.trim());
            tx.update(ref,updates);
            DocumentReference hist=ref.collection("history").document();
            Map<String,Object> event=new HashMap<>(); event.put("action","STATUS_CHANGED"); event.put("oldStatus",old); event.put("newStatus",newStatus);
            event.put("note",note==null?"":note.trim()); event.put("moderatorId",moderatorId); event.put("moderatorName",moderatorName);
            event.put("createdAt", FieldValue.serverTimestamp()); tx.set(hist,event);
            return null;
        }).addOnSuccessListener(v->result.onComplete(null)).addOnFailureListener(result::onComplete);
    }
    public void assign(String reportId,String agentName,String moderatorId,Result result) {
        Map<String,Object> data=new HashMap<>(); data.put("assignedTo",moderatorId); data.put("assignedToName",agentName); data.put("updatedAt", FieldValue.serverTimestamp());
        db.collection("reports").document(reportId).update(data).addOnSuccessListener(v->result.onComplete(null)).addOnFailureListener(result::onComplete);
    }
}
