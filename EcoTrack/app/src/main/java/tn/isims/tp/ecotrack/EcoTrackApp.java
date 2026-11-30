
package tn.isims.tp.ecotrack;

import android.app.Application;

import com.cloudinary.android.MediaManager;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;

import java.util.HashMap;
import java.util.Map;

public class EcoTrackApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();

        // =========================================
        // FIREBASE APP CHECK - DEBUG PROVIDER
        // =========================================
        FirebaseAppCheck firebaseAppCheck =
                FirebaseAppCheck.getInstance();

        firebaseAppCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
        );
        // =========================================
        // CLOUDINARY CONFIGURATION
        // =========================================

        Map<String, String> config = new HashMap<>();
        config.put("cloud_name", "nomvy5hp");
        config.put("secure", "true");

        MediaManager.init(this, config);
    }
}
