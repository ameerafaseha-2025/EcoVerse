
package com.example.umecoverse;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

public class DailyChallengeActivity extends AppCompatActivity {

    private TextView tvChallengeName;
    private TextView tvChallengeDescription;
    private TextView tvChallengePoints;
    private TextView tvChallengeDate;

    private Button btnChoosePhoto;
    private Button btnSubmitChallenge;

    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_daily_challenge);

        tvChallengeName = findViewById(R.id.tvChallengeName);
        tvChallengeDescription =
                findViewById(R.id.tvChallengeDescription);
        tvChallengePoints = findViewById(R.id.tvChallengePoints);
        tvChallengeDate = findViewById(R.id.tvChallengeDate);

        btnChoosePhoto = findViewById(R.id.btnChoosePhoto);
        btnSubmitChallenge = findViewById(R.id.btnSubmitChallenge);

        db = FirebaseFirestore.getInstance();

        btnChoosePhoto.setEnabled(false);
        btnSubmitChallenge.setEnabled(false);

        loadDailyChallenge();
    }

    private void loadDailyChallenge() {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(this,
                    "Please login first",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Malaysia time zone
        TimeZone malaysiaTime =
                TimeZone.getTimeZone("Asia/Kuala_Lumpur");

        Calendar calendar = Calendar.getInstance(malaysiaTime);

        SimpleDateFormat dateFormat =
                new SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH);
        dateFormat.setTimeZone(malaysiaTime);

        String today = dateFormat.format(calendar.getTime());

        // One challenge per day, rotating through 20 challenges
        long dayNumber = Math.floorDiv(
                calendar.getTimeInMillis(), 86400000L
        );

        // Adjust for Malaysia local calendar day
        long localDayNumber = dayNumber +
                malaysiaTime.getOffset(
                        calendar.getTimeInMillis()
                ) / 86400000L;

        int challengeNumber =
                (int) Math.floorMod(localDayNumber, 20) + 1;

        String challengeId = String.format(
                Locale.US,
                "challenge_%02d",
                challengeNumber
        );

        tvChallengeDate.setText(
                "📅 " + today + " • New challenge every day!"
        );

        db.collection("challenges")
                .document(challengeId)
                .get()
                .addOnSuccessListener(document -> {

                    if (!document.exists()) {
                        tvChallengeName.setText(
                                "Challenge not found"
                        );
                        tvChallengeDescription.setText(
                                "Please check your Firestore challenges."
                        );
                        return;
                    }

                    String status = document.getString("status");

                    if (!"approved".equals(status)) {
                        tvChallengeName.setText(
                                "Challenge unavailable"
                        );
                        return;
                    }

                    String title = document.getString("title");
                    String description =
                            document.getString("description");

                    Long points = document.getLong("points");

                    tvChallengeName.setText(
                            title != null ? title : "Eco Challenge"
                    );

                    tvChallengeDescription.setText(
                            description != null
                                    ? description
                                    : "Complete today's challenge."
                    );

                    tvChallengePoints.setText(
                            "+" + (points != null ? points : 10)
                                    + " Eco Points"
                    );
                })
                .addOnFailureListener(e -> {
                    tvChallengeName.setText(
                            "Unable to load challenge"
                    );

                    tvChallengeDescription.setText(
                            "Please check your internet connection."
                    );

                    Toast.makeText(
                            this,
                            "Firebase error: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (db != null) {
            loadDailyChallenge();
        }
    }
}
