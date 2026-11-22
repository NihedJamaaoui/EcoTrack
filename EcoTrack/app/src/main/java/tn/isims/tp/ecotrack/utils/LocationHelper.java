package tn.isims.tp.ecotrack.utils;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Looper;

import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

public class LocationHelper {

    public interface Callback {
        void onLocation(double lat, double lng);
        void onError(String message);
    }

    private final FusedLocationProviderClient client;

    public LocationHelper(Context ctx) {
        client = LocationServices.getFusedLocationProviderClient(ctx);
    }

    public boolean hasPermission(Context ctx) {
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    public void getCurrentLocation(Callback cb) {
        LocationRequest req = new LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY, 5000).build();

        LocationCallback callback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult result) {
                Location loc = result.getLastLocation();
                if (loc != null) {
                    cb.onLocation(loc.getLatitude(), loc.getLongitude());
                } else {
                    cb.onError("Position introuvable");
                }
                client.removeLocationUpdates(this);
            }
        };

        client.requestLocationUpdates(req, callback, Looper.getMainLooper());

        // Timeout de secours (8s) — retourne la dernière position connue
        client.getLastLocation().addOnSuccessListener(loc -> {
            if (loc != null) {
                cb.onLocation(loc.getLatitude(), loc.getLongitude());
            }
        });
    }
}