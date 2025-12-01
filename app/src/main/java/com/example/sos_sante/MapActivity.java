package com.example.sos_sante;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

public class MapActivity extends AppCompatActivity {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;

    private MapView mapView;
    private ImageView backButton;
    private ImageView homeIconMap;
    private TextView mapTitleTextView;
    private ProgressBar loadingProgressBar;

    private MyLocationNewOverlay myLocationOverlay;
    private FusedLocationProviderClient fusedLocationClient;
    private FirebaseFirestore db;
    private String locationType;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Configurer OSMDroid
        Configuration.getInstance().load(this, PreferenceManager.getDefaultSharedPreferences(this));
        Configuration.getInstance().setUserAgentValue(getPackageName());

        setContentView(R.layout.activity_map);

        // Initialiser Firestore
        db = FirebaseFirestore.getInstance();

        // Récupérer le type de localisation
        locationType = getIntent().getStringExtra("LOCATION_TYPE");

        // Initialiser les vues
        initializeViews();

        // Initialiser la carte
        setupMap();

        // Configurer les listeners
        setupListeners();

        // Initialiser le client de localisation
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        // Vérifier et demander les permissions
        checkLocationPermission();
    }

    private void initializeViews() {
        mapView = findViewById(R.id.mapView);
        backButton = findViewById(R.id.backButton);
        homeIconMap = findViewById(R.id.homeIconMap);
        mapTitleTextView = findViewById(R.id.mapTitleTextView);
        loadingProgressBar = findViewById(R.id.loadingProgressBar);

        // Mettre à jour le titre selon le type
        updateTitle();
    }

    private void updateTitle() {
        String title = "";
        switch (locationType) {
            case "hospital":
                title = "hopital";
                break;
            case "pharmacy":
                title = "pharmacie";
                break;
            case "health_center":
                title = "centre de santé";
                break;
            default:
                title = getString(R.string.map_title);
        }
        mapTitleTextView.setText(title);
    }

    private void setupMap() {
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(13.0);

        // Position par défaut (Tunis, Tunisie)
        GeoPoint startPoint = new GeoPoint(36.8065, 10.1815);
        mapView.getController().setCenter(startPoint);
    }

    private void setupListeners() {
        backButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        homeIconMap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Retour au menu
                Intent intent = new Intent(MapActivity.this, MenuActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent);
            }
        });
    }

    private void checkLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            // Permission non accordée, la demander
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
        } else {
            // Permission déjà accordée
            enableMyLocation();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission accordée
                enableMyLocation();
            } else {
                // Permission refusée
                Toast.makeText(this, getString(R.string.location_permission_required),
                        Toast.LENGTH_LONG).show();
                // Charger quand même les données
                loadLocationsFromFirestore();
            }
        }
    }

    private void enableMyLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {

            // Ajouter l'overlay de localisation
            myLocationOverlay = new MyLocationNewOverlay(new GpsMyLocationProvider(this), mapView);
            myLocationOverlay.enableMyLocation();
            mapView.getOverlays().add(myLocationOverlay);

            // Obtenir la position actuelle
            getCurrentLocation();
        }
    }

    private void getCurrentLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        loadingProgressBar.setVisibility(View.VISIBLE);

        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(this, new OnSuccessListener<Location>() {
                    @Override
                    public void onSuccess(Location location) {
                        loadingProgressBar.setVisibility(View.GONE);

                        if (location != null) {
                            // Centrer la carte sur la position actuelle
                            GeoPoint currentPosition = new GeoPoint(location.getLatitude(),
                                    location.getLongitude());
                            mapView.getController().setCenter(currentPosition);
                            mapView.getController().setZoom(13.0);
                        }

                        // Charger les données de Firestore
                        loadLocationsFromFirestore();
                    }
                });
    }

    private void loadLocationsFromFirestore() {
        loadingProgressBar.setVisibility(View.VISIBLE);

        // Déterminer quelle collection charger
        String collectionName = "";
        switch (locationType) {
            case "hospital":
                collectionName = "hospitals";
                break;
            case "pharmacy":
                collectionName = "pharmacies";
                break;
            case "health_center":
                collectionName = "health_centers";
                break;
        }

        // Lire les données depuis Firestore
        db.collection(collectionName)
                .get()
                .addOnCompleteListener(task -> {
                    loadingProgressBar.setVisibility(View.GONE);

                    if (task.isSuccessful()) {
                        int count = 0;
                        for (QueryDocumentSnapshot document : task.getResult()) {
                            // Récupérer les données
                            String name = document.getString("name");
                            Double latitude = document.getDouble("latitude");
                            Double longitude = document.getDouble("longitude");
                            String address = document.getString("address");
                            String phone = document.getString("phone");

                            // Vérifier que les données sont valides
                            if (latitude != null && longitude != null && name != null) {
                                GeoPoint position = new GeoPoint(latitude, longitude);

                                // Créer la description
                                String description = "";
                                if (address != null) description += address + "\n";
                                if (phone != null) description += "Tel: " + phone;

                                // Ajouter le marqueur
                                addMarker(position, name, description);
                                count++;
                            }
                        }

                        Toast.makeText(MapActivity.this,
                                count + " emplacements trouvés",
                                Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(MapActivity.this,
                                "Erreur de chargement: " + task.getException().getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void addMarker(GeoPoint position, String title, String description) {
        Marker marker = new Marker(mapView);
        marker.setPosition(position);
        marker.setTitle(title);
        marker.setSnippet(description);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);

        // Définir la couleur selon le type
        // Note: OSMDroid utilise des icônes par défaut, on peut les personnaliser plus tard

        mapView.getOverlays().add(marker);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) {
            mapView.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mapView != null) {
            mapView.onPause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mapView != null) {
            mapView.onDetach();
        }
    }
}