
package com.example.umecoverse;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class RewardsActivity extends AppCompatActivity {

    private static final int SPRINT_GOAL = 5;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private TextView tvRewardPoints;
    private TextView tvRewardStreak;
    private TextView tvStreakMultiplier;
    private TextView[] streakDays;

    private ProgressBar progressSprint;
    private TextView tvSprintProgress;
    private TextView tvRewardBadges;
    private TextView tvSprintTime;

    private TextView tvNoVouchers;
    private LinearLayout layoutMyVouchers;

    private Button btnRedeemCafe;
    private Button btnRedeemFoodcourt;
    private Button btnJoinSprint;

    private ListenerRegistration userListener;
    private ListenerRegistration redemptionsListener;
    private ListenerRegistration sprintListener;

    private String userId;

    private boolean isRedeeming = false;
    private boolean sprintActive = false;
    private boolean sprintDetailsLoaded = false;
    private boolean currentSprintJoined = false;

    private int currentSprintProgress = 0;
    private long sprintEndTime = 0;

    private final Handler countdownHandler =
            new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_rewards);

        BackButtonHelper.setup(this, findViewById(R.id.btnBack));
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

        // Eco-Sprint and badges
        progressSprint = findViewById(R.id.progressSprint);
        tvSprintProgress = findViewById(R.id.tvSprintProgress);
        tvRewardBadges = findViewById(R.id.tvRewardBadges);
        tvSprintTime = findViewById(R.id.tvSprintTime);

        // Vouchers
        tvNoVouchers = findViewById(R.id.tvNoVouchers);
        layoutMyVouchers = findViewById(R.id.layoutMyVouchers);

        // Five-day streak boxes
        streakDays = new TextView[]{
                findViewById(R.id.tvStreakDay1),
                findViewById(R.id.tvStreakDay2),
                findViewById(R.id.tvStreakDay3),
                findViewById(R.id.tvStreakDay4),
                findViewById(R.id.tvStreakDay5)
        };

        // Buttons
        btnRedeemCafe = findViewById(R.id.btnRedeemCafe);
        btnRedeemFoodcourt = findViewById(R.id.btnRedeemFoodcourt);
        btnJoinSprint = findViewById(R.id.btnJoinSprint);

        // Redeem Cafe Voucher
        btnRedeemCafe.setOnClickListener(v ->
                showRedeemDialog("RM5 Cafe Voucher", 500)
        );

        // Redeem Foodcourt Voucher
        btnRedeemFoodcourt.setOnClickListener(v ->
                showRedeemDialog("RM10 Foodcourt Voucher", 1000)
        );

        // Eco-Sprint Join Button
        btnJoinSprint.setOnClickListener(v -> {

            if (!isSprintAvailable()) {
                Toast.makeText(
                        this,
                        "This Eco-Sprint has ended or is unavailable.",
                        Toast.LENGTH_SHORT
                ).show();

                return;
            }

            new AlertDialog.Builder(this)
                    .setTitle("Eco-Sprint")
                    .setMessage(
                            "Join the Plastic-Free Campus Sprint?\n\n" +
                                    "Complete 5 recycling actions to earn the Sprint Champion badge."
                    )
                    .setPositiveButton(
                            "Join",
                            (dialog, which) -> joinEcoSprint()
                    )
                    .setNegativeButton("Cancel", null)
                    .show();
        });
    }

    // CHECK WHETHER THE SPRINT IS STILL AVAILABLE
    private boolean isSprintAvailable() {
        return sprintDetailsLoaded
                && sprintActive
                && sprintEndTime > System.currentTimeMillis();
    }

    // LOAD SPRINT DETAILS FROM FIRESTORE
    private void loadSprintDetails() {

        if (sprintListener != null) {
            sprintListener.remove();
        }

        sprintListener = db.collection("sprints")
                .document("plastic_free_campus")
                .addSnapshotListener(this, (document, error) -> {

                    if (error != null || document == null || !document.exists()) {

                        sprintDetailsLoaded = true;
                        sprintActive = false;
                        sprintEndTime = 0;

                        tvSprintTime.setText(
                                "Sprint information unavailable"
                        );

                        updateSprintUI(
                                currentSprintJoined,
                                currentSprintProgress
                        );

                        return;
                    }

                    Boolean active = document.getBoolean("active");
                    Timestamp endDate = document.getTimestamp("endDate");

                    sprintDetailsLoaded = true;

                    sprintEndTime = endDate != null
                            ? endDate.toDate().getTime()
                            : 0;

                    sprintActive = Boolean.TRUE.equals(active)
                            && sprintEndTime > System.currentTimeMillis();

                    if (sprintActive) {
                        updateSprintCountdown();
                    } else {
                        countdownHandler.removeCallbacksAndMessages(null);
                        tvSprintTime.setText("Sprint Ended");
                        updateSprintUI(
                                currentSprintJoined,
                                currentSprintProgress
                        );
                    }
                });
    }

    // UPDATE COUNTDOWN EVERY SECOND
    private void updateSprintCountdown() {

        countdownHandler.removeCallbacksAndMessages(null);

        if (!isSprintAvailable()) {

            sprintActive = false;
            tvSprintTime.setText("Sprint Ended");

            updateSprintUI(
                    currentSprintJoined,
                    currentSprintProgress
            );

            return;
        }

        long remaining = sprintEndTime - System.currentTimeMillis();

        long days = TimeUnit.MILLISECONDS.toDays(remaining);
        long hours = TimeUnit.MILLISECONDS.toHours(remaining) % 24;
        long minutes = TimeUnit.MILLISECONDS.toMinutes(remaining) % 60;
        long seconds = TimeUnit.MILLISECONDS.toSeconds(remaining) % 60;

        tvSprintTime.setText(
                "Time remaining: " +
                        days + " days " +
                        hours + " hours " +
                        minutes + " minutes " +
                        seconds + " seconds"
        );

        countdownHandler.postDelayed(
                this::updateSprintCountdown,
                1000
        );
    }

    // LOAD REDEEMED VOUCHERS
    private void loadUserRedemptions() {

        if (redemptionsListener != null) {
            redemptionsListener.remove();
            redemptionsListener = null;
        }

        redemptionsListener = db.collection("redemptions")
                .whereEqualTo("userId", userId)
                .addSnapshotListener(this, (snapshots, error) -> {

                    if (error != null || snapshots == null) {
                        return;
                    }

                    layoutMyVouchers.removeAllViews();

                    if (snapshots.isEmpty()) {
                        tvNoVouchers.setVisibility(View.VISIBLE);
                        return;
                    }

                    tvNoVouchers.setVisibility(View.GONE);

                    for (DocumentSnapshot doc : snapshots.getDocuments()) {

                        String voucherId = doc.getId();
                        String voucherName = doc.getString("voucherName");
                        String status = doc.getString("status");

                        if (voucherName == null) {
                            voucherName = "Eco Voucher";
                        }

                        if (status == null) {
                            status = "Pending";
                        }

                        addVoucherCard(voucherId, voucherName, status);
                    }
                });
    }

    // BUILD REDEEMED VOUCHER CARD
    private void addVoucherCard(
            String voucherId,
            String voucherName,
            String status
    ) {

        LinearLayout itemBox = new LinearLayout(this);
        itemBox.setOrientation(LinearLayout.VERTICAL);
        itemBox.setBackgroundColor(Color.parseColor("#EDF5E9"));
        itemBox.setPadding(36, 28, 36, 28);

        LinearLayout.LayoutParams boxParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        boxParams.setMargins(0, 0, 0, 24);
        itemBox.setLayoutParams(boxParams);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("🎫 " + voucherName);
        tvTitle.setTextSize(15f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.parseColor("#28572D"));

        itemBox.addView(tvTitle);

        TextView tvStatus = new TextView(this);
        tvStatus.setTextSize(13f);
        tvStatus.setPadding(0, 8, 0, 16);

        boolean isUsed = "Used".equalsIgnoreCase(status);

        if (isUsed) {
            tvStatus.setText("Status: Used ✓");
            tvStatus.setTextColor(Color.parseColor("#666666"));
        } else {
            tvStatus.setText("Status: Pending (Ready to Claim)");
            tvStatus.setTextColor(Color.parseColor("#B36B22"));
        }

        itemBox.addView(tvStatus);

        Button btnClaim = new Button(this);
        btnClaim.setAllCaps(false);
        btnClaim.setTextColor(Color.WHITE);

        if (isUsed) {

            btnClaim.setText("Voucher Claimed");
            btnClaim.setEnabled(false);

            btnClaim.setBackgroundTintList(
                    ColorStateList.valueOf(
                            Color.parseColor("#A5B5A0")
                    )
            );

        } else {

            btnClaim.setText("Claim / Mark as Used");
            btnClaim.setEnabled(true);

            btnClaim.setBackgroundTintList(
                    ColorStateList.valueOf(
                            Color.parseColor("#456B47")
                    )
            );

            btnClaim.setOnClickListener(v ->
                    confirmClaimVoucher(voucherId, voucherName)
            );
        }

        itemBox.addView(btnClaim);
        layoutMyVouchers.addView(itemBox);
    }

    // CONFIRM CLAIM VOUCHER
    private void confirmClaimVoucher(
            String voucherId,
            String voucherName
    ) {

        new AlertDialog.Builder(this)
                .setTitle("Claim Voucher")
                .setMessage(
                        "Show this screen to the cashier at the counter.\n\n" +
                                "Mark \"" + voucherName +
                                "\" as Used? This cannot be undone."
                )
                .setPositiveButton(
                        "Mark as Used",
                        (dialog, which) -> markVoucherAsUsed(voucherId)
                )
                .setNegativeButton("Cancel", null)
                .show();
    }

    // MARK VOUCHER AS USED
    private void markVoucherAsUsed(String voucherId) {

        db.collection("redemptions")
                .document(voucherId)
                .update("status", "Used")
                .addOnSuccessListener(unused ->
                        Toast.makeText(
                                this,
                                "Voucher marked as Used!",
                                Toast.LENGTH_SHORT
                        ).show()
                )
                .addOnFailureListener(e ->
                        Toast.makeText(
                                this,
                                "Failed to update voucher: " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

    // JOIN ECO-SPRINT
    private void joinEcoSprint() {

        // Check deadline again before joining
        if (!isSprintAvailable()) {

            btnJoinSprint.setEnabled(false);
            btnJoinSprint.setText("Sprint Ended");

            Toast.makeText(
                    this,
                    "Sorry, this Eco-Sprint has ended.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        btnJoinSprint.setEnabled(false);

        DocumentReference userRef =
                db.collection("users").document(userId);

        Map<String, Object> sprintData = new HashMap<>();

        sprintData.put("sprintJoined", true);
        sprintData.put("sprintProgress", 0);

        userRef.update(sprintData)
                .addOnSuccessListener(unused -> {

                    currentSprintJoined = true;
                    currentSprintProgress = 0;

                    updateSprintUI(true, 0);

                    Toast.makeText(
                            this,
                            "Joined Eco-Sprint! Scan recyclable items to progress.",
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .addOnFailureListener(e -> {

                    btnJoinSprint.setEnabled(true);

                    Toast.makeText(
                            this,
                            "Failed to join sprint: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    // LOAD USER REWARDS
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

                    tvRewardPoints.setText(currentPoints + " EP");

                    // STREAK
                    Long streakValue = document.getLong("streak");

                    int currentStreak = streakValue != null
                            ? Math.max(0, streakValue.intValue())
                            : 0;

                    updateStreakUI(currentStreak);

                    // ECO-SPRINT
                    Boolean sprintJoined =
                            document.getBoolean("sprintJoined");

                    Long sprintProgressVal =
                            document.getLong("sprintProgress");

                    currentSprintProgress = sprintProgressVal != null
                            ? Math.max(0, sprintProgressVal.intValue())
                            : 0;

                    currentSprintJoined =
                            Boolean.TRUE.equals(sprintJoined);

                    updateSprintUI(
                            currentSprintJoined,
                            currentSprintProgress
                    );
                }
        );
    }

    // UPDATE ECO-SPRINT UI
    private void updateSprintUI(boolean joined, int progress) {

        int clampedProgress = Math.min(
                SPRINT_GOAL,
                Math.max(0, progress)
        );

        progressSprint.setMax(SPRINT_GOAL);
        progressSprint.setProgress(clampedProgress);

        // Wait until Firestore sprint details are loaded
        if (!sprintDetailsLoaded) {

            btnJoinSprint.setText("Loading Sprint...");
            btnJoinSprint.setEnabled(false);

            tvSprintProgress.setText(
                    clampedProgress + " / 5 actions completed"
            );

            return;
        }

        // Sprint has ended or is unavailable
        if (!isSprintAvailable()) {

            tvSprintProgress.setText(
                    clampedProgress + " / 5 actions completed"
            );

            btnJoinSprint.setText("Sprint Ended");
            btnJoinSprint.setEnabled(false);

            tvRewardBadges.setText(
                    "🌱 Eco Beginner     ♻️ Recycling Hero\n" +
                            "🏆 Sprint Champion (Locked)"
            );

        } else if (!joined) {

            progressSprint.setProgress(0);

            tvSprintProgress.setText(
                    "0 / 5 actions completed (Tap Join to start)"
            );

            btnJoinSprint.setText("Join Eco-Sprint");
            btnJoinSprint.setEnabled(true);

            tvRewardBadges.setText(
                    "🌱 Eco Beginner     ♻️ Recycling Hero\n" +
                            "🏆 Sprint Champion (Locked)"
            );

        } else if (clampedProgress < SPRINT_GOAL) {

            tvSprintProgress.setText(
                    clampedProgress + " / 5 actions completed"
            );

            btnJoinSprint.setText("Sprint Joined ✓ (In Progress)");
            btnJoinSprint.setEnabled(false);

            tvRewardBadges.setText(
                    "🌱 Eco Beginner     ♻️ Recycling Hero\n" +
                            "🏆 Sprint Champion (Locked)"
            );

        } else {

            tvSprintProgress.setText(
                    "5 / 5 actions completed — Completed! 🎉"
            );

            btnJoinSprint.setText("Sprint Completed 🏆");
            btnJoinSprint.setEnabled(false);

            tvRewardBadges.setText(
                    "🌱 Eco Beginner     ♻️ Recycling Hero\n" +
                            "🏆 Sprint Champion (Unlocked!)"
            );
        }
    }

    // UPDATE STREAK UI
    private void updateStreakUI(int streak) {

        int safeStreak = Math.max(0, streak);

        tvRewardStreak.setText(
                "🔥 " + safeStreak +
                        (safeStreak == 1 ? " Day" : " Days")
        );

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

        for (int i = 0; i < streakDays.length; i++) {

            TextView day = streakDays[i];

            if (i < safeStreak) {

                day.setText("✓\nDay " + (i + 1));

                day.setBackgroundColor(
                        Color.parseColor("#87A679")
                );

                day.setTextColor(Color.WHITE);
                day.setTypeface(null, Typeface.BOLD);

            } else {

                day.setText("Day " + (i + 1));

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
                                redeemVoucher(voucherName, requiredPoints)
                )
                .setNegativeButton("Cancel", null)
                .show();
    }

    // REDEEM VOUCHER USING FIRESTORE TRANSACTION
    private void redeemVoucher(
            String voucherName,
            int requiredPoints
    ) {

        if (isRedeeming) {
            return;
        }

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

            transaction.update(
                    userRef,
                    "ecoPoints",
                    remainingPoints
            );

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
                                    " EP\n\nCheck 'My Redeemed Vouchers' below to claim it."
                    )
                    .setPositiveButton("OK", null)
                    .show();

        }).addOnFailureListener(error -> {

            isRedeeming = false;
            enableRedeemButtons();

            if ("NOT_ENOUGH_POINTS".equals(error.getMessage())) {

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
                        "Redemption failed: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    // ENABLE REDEMPTION BUTTONS
    private void enableRedeemButtons() {

        btnRedeemCafe.setEnabled(true);
        btnRedeemFoodcourt.setEnabled(true);
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (userId != null) {

            if (userListener == null) {
                loadUserRewards();
            }

            if (redemptionsListener == null) {
                loadUserRedemptions();
            }

            loadSprintDetails();
        }
    }

    @Override
    protected void onStop() {

        if (userListener != null) {
            userListener.remove();
            userListener = null;
        }

        if (redemptionsListener != null) {
            redemptionsListener.remove();
            redemptionsListener = null;
        }

        if (sprintListener != null) {
            sprintListener.remove();
            sprintListener = null;
        }

        countdownHandler.removeCallbacksAndMessages(null);

        super.onStop();
    }
}
