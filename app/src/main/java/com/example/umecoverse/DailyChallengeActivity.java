
package com.example.umecoverse;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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
    private TextView tvChallengeLock;

    private ImageView ivChallengePhoto;
    private Button btnChoosePhoto;
    private Button btnSubmitChallenge;

    private FirebaseFirestore db;

    private ActivityResultLauncher<String> imagePicker;

    private Uri selectedImageUri;
    private String challengeId;
    private int challengePoints = 10;
    private boolean submitting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_daily_challenge);

        BackButtonHelper.setup(this, findViewById(R.id.btnBack));

        tvChallengeName = findViewById(R.id.tvChallengeName);

        tvChallengeDescription =
                findViewById(R.id.tvChallengeDescription);

        tvChallengePoints =
                findViewById(R.id.tvChallengePoints);

        tvChallengeDate =
                findViewById(R.id.tvChallengeDate);
        tvChallengeLock = findViewById(R.id.tvChallengeLock);

        ivChallengePhoto = findViewById(R.id.ivChallengePhoto);

        btnChoosePhoto = findViewById(R.id.btnChoosePhoto);
        btnSubmitChallenge = findViewById(R.id.btnSubmitChallenge);

        db = FirebaseFirestore.getInstance();

        btnChoosePhoto.setEnabled(false);
        btnSubmitChallenge.setEnabled(false);

        // FR5.1: Check quiz completion before loading challenge
        checkQuizAccess();

        // Photo proof picker for the challenge submission
        imagePicker = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        selectedImageUri = uri;
                        ivChallengePhoto.setImageURI(uri);
                    }
                }
        );

        btnChoosePhoto.setOnClickListener(v ->
                imagePicker.launch("image/*")
        );

        btnSubmitChallenge.setOnClickListener(v -> submitChallenge());
    }

    // Check whether the user has passed the quiz
    private void checkQuizAccess() {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {

            Toast.makeText(
                    this,
                    "Please login first",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return;
        }

        String uid = FirebaseAuth.getInstance()
                .getCurrentUser()
                .getUid();

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (!document.exists()) {

                        showQuizRequired();
                        return;
                    }

                    Boolean quizPassed =
                            document.getBoolean("quizPassed");

                    if (Boolean.TRUE.equals(quizPassed)) {

                        // FR5.1: Quiz passed — remove the visual lock
                        tvChallengeLock.setVisibility(View.GONE);
                        loadDailyChallenge();

                        btnChoosePhoto.setEnabled(true);
                        btnSubmitChallenge.setEnabled(true);

                    } else {

                        showQuizRequired();
                    }
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("DAILY_CHALLENGE_ERROR",
                            "Submission failed", e);

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    Toast.makeText(
                            this,
                            "Unable to check quiz status: " +
                                    e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();

                    finish();
                });
    }

    private void showQuizRequired() {

        Toast.makeText(
                this,
                "Please pass the Eco Quiz before accessing Daily Challenges.",
                Toast.LENGTH_LONG
        ).show();

        finish();
    }

    private void loadDailyChallenge() {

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

        long localDayNumber = dayNumber +
                malaysiaTime.getOffset(
                        calendar.getTimeInMillis()
                ) / 86400000L;

        int challengeNumber =
                (int) Math.floorMod(localDayNumber, 20) + 1;

        String challengeDocId = String.format(
                Locale.US,
                "challenge_%02d",
                challengeNumber
        );

        tvChallengeDate.setText(
                "📅 " + today + " • New challenge every day!"
        );

        db.collection("challenges")
                .document(challengeDocId)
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

                        tvChallengeDescription.setText(
                                "This challenge is not approved yet."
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

                    final String loadedChallengeId = document.getId();

                    challengeId = loadedChallengeId;

                    if (points != null && points > 0) {
                        challengePoints = points.intValue();
                    }

                    // Already completed today? Mark it so the user
                    // cannot submit twice.
                    checkAlreadyCompleted(today(), loadedChallengeId);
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

    private String today() {

        TimeZone malaysiaTime =
                TimeZone.getTimeZone("Asia/Kuala_Lumpur");

        SimpleDateFormat dateFormat =
                new SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH);

        dateFormat.setTimeZone(malaysiaTime);

        return dateFormat.format(
                Calendar.getInstance(malaysiaTime).getTime()
        );
    }

    // Same deterministic submission id as the reward transaction:
    // uid + date, so one completion per user per day.
    private String submissionId() {

        String uid = FirebaseAuth.getInstance()
                .getCurrentUser()
                .getUid();

        return uid + "_" + today();
    }

    private void checkAlreadyCompleted(String today,
                                       String loadedChallengeId) {

        String uid = FirebaseAuth.getInstance()
                .getCurrentUser()
                .getUid();

        db.collection("challenge_submissions")
                .document(uid + "_" + today)
                .get()
                .addOnSuccessListener(document -> {

                    if (!isFinishing() && !isDestroyed()
                            && document.exists()
                            && loadedChallengeId.equals(
                                    document.getString("challengeId"))) {

                        btnSubmitChallenge.setEnabled(false);
                        btnSubmitChallenge.setText(
                                "✅ Completed Today"
                        );
                    }
                });
    }

    private void submitChallenge() {

        if (submitting) {
            return;
        }

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {

            Toast.makeText(
                    this,
                    "Please login first",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (challengeId == null) {

            Toast.makeText(
                    this,
                    "Challenge not loaded yet. Please wait.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (selectedImageUri == null) {

            Toast.makeText(
                    this,
                    "Please attach a photo as proof first.",
                    Toast.LENGTH_LONG
            ).show();

            return;
        }

        submitting = true;
        btnSubmitChallenge.setEnabled(false);
        btnSubmitChallenge.setText("Submitting...");

        String imageHash =
                ImageHashUtil.computeHash(this, selectedImageUri);

        if (imageHash == null) {

            submitting = false;
            btnSubmitChallenge.setEnabled(true);
            btnSubmitChallenge.setText("Submit Challenge");

            Toast.makeText(
                    this,
                    "Could not read the photo. Please choose it again.",
                    Toast.LENGTH_LONG
            ).show();

            return;
        }

        EcoRewardManager rewardManager = new EcoRewardManager(
                FirebaseAuth.getInstance().getCurrentUser().getUid()
        );

        rewardManager.awardDailyChallenge(
                challengeId,
                submissionId(),
                challengePoints,
                imageHash
        )
        .addOnSuccessListener(result -> {

            if (isFinishing() || isDestroyed()) {
                return;
            }

            submitting = false;
            btnSubmitChallenge.setText("✅ Completed Today");

            Toast.makeText(
                    this,
                    "🎉 Challenge complete! +"
                            + result.pointsEarned
                            + " Eco Points (Total: "
                            + result.totalPoints + ")",
                    Toast.LENGTH_LONG
            ).show();
        })
        .addOnFailureListener(e -> {

            if (isFinishing() || isDestroyed()) {
                return;
            }

            submitting = false;
            btnSubmitChallenge.setEnabled(true);
            btnSubmitChallenge.setText("Submit Challenge");

            if (e.getMessage() != null
                    && e.getMessage().contains(
                            "ALREADY_COMPLETED_TODAY")) {

                btnSubmitChallenge.setEnabled(false);
                btnSubmitChallenge.setText("✅ Completed Today");

                Toast.makeText(
                        this,
                        "You already completed today's challenge.",
                        Toast.LENGTH_LONG
                ).show();

            } else {

                Toast.makeText(
                        this,
                        "Submission failed: " + e.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }
}
