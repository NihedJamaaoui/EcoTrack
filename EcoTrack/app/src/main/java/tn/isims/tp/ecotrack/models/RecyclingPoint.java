package tn.isims.tp.ecotrack.models;

import com.google.firebase.firestore.GeoPoint;
import java.util.List;

public class RecyclingPoint {
    public String id;
    public String name;
    public String address;
    public List<String> materials; // "papier", "plastique", "verre", "metal", "electronique"
    public String hours;
    public GeoPoint location;

    public RecyclingPoint() {}

    public boolean accepts(String material) {
        return materials != null && materials.contains(material);
    }
}