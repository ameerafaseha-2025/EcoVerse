
package com.example.umecoverse;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.HashMap;
import java.util.Map;

public class RewardsActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private TextView tvRewardPoints;
    private TextView tvRewardStreak;
    private TextView tvStreakMultiplier;
    private TextView[] streakDays;

    private Button btnRedeemCafe;
    private Button btnRedeemFoodcourt;
    private Button btnJoinSprint;

    private ListenerRegistration userListener;

    private String userId;
    private boolean isRedeeming = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_rewards);
        BottomNavHelper.setup(this);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        if (auth.getCurrentUser() == null) {
            Toast.makeText(
                    this,
                    "Please log in first",
                    Toast.LENGTH_SHORT
            ).show();
            finish();
            return;
        }

        userId = auth.getCurrentUser().getUid();

        // Connect TextViews
        tvRewardPoints = findViewById(R.id.tvRewardPoints);
        tvRewardStreak = findViewById(R.id.tvRewardStreak);
        tvStreakMultiplier = findViewById(R.id.tvStreakMultiplier);

        // Connect 5-day streak boxes
        streakDays = new TextView[]{
                findViewById(R.id.tvStreakDay1),
                findViewById(R.id.tvStreakDay2),
                findViewById(R.id.tvStreakDay3),
                findViewById(R.id.tvStreakDay4),
                findViewById(R.id.tvStreakDay5)
        };

        // Connect Buttons
        btnRedeemCafe = findViewById(R.id.btnRedeemCafe);
        btnRedeemFoodcourt =
                findViewById(R.id.btnRedeemFoodcourt);
        btnJoinSprint = findViewById(R.id.btnJoinSprint);

        // Redeem Cafe Voucher
        btnRedeemCafe.setOnClickListener(v ->
                showRedeemDialog(
                        "RM5 Cafe Voucher",
                        500
                )
        );

        // Redeem Foodcourt Voucher
        btnRedeemFoodcourt.setOnClickListener(v ->
                showRedeemDialog(
                        "RM10 Foodcourt Voucher",
                        1000
                )
        );

        // Eco-Sprint
        btnJoinSprint.setOnClickListener(v -> {

            new AlertDialog.Builder(this)
                    .setTitle("Eco-Sprint")
                    .setMessage(
                            "Join the Plastic-Free Campus Sprint?\n\n" +
                                    "Complete 5 recycling actions to earn a badge."
                    )
                    .setPositiveButton(
                            "Join",
                            (dialog, which) ->
                                    Toast.makeText(
                                            this,
                                            "Eco-Sprint feature will be connected next!",
                                            Toast.LENGTH_SHORT
                                    ).show()
                    )
                    .setNegativeButton("Cancel", null)
                    .show();
        });
    }

    // LOAD ECO POINTS AND STREAK FROM FIRESTORE
    private void loadUserRewards() {

        if (userListener != null) {
            userListener.remove();
            userListener = null;
        }

        DocumentReference userRef =
                db.collection("users").document(userId);

        userListener = userRef.addSnapshotListener(
                this,
                (document, error) -> {

                    if (error != null) {
                        Toast.makeText(
                                RewardsActivity.this,
                                "Unable to sync rewards.",
                                Toast.LENGTH_SHORT
                        ).show();
                        return;
                    }

                    if (document == null || !document.exists()) {
                        return;
                    }

                    // ECO POINTS
                    Long points = document.getLong("ecoPoints");

                    long currentPoints = points != null
                            ? points
                            : 0;

                    tvRewardPoints.setText(
                            currentPoints + " EP"
                    );

                    // STREAK - SAME FIRESTORE FIELD AS HOME & PROFILE
                    Long streakValue = document.getLong("streak");

                    int currentStreak = streakValue != null
                            ? Math.max(0, streakValue.intValue())
                            : 0;

                    updateStreakUI(currentStreak);
                }
        );
    }

    // UPDATE STREAK UI ONLY
    // DOES NOT MODIFY FIRESTORE DATA
    private void updateStreakUI(int streak) {

        int safeStreak = Math.max(0, streak);

        // Display actual streak
        tvRewardStreak.setText(
                "🔥 " + safeStreak +
                        (safeStreak == 1 ? " Day" : " Days")
        );

        // Display multiplier milestone
        if (safeStreak >= 5) {

            tvStreakMultiplier.setText(
                    "1.5× Eco Points Unlocked!"
            );

            tvStreakMultiplier.setTextColor(
                    Color.parseColor("#28572D")
            );

        } else {

            tvStreakMultiplier.setText(
                    "Reach 5 days to unlock 1.5× Eco Points!"
            );

            tvStreakMultiplier.setTextColor(
                    Color.parseColor("#456B47")
            );
        }

        // Update 5-day milestone boxes
        for (int i = 0; i < streakDays.length; i++) {

            TextView day = streakDays[i];

            if (i < safeStreak) {

                day.setText(
                        "✓\nDay " + (i + 1)
                );

                day.setBackgroundColor(
                        Color.parseColor("#87A679")
                );

                day.setTextColor(Color.WHITE);
                day.setTypeface(null, Typeface.BOLD);

            } else {

                day.setText(
                        "Day " + (i + 1)
                );

                day.setBackgroundColor(
                        Color.parseColor("#EDF5E9")
                );

                day.setTextColor(
                        Color.parseColor("#456B47")
                );

                day.setTypeface(null, Typeface.NORMAL);
            }
        }
    }

    // VOUCHER CONFIRMATION DIALOG
    private void showRedeemDialog(
            String voucherName,
            int requiredPoints
    ) {

        new AlertDialog.Builder(this)
                .setTitle("Redeem Voucher")
                .setMessage(
                        "Redeem " + voucherName +
                                " for " + requiredPoints +
                                " Eco Points?"
                )
                .setPositiveButton(
                        "Redeem",
                        (dialog, which) ->
                                redeemVoucher(
                                        voucherName,
                                        requiredPoints
                                )
                )
                .setNegativeButton("Cancel", null)
                .show();
    }

    // REDEEM VOUCHER USING FIRESTORE TRANSACTION
    private void redeemVoucher(
            String voucherName,
            int requiredPoints
    ) {

        if (isRedeeming) return;

        isRedeeming = true;

        btnRedeemCafe.setEnabled(false);
        btnRedeemFoodcourt.setEnabled(false);

        DocumentReference userRef =
                db.collection("users").document(userId);

        DocumentReference redemptionRef =
                db.collection("redemptions").document();

        db.runTransaction(transaction -> {

            DocumentSnapshot userDocument =
                    transaction.get(userRef);

            if (!userDocument.exists()) {
                throw new IllegalStateException(
                        "User profile not found."
                );
            }

            Long pointsValue =
                    userDocument.getLong("ecoPoints");

            int currentPoints = pointsValue != null
                    ? pointsValue.intValue()
                    : 0;

            if (currentPoints < requiredPoints) {
                throw new IllegalStateException(
                        "NOT_ENOUGH_POINTS"
                );
            }

            int remainingPoints =
                    currentPoints - requiredPoints;

            Map<String, Object> redemption =
                    new HashMap<>();

            redemption.put("userId", userId);
            redemption.put("voucherName", voucherName);
            redemption.put("pointsUsed", requiredPoints);
            redemption.put("status", "Pending");

            redemption.put(
                    "redeemedAt",
                    FieldValue.serverTimestamp()
            );

            // Deduct Eco Points
            transaction.update(
                    userRef,
                    "ecoPoints",
                    remainingPoints
            );

            // Save redemption record
            transaction.set(
                    redemptionRef,
                    redemption
            );

            return remainingPoints;

        }).addOnSuccessListener(remainingPoints -> {

            isRedeeming = false;
            enableRedeemButtons();

            new AlertDialog.Builder(this)
                    .setTitle("Redemption Successful!")
                    .setMessage(
                            voucherName +
                                    " has been redeemed successfully!\n\n" +
                                    "Remaining Points: " +
                                    remainingPoints +
                                    " EP\n\nStatus: Pending"
                    )
                    .setPositiveButton("OK", null)
                    .show();

        }).addOnFailureListener(error -> {

            isRedeeming = false;
            enableRedeemButtons();

            if ("NOT_ENOUGH_POINTS".equals(
                    error.getMessage())) {

                new AlertDialog.Builder(this)
                        .setTitle("Insufficient Eco Points")
                        .setMessage(
                                "You do not have enough Eco Points " +
                                        "to redeem this voucher."
                        )
                        .setPositiveButton("OK", null)
                        .show();

            } else {

                Toast.makeText(
                        this,
                        "Redemption failed: " +
                                error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    // Enable redemption buttons
    private void enableRedeemButtons() {

        btnRedeemCafe.setEnabled(true);
        btnRedeemFoodcourt.setEnabled(true);
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (userId != null && userListener == null) {
            loadUserRewards();
        }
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
