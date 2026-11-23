
package com.example.umecoverse;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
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
                startActivity(
                        new Intent(
                                HomeActivity.this,
                                RewardsActivity.class
                        )
                )
        );

        // Start Eco Scan
        findViewById(R.id.btnStartScan).setOnClickListener(v ->
                startActivity(
                        new Intent(
                                HomeActivity.this,
                                ScanActivity.class
                        )
                )
        );

        // Start Daily Eco Challenge
        findViewById(R.id.btnDailyChallenge).setOnClickListener(v ->
                startActivity(
                        new Intent(
                                HomeActivity.this,
                                DailyChallengeActivity.class
                        )
                )
        );

        // College Battle
        findViewById(R.id.btnCollegeBattle).setOnClickListener(v ->
                startActivity(
                        new Intent(
                                HomeActivity.this,
                                CollegeBattleActivity.class
                        )
                )
        );

        // Knowledge Hub
        findViewById(R.id.btnKnowledge).setOnClickListener(v ->
                startActivity(
                        new Intent(
                                HomeActivity.this,
                                KnowledgeActivity.class
                        )
                )
        );
    }

    @Override
    protected void onStart() {
        super.onStart();
        loadUserData();
    }

    private void loadUserData() {

        FirebaseUser currentUser = auth.getCurrentUser();

        if (currentUser == null) {

            Toast.makeText(
                    this,
                    "Please log in first.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        // Remove previous listener to avoid duplicates
        if (userListener != null) {
            userListener.remove();
            userListener = null;
        }

        String userId = currentUser.getUid();

        // Listen to the SAME Firestore user document
        userListener = db.collection("users")
                .document(userId)
                .addSnapshotListener(this, (document, error) -> {

                    if (error != null) {

                        Toast.makeText(
                                HomeActivity.this,
                                "Failed to sync: " + error.getMessage(),
                                Toast.LENGTH_SHORT
                        ).show();

                        return;
                    }

                    if (document == null || !document.exists()) {
                        return;
                    }

                    // ECO POINTS
                    Long points = document.getLong("ecoPoints");

                    int ecoPoints = points != null
                            ? points.intValue()
                            : 0;

                    tvEcoPoints.setText(ecoPoints + " EP");

                    // STREAK - SAME VALUE AS PROFILE
                    Long streakValue = document.getLong("streak");

                    int currentStreak = streakValue != null
                            ? Math.max(0, streakValue.intValue())
                            : 0;

                    // Display streak from Firestore directly
                    tvStreak.setText(
                            currentStreak +
                                    (currentStreak == 1
                                            ? " Day"
                                            : " Days")
                    );

                    // Streak progress towards 5-day milestone
                    progressStreak.setMax(5);

                    progressStreak.setProgress(
                            Math.min(currentStreak, 5)
                    );

                    // Streak message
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
                            ? score.intValue()
                            : 0;

                    tvEcoScore.setText(
                            ecoScore + "/100"
                    );

                    progressEcoScore.setProgress(
                            Math.max(
                                    0,
                                    Math.min(ecoScore, 100)
                            )
                    );

                    // CARBON SAVED
                    Object carbonValue =
                            document.get("carbonSaved");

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

        if (userListener != null) {
            userListener.remove();
            userListener = null;
        }

        super.onStop();
    }
}
