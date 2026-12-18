
package com.example.umecoverse;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ProfileActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private ListenerRegistration profileListener;

    private TextView tvProfileName;
    private TextView tvProfileEmail;
    private TextView tvProfileLevel;
    private TextView tvProfilePoints;
    private TextView tvProfileStreak;
    private TextView tvPersonalCarbon;
    private TextView tvCarbonGoal;
    private TextView tvCarbonPercentage;
    private TextView tvProfileBadges;
    private TextView tvProfileCollege;
    private TextView tvProfileCollegeRank;

    private ProgressBar progressCarbonGoal;

    private Spinner spinnerCollege;
    private Button btnSaveCollege;

    private String userId;
    private String userName = "UM Student";

    private final List<String> collegeList = Arrays.asList(
            "Select Your College",
            "KK1",
            "KK2",
            "KK3",
            "KK4",
            "KK5",
            "KK6",
            "KK7",
            "KK8",
            "KK9",
            "KK10",
            "KK11",
            "KK12",
            "KK13"
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_profile);

        BackButtonHelper.setup(this, findViewById(R.id.btnBack));
        BottomNavHelper.setup(this);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Connect XML components
        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        tvProfileLevel = findViewById(R.id.tvProfileLevel);
        tvProfilePoints = findViewById(R.id.tvProfilePoints);
        tvProfileStreak = findViewById(R.id.tvProfileStreak);

        tvPersonalCarbon = findViewById(R.id.tvPersonalCarbon);
        tvCarbonGoal = findViewById(R.id.tvCarbonGoal);
        tvCarbonPercentage = findViewById(R.id.tvCarbonPercentage);

        tvProfileBadges = findViewById(R.id.tvProfileBadges);
        tvProfileCollege = findViewById(R.id.tvProfileCollege);
        tvProfileCollegeRank =
                findViewById(R.id.tvProfileCollegeRank);

        progressCarbonGoal =
                findViewById(R.id.progressCarbonGoal);

        spinnerCollege = findViewById(R.id.spinnerCollege);
        btnSaveCollege = findViewById(R.id.btnSaveCollege);

        Button btnLogout = findViewById(R.id.btnLogout);
        btnLogout.setOnClickListener(v -> confirmLogout());

        setupCollegeSpinner();

        btnSaveCollege.setOnClickListener(
                v -> saveCollege()
        );

        loadUserProfile();
    }

    // Setup residential college dropdown
    private void setupCollegeSpinner() {

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        collegeList
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerCollege.setAdapter(adapter);
    }

    // Real-time profile sync with Firestore
    private void loadUserProfile() {

        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) {

            Toast.makeText(
                    this,
                    "Please login first",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return;
        }

        userId = user.getUid();

        profileListener = db.collection("users")
                .document(userId)
                .addSnapshotListener(this, (document, error) -> {

                    if (error != null) {

                        Toast.makeText(
                                ProfileActivity.this,
                                "Failed to sync profile: "
                                        + error.getMessage(),
                                Toast.LENGTH_SHORT
                        ).show();

                        return;
                    }

                    if (document == null || !document.exists()) {
                        return;
                    }

                    displayUserProfile(document);

                    String savedCollege =
                            document.getString("college");

                    setSelectedCollege(savedCollege);
                });
    }

    // Display Firestore profile information
    private void displayUserProfile(DocumentSnapshot document) {

        String email = document.getString("email");

        userName = getStringValue(
                document,
                "name",
                "UM Student"
        );

        tvProfileName.setText(userName);

        tvProfileEmail.setText(
                email != null
                        ? email
                        : "No email available"
        );

        // User level
        tvProfileLevel.setText(
                "🌱 " + getStringValue(
                        document,
                        "level",
                        "Beginner"
                )
        );

        // Eco Points
        long points = getLongValue(
                document,
                "ecoPoints",
                0
        );

        tvProfilePoints.setText(
                points + " EP"
        );

        // STREAK - Shared Firestore field
        long streak = getLongValue(
                document,
                "streak",
                0
        );

        tvProfileStreak.setText(
                "🔥 " + streak + (streak == 1 ? " Day" : " Days")
        );

        // Personal Carbon Dashboard
        double carbonSaved = getDoubleValue(
                document,
                "carbonSaved",
                0
        );

        tvPersonalCarbon.setText(
                String.format(
                        Locale.US,
                        "%.1f kg CO₂",
                        carbonSaved
                )
        );

        // Carbon goal
        double carbonGoal = getDoubleValue(
                document,
                "carbonGoal",
                20
        );

        tvCarbonGoal.setText(
                String.format(
                        Locale.US,
                        "Monthly Goal: %.1f kg CO₂",
                        carbonGoal
                )
        );

        int percentage = carbonGoal > 0
                ? (int) Math.min(
                (carbonSaved / carbonGoal) * 100,
                100
        )
                : 0;

        progressCarbonGoal.setProgress(percentage);

        tvCarbonPercentage.setText(
                percentage + "% of monthly goal"
        );

        // Badges (stored as an array of badge names)
        List<String> badges = new ArrayList<>();
        Object badgesValue = document.get("badges");
        if (badgesValue instanceof List<?>) {
            for (Object item : (List<?>) badgesValue) {
                if (item instanceof String) {
                    badges.add((String) item);
                }
            }
        }

        tvProfileBadges.setText(
                badges.isEmpty()
                        ? "No achievements yet"
                        : String.join(", ", badges)
        );

        // Residential College
        String college = document.getString("college");

        tvProfileCollege.setText(
                college != null && !college.trim().isEmpty()
                        ? college
                        : "Not set"
        );

        // College ranking
        tvProfileCollegeRank.setText(
                "College ranking: " +
                        getStringValue(
                                document,
                                "collegeRank",
                                "Not available"
                        )
        );
    }

    // Set selected residential college
    private void setSelectedCollege(String savedCollege) {

        if (savedCollege == null ||
                savedCollege.trim().isEmpty()) {

            spinnerCollege.setSelection(0);
            return;
        }

        int position = collegeList.indexOf(savedCollege);

        if (position >= 0) {
            spinnerCollege.setSelection(position);
        } else {
            spinnerCollege.setSelection(0);
        }
    }

    // Save residential college to Firestore
    private void saveCollege() {

        if (userId == null) {

            Toast.makeText(
                    this,
                    "User not logged in",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        String selectedCollege =
                spinnerCollege.getSelectedItem().toString();

        if (selectedCollege.equals("Select Your College")) {

            Toast.makeText(
                    this,
                    "Please select your residential college",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        btnSaveCollege.setEnabled(false);

        db.collection("users")
                .document(userId)
                .update("college", selectedCollege)
                .addOnSuccessListener(unused -> {

                    tvProfileCollege.setText(selectedCollege);

                    // Preserve existing leaderboard update
                    Map<String, Object> leaderboardData =
                            new HashMap<>();

                    leaderboardData.put("name", userName);
                    leaderboardData.put(
                            "college",
                            selectedCollege
                    );

                    db.collection("users")
                            .document(userId)
                            .get()
                            .addOnSuccessListener(document -> {

                                long points = getLongValue(
                                        document,
                                        "ecoPoints",
                                        0
                                );

                                leaderboardData.put(
                                        "ecoPoints",
                                        points
                                );

                                leaderboardData.put(
                                        "carbonSaved",
                                        getDoubleValue(
                                                document,
                                                "carbonSaved",
                                                0
                                        )
                                );

                                db.collection("leaderboard")
                                        .document(userId)
                                        .set(leaderboardData)
                                        .addOnSuccessListener(result -> {

                                            btnSaveCollege.setEnabled(true);

                                            Toast.makeText(
                                                    ProfileActivity.this,
                                                    "College saved successfully!",
                                                    Toast.LENGTH_SHORT
                                            ).show();
                                        })
                                        .addOnFailureListener(e -> {

                                            btnSaveCollege.setEnabled(true);

                                            Toast.makeText(
                                                    ProfileActivity.this,
                                                    "College saved, but leaderboard update failed: "
                                                            + e.getMessage(),
                                                    Toast.LENGTH_LONG
                                            ).show();
                                        });
                            })
                            .addOnFailureListener(e -> {

                                btnSaveCollege.setEnabled(true);

                                Toast.makeText(
                                        ProfileActivity.this,
                                        "Could not refresh points: "
                                                + e.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();
                            });
                })
                .addOnFailureListener(e -> {

                    btnSaveCollege.setEnabled(true);

                    Toast.makeText(
                            ProfileActivity.this,
                            "Failed to save college: "
                                    + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    // Safe String value
    private String getStringValue(
            DocumentSnapshot document,
            String field,
            String defaultValue
    ) {

        String value = document.getString(field);

        return value != null
                ? value
                : defaultValue;
    }

    // Safe Long value
    private long getLongValue(
            DocumentSnapshot document,
            String field,
            long defaultValue
    ) {

        Long value = document.getLong(field);

        return value != null
                ? value
                : defaultValue;
    }

    // Safe Double value
    private double getDoubleValue(
            DocumentSnapshot document,
            String field,
            double defaultValue
    ) {

        Object value = document.get(field);

        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }

        return defaultValue;
    }

    private void confirmLogout() {

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Log Out")
                .setMessage("Are you sure you want to log out?")
                .setPositiveButton("Log Out", (dialog, which) -> {

                    if (profileListener != null) {
                        profileListener.remove();
                        profileListener = null;
                    }

                    mAuth.signOut();

                    Intent intent =
                            new Intent(this, MainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Cancel",
                        (dialog, which) -> dialog.dismiss())
                .show();
    }

    @Override
    protected void onDestroy() {

        if (profileListener != null) {
            profileListener.remove();
            profileListener = null;
        }

        super.onDestroy();
    }
}
