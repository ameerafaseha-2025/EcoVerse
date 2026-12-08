package com.example.umecoverse;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.android.gms.tasks.Task;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EcoRewardManager {

    private static final String TIME_ZONE = "Asia/Kuala_Lumpur";
    private static final int BASE_POINTS = 10;
    private static final int STREAK_REQUIREMENT = 5;
    private static final double STREAK_MULTIPLIER = 1.5;
    private static final int SPRINT_GOAL = 5;

    private final FirebaseFirestore db;
    private final DocumentReference userRef;
    private final DocumentReference leaderboardRef;

    public EcoRewardManager(String userId) {
        db = FirebaseFirestore.getInstance();

        userRef = db.collection("users").document(userId);
        leaderboardRef = db.collection("leaderboard").document(userId);
    }

    public static class RewardResult {

        public final int pointsEarned;
        public final int totalPoints;
        public final int streak;
        public final boolean streakIncreased;
        public final boolean multiplierApplied;

        public RewardResult(
                int pointsEarned,
                int totalPoints,
                int streak,
                boolean streakIncreased,
                boolean multiplierApplied
        ) {
            this.pointsEarned = pointsEarned;
            this.totalPoints = totalPoints;
            this.streak = streak;
            this.streakIncreased = streakIncreased;
            this.multiplierApplied = multiplierApplied;
        }
    }

    public Task<RewardResult> awardSuccessfulScan(String imageHash) {

        LocalDate today = LocalDate.now(ZoneId.of(TIME_ZONE));
        String todayString = today.toString();

        return db.runTransaction(transaction -> {

            // 1. Read user profile
            DocumentSnapshot document = transaction.get(userRef);

            if (!document.exists()) {
                throw new IllegalStateException("User profile not found.");
            }

            // 2. Check if this exact photo fingerprint was already scanned before
            List<String> scannedHashes = new ArrayList<>();
            Object existingHashes = document.get("scannedHashes");
            if (existingHashes instanceof List<?>) {
                for (Object item : (List<?>) existingHashes) {
                    if (item instanceof String) {
                        scannedHashes.add((String) item);
                    }
                }
            }

            if (scannedHashes.contains(imageHash)) {
                throw new IllegalStateException("DUPLICATE_IMAGE");
            }

            // Add the new photo fingerprint to the user's list
            scannedHashes.add(imageHash);

            Long pointsValue = document.getLong("ecoPoints");
            Long streakValue = document.getLong("streak");

            int totalPoints = pointsValue != null
                    ? pointsValue.intValue() : 0;

            int currentStreak = streakValue != null
                    ? streakValue.intValue() : 0;

            String lastScanDate = document.getString("lastScanDate");

            boolean streakIncreased = false;

            if (lastScanDate == null || lastScanDate.isEmpty()) {

                currentStreak = 1;
                streakIncreased = true;

            } else if (!lastScanDate.equals(todayString)) {

                LocalDate previousDate = LocalDate.parse(lastScanDate);

                if (previousDate.plusDays(1).equals(today)) {
                    currentStreak++;
                } else {
                    currentStreak = 1;
                }

                streakIncreased = true;
            }

            boolean multiplierApplied =
                    currentStreak >= STREAK_REQUIREMENT;

            int pointsEarned = multiplierApplied
                    ? (int) (BASE_POINTS * STREAK_MULTIPLIER)
                    : BASE_POINTS;

            totalPoints += pointsEarned;

            // FR1.3 / FR4.3: accumulate carbon saved per successful scan
            Long carbonValue = document.getLong("carbonSaved");
            double carbonSaved = carbonValue != null
                    ? carbonValue.doubleValue() : 0.0;
            carbonSaved += 0.1;

            // 3. Check if user joined Eco-Sprint and increment progress
            Boolean sprintJoined = document.getBoolean("sprintJoined");
            Long sprintProgressValue = document.getLong("sprintProgress");
            int sprintProgress = sprintProgressValue != null
                    ? sprintProgressValue.intValue() : 0;

            if (Boolean.TRUE.equals(sprintJoined) && sprintProgress < SPRINT_GOAL) {
                sprintProgress++;
            }

            // FR3.3: append Sprint Champion badge when the sprint goal is reached
            List<String> badges = new ArrayList<>();
            Object existingBadges = document.get("badges");
            if (existingBadges instanceof List<?>) {
                for (Object item : (List<?>) existingBadges) {
                    if (item instanceof String) {
                        badges.add((String) item);
                    }
                }
            }

            if (Boolean.TRUE.equals(sprintJoined) && sprintProgress >= SPRINT_GOAL
                    && !badges.contains("Sprint Champion")) {
                badges.add("Sprint Champion");
            }

            // 4. Update user profile
            Map<String, Object> userUpdates = new HashMap<>();
            userUpdates.put("ecoPoints", totalPoints);
            userUpdates.put("streak", currentStreak);
            userUpdates.put("lastScanDate", todayString);
            userUpdates.put("scannedHashes", scannedHashes);
            userUpdates.put("carbonSaved", carbonSaved);
            userUpdates.put("badges", badges);

            if (Boolean.TRUE.equals(sprintJoined)) {
                userUpdates.put("sprintProgress", sprintProgress);
            }

            transaction.update(userRef, userUpdates);

            // Get user information
            String name = document.getString("name");
            String college = document.getString("college");

            if (name == null || name.trim().isEmpty()) {
                name = "Eco Warrior";
            }

            if (college == null || college.trim().isEmpty()) {
                college = "Not specified";
            }

            // Prepare leaderboard data
            Map<String, Object> leaderboardData = new HashMap<>();
            leaderboardData.put("name", name);
            leaderboardData.put("college", college);
            leaderboardData.put("ecoPoints", totalPoints);
            leaderboardData.put("carbonSaved", carbonSaved);

            // 5. Update leaderboard
            transaction.set(leaderboardRef, leaderboardData);

            return new RewardResult(
                    pointsEarned,
                    totalPoints,
                    currentStreak,
                    streakIncreased,
                    multiplierApplied
            );
        });
    }
}