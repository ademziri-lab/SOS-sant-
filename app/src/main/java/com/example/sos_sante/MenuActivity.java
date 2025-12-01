package com.example.sos_sante;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;

public class MenuActivity extends AppCompatActivity {

    private static final int CALL_PERMISSION_REQUEST_CODE = 2;

    private ImageView homeIcon;
    private Button hospitalButton;
    private Button pharmacyButton;
    private Button healthCenterButton;
    private Button sosButton;

    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_menu);

        // Initialiser Firebase Auth
        mAuth = FirebaseAuth.getInstance();

        // Initialiser les vues
        initializeViews();

        // Configurer les listeners
        setupListeners();
    }

    private void initializeViews() {
        homeIcon = findViewById(R.id.homeIcon);
        hospitalButton = findViewById(R.id.hospitalButton);
        pharmacyButton = findViewById(R.id.pharmacyButton);
        healthCenterButton = findViewById(R.id.healthCenterButton);
        sosButton = findViewById(R.id.sosButton);
    }

    private void setupListeners() {
        homeIcon.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Retour à l'accueil (déconnexion)
                logout();
            }
        });

        hospitalButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openMap("hospital");
            }
        });

        pharmacyButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openMap("pharmacy");
            }
        });

        healthCenterButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openMap("health_center");
            }
        });

        sosButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleSOSButton();
            }
        });
    }

    private void openMap(String locationType) {
        Intent intent = new Intent(MenuActivity.this, MapActivity.class);
        intent.putExtra("LOCATION_TYPE", locationType);
        startActivity(intent);
    }

    private void handleSOSButton() {
        // Afficher un dialogue avec les numéros d'urgence
        showEmergencyNumbersDialog();
    }

    private void showEmergencyNumbersDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("🚨 Numéros d'Urgence");

        String[] emergencyOptions = {
                "190 - Police Secours",
                "197 - Protection Civile",
                "198 - SAMU (Urgences médicales)"
        };

        builder.setItems(emergencyOptions, (dialog, which) -> {
            String phoneNumber = "";
            switch (which) {
                case 0:
                    phoneNumber = "190";
                    break;
                case 1:
                    phoneNumber = "197";
                    break;
                case 2:
                    phoneNumber = "198";
                    break;
            }
            confirmAndCall(phoneNumber);
        });

        builder.setNegativeButton("Annuler", null);
        builder.show();
    }

    private void confirmAndCall(String phoneNumber) {
        AlertDialog.Builder confirmBuilder = new AlertDialog.Builder(this);
        confirmBuilder.setTitle("⚠️ Confirmation");
        confirmBuilder.setMessage("Voulez-vous appeler le " + phoneNumber + " ?");

        confirmBuilder.setPositiveButton("Appeler", (dialog, which) -> {
            makePhoneCall(phoneNumber);
        });

        confirmBuilder.setNegativeButton("Annuler", null);
        confirmBuilder.show();
    }

    private void makePhoneCall(String phoneNumber) {
        // Vérifier la permission d'appel
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE)
                != PackageManager.PERMISSION_GRANTED) {
            // Demander la permission
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CALL_PHONE},
                    CALL_PERMISSION_REQUEST_CODE);
            // Sauvegarder le numéro pour l'appeler après l'autorisation
            getSharedPreferences("temp", MODE_PRIVATE)
                    .edit()
                    .putString("pending_call", phoneNumber)
                    .apply();
        } else {
            // Permission déjà accordée, appeler directement
            callNow(phoneNumber);
        }
    }

    private void callNow(String phoneNumber) {
        Intent callIntent = new Intent(Intent.ACTION_CALL);
        callIntent.setData(Uri.parse("tel:" + phoneNumber));

        try {
            startActivity(callIntent);
        } catch (SecurityException e) {
            Toast.makeText(this, "Permission d'appel refusée", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == CALL_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission accordée, récupérer le numéro en attente
                String pendingNumber = getSharedPreferences("temp", MODE_PRIVATE)
                        .getString("pending_call", "");

                if (!pendingNumber.isEmpty()) {
                    callNow(pendingNumber);
                    // Nettoyer
                    getSharedPreferences("temp", MODE_PRIVATE)
                            .edit()
                            .remove("pending_call")
                            .apply();
                }
            } else {
                Toast.makeText(this, "Permission d'appel refusée", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void logout() {
        mAuth.signOut();
        Intent intent = new Intent(MenuActivity.this, MainActivity.class);
        startActivity(intent);
        finish();
    }

    @Override
    public void onBackPressed() {
        // Désactiver le bouton retour pour empêcher de revenir au login
        moveTaskToBack(true);
    }
}