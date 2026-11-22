
package com.example.umecoverse;

import android.content.Intent;
import android.os.Bundle;
import java.time.LocalDate;
import java.time.ZoneId;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;


import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Locale;

public class HomeActivity extends AppCompatActivity {

    private TextView tvEcoPoints;
    private TextView tvStreak;
    private TextView tvStreakMessage;
    private TextView tvEcoScore;
    private TextView tvCarbonSaved;

    private ProgressBar progressStreak;
    private ProgressBar progressEcoScore;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private ListenerRegistration userListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
        BottomNavHelper.setup(this);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Connect TextViews
        tvEcoPoints = findViewById(R.id.tvEcoPoints);
        tvStreak = findViewById(R.id.tvStreak);
        tvStreakMessage = findViewById(R.id.tvStreakMessage);
        tvEcoScore = findViewById(R.id.tvEcoScore);
        tvCarbonSaved = findViewById(R.id.tvCarbonSaved);

        // Connect ProgressBars
        progressStreak = findViewById(R.id.progressStreak);
        progressEcoScore = findViewById(R.id.progressEcoScore);

        // Open Rewards when streak card is tapped
        findViewById(R.id.cardStreak).setOnClickListener(v ->
                startActivity(new Intent(this, RewardsActivity.class))
        );

        // Start Eco Scan
        findViewById(R.id.btnStartScan).setOnClickListener(v ->
                startActivity(new Intent(this, ScanActivity.class))
        );

        // College Battle
        findViewById(R.id.btnCollegeBattle).setOnClickListener(v ->
                startActivity(new Intent(this, CollegeBattleActivity.class))
        );

        // Knowledge Hub
        findViewById(R.id.btnKnowledge).setOnClickListener(v ->
                startActivity(new Intent(this, KnowledgeActivity.class))
        );
    }

    @Override
    protected void onStart() {
        super.onStart();
        loadUserData();
    }

    private void loadUserData() {

        if (auth.getCurrentUser() == null) {
            Toast.makeText(this,
                    "Please log in first.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (userListener != null) {
            userListener.remove();
            userListener = null;
        }

        String userId = auth.getCurrentUser().getUid();

        userListener = db.collection("users")
                .document(userId)
                .addSnapshotListener((document, error) -> {

                    if (error != null) {
                        Toast.makeText(this,
                                "Failed to sync: " + error.getMessage(),
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (document == null || !document.exists()) {
                        return;
                    }

                    // ECO POINTS
                    Long points = document.getLong("ecoPoints");
                    int ecoPoints = points != null
                            ? points.intValue() : 0;

                    tvEcoPoints.setText(ecoPoints + " EP");


                    // RECYCLING STREAK
                    Long streak = document.getLong("streak");
                    int currentStreak = streak != null
                            ? streak.intValue() : 0;

                    String lastScanDate =
                            document.getString("lastScanDate");

                    LocalDate today = LocalDate.now(
                            ZoneId.of("Asia/Kuala_Lumpur")
                    );

                    if (lastScanDate == null || lastScanDate.isEmpty()) {
                        currentStreak = 0;
                    } else {
                        try {
                            LocalDate lastScan = LocalDate.parse(lastScanDate);

                            if (lastScan.isBefore(today.minusDays(1))) {
                                currentStreak = 0;
                            }
                        } catch (Exception e) {
                            currentStreak = 0;
                        }
                    }

                    tvStreak.setText(currentStreak + " Days");

                    progressStreak.setProgress(
                            Math.min(currentStreak, 5)
                    );

                    if (currentStreak >= 5) {
                        tvStreakMessage.setText(
                                "1.5× EP milestone unlocked!"
                        );
                    } else {
                        int remainingDays = 5 - currentStreak;

                        tvStreakMessage.setText(
                                remainingDays +
                                        (remainingDays == 1
                                                ? " more day for 1.5× EP!"
                                                : " more days for 1.5× EP!")
                        );
                    }



                    // ECO SCORE
                    Long score = document.getLong("ecoScore");
                    int ecoScore = score != null
                            ? score.intValue() : 0;

                    tvEcoScore.setText(ecoScore + "/100");

                    progressEcoScore.setProgress(
                            Math.max(0, Math.min(ecoScore, 100))
                    );

                    // CARBON SAVED
                    Object carbonValue = document.get("carbonSaved");

                    double carbonSaved = 0;

                    if (carbonValue instanceof Number) {
                        carbonSaved =
                                ((Number) carbonValue).doubleValue();
                    }

                    tvCarbonSaved.setText(
                            String.format(
                                    Locale.getDefault(),
                                    "%.2f kg CO₂",
                                    carbonSaved
                            )
                    );
                });
    }

    @Override
    protected void onStop() {
        super.onStop();

        if (userListener != null) {
            userListener.remove();
            userListener = null;
        }
    }
}
