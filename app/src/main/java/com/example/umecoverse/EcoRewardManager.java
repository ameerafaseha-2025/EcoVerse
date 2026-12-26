
package com.example.umecoverse;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.android.gms.tasks.Task;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Date;

public class EcoRewardManager {

    private static final String TIME_ZONE = "Asia/Kuala_Lumpur";
    private static final int STREAK_REQUIREMENT = 5;
    private static final double STREAK_MULTIPLIER = 1.5;
    private static final int SPRINT_GOAL = 5;

    private static final String SPRINT_DOCUMENT_ID =
            "plastic_free_campus";

    private static final Map<String, Integer> MATERIAL_POINTS;

    static {
        Map<String, Integer> points = new HashMap<>();

        points.put("plastic", 10);
        points.put("glass", 15);
        points.put("aluminium", 12);
        points.put("aluminum", 12);
        points.put("paper", 8);

        MATERIAL_POINTS = Collections.unmodifiableMap(points);
    }

    private final FirebaseFirestore db;
    private final DocumentReference userRef;
    private final DocumentReference leaderboardRef;
    private final DocumentReference sprintRef;

    public EcoRewardManager(String userId) {

        db = FirebaseFirestore.getInstance();

        userRef = db.collection("users").document(userId);

        leaderboardRef = db.collection("leaderboard")
                .document(userId);

        sprintRef = db.collection("sprints")
                .document(SPRINT_DOCUMENT_ID);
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

    public static class ChallengeResult {

        public final int pointsEarned;
        public final int totalPoints;

        public ChallengeResult(int pointsEarned, int totalPoints) {
            this.pointsEarned = pointsEarned;
            this.totalPoints = totalPoints;
        }
    }

    // FR3.1 / FR5.1: Award the daily challenge points once per user
    // per day. The submission document is written inside the same
    // transaction so a duplicate submit can never double-credit.
    public Task<ChallengeResult> awardDailyChallenge(
            String challengeId,
            String submissionId,
            int challengePoints,
            String imageHash
    ) {

        LocalDate today = LocalDate.now(ZoneId.of(TIME_ZONE));
        String todayString = today.toString();

        DocumentReference submissionRef =
                db.collection("challenge_submissions")
                        .document(submissionId);

        return db.runTransaction(transaction -> {

            DocumentSnapshot userDocument = transaction.get(userRef);

            if (!userDocument.exists()) {
                throw new IllegalStateException(
                        "User profile not found."
                );
            }

            // Duplicate check: the submission doc is created in this
            // transaction, so its existence means already claimed.
            if (transaction.get(submissionRef).exists()) {
                throw new IllegalStateException(
                        "ALREADY_COMPLETED_TODAY"
                );
            }

            Long pointsValue = userDocument.getLong("ecoPoints");
            Long streakValue = userDocument.getLong("streak");

            int totalPoints = pointsValue != null
                    ? pointsValue.intValue() : 0;

            // Challenge completion counts toward the daily streak too
            int currentStreak = streakValue != null
                    ? streakValue.intValue() : 0;

            String lastScanDate =
                    userDocument.getString("lastScanDate");

            if (lastScanDate == null || !lastScanDate.equals(todayString)) {
                currentStreak++;
            }

            int pointsEarned = challengePoints;
            totalPoints += pointsEarned;

            // 1. Write the submission proof record
            Map<String, Object> submission = new HashMap<>();
            submission.put("userId", userRef.getId());
            submission.put("challengeId", challengeId);
            submission.put("imageHash", imageHash);
            submission.put("date", todayString);
            submission.put("points", pointsEarned);
            submission.put("submittedAt", new Date());

            transaction.set(submissionRef, submission);

            // 2. Update user profile
            Map<String, Object> userUpdates = new HashMap<>();
            userUpdates.put("ecoPoints", totalPoints);
            userUpdates.put("streak", currentStreak);
            userUpdates.put("lastScanDate", todayString);

            transaction.update(userRef, userUpdates);

            // 3. Mirror to leaderboard (NFR2: same as scan path)
            String name = userDocument.getString("name");
            String college = userDocument.getString("college");

            if (name == null || name.trim().isEmpty()) {
                name = "Eco Warrior";
            }

            if (college == null || college.trim().isEmpty()) {
                college = "Not specified";
            }

            Number carbonValue =
                    (Number) userDocument.get("carbonSaved");

            Map<String, Object> leaderboardData = new HashMap<>();
            leaderboardData.put("name", name);
            leaderboardData.put("college", college);
            leaderboardData.put("ecoPoints", totalPoints);
            leaderboardData.put("carbonSaved",
                    carbonValue != null ? carbonValue.doubleValue() : 0.0);

            transaction.set(leaderboardRef, leaderboardData);

            return new ChallengeResult(pointsEarned, totalPoints);
        });
    }

    public Task<RewardResult> awardSuccessfulScan(
            String imageHash,
            String material
    ) {

        String normalizedMaterial = material == null
                ? ""
                : material.trim().toLowerCase(Locale.ROOT);

        Integer basePoints = MATERIAL_POINTS.get(normalizedMaterial);

        if (basePoints == null) {
            throw new IllegalArgumentException(
                    "Unsupported material: " + material
            );
        }

        LocalDate today = LocalDate.now(
                ZoneId.of(TIME_ZONE)
        );

        String todayString = today.toString();

        return db.runTransaction(transaction -> {

            // 1. Read user profile
            DocumentSnapshot document = transaction.get(userRef);

            if (!document.exists()) {
                throw new IllegalStateException(
                        "User profile not found."
                );
            }

            // 2. Read sprint document
            DocumentSnapshot sprintDocument =
                    transaction.get(sprintRef);

            // 3. Check duplicate image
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

            scannedHashes.add(imageHash);

            // 4. Get existing points and streak
            Long pointsValue = document.getLong("ecoPoints");
            Long streakValue = document.getLong("streak");

            int totalPoints = pointsValue != null
                    ? pointsValue.intValue() : 0;

            int currentStreak = streakValue != null
                    ? streakValue.intValue() : 0;

            String lastScanDate =
                    document.getString("lastScanDate");

            boolean streakIncreased = false;

            // 5. Calculate streak
            if (lastScanDate == null || lastScanDate.isEmpty()) {

                currentStreak = 1;
                streakIncreased = true;

            } else if (!lastScanDate.equals(todayString)) {

                LocalDate previousDate =
                        LocalDate.parse(lastScanDate);

                if (previousDate.plusDays(1).equals(today)) {
                    currentStreak++;
                } else {
                    currentStreak = 1;
                }

                streakIncreased = true;
            }

            // 6. Calculate material points
            boolean multiplierApplied =
                    currentStreak >= STREAK_REQUIREMENT;

            int pointsEarned = multiplierApplied
                    ? (int) (basePoints * STREAK_MULTIPLIER)
                    : basePoints;

            totalPoints += pointsEarned;

            // 7. Calculate carbon saved
            Number carbonValue =
                    (Number) document.get("carbonSaved");

            double carbonSaved = carbonValue != null
                    ? carbonValue.doubleValue() : 0.0;

            carbonSaved += 0.1;

            // 8. Check Eco-Sprint deadline
            Boolean sprintJoined =
                    document.getBoolean("sprintJoined");

            Long sprintProgressValue =
                    document.getLong("sprintProgress");

            int sprintProgress = sprintProgressValue != null
                    ? sprintProgressValue.intValue() : 0;

            boolean sprintActive = false;

            if (sprintDocument.exists()) {

                Boolean active =
                        sprintDocument.getBoolean("active");

                Date endDate =
                        sprintDocument.getDate("endDate");

                sprintActive =
                        Boolean.TRUE.equals(active)
                                && endDate != null
                                && endDate.getTime()
                                > System.currentTimeMillis();
            }

            // Only increase progress if sprint is active
            boolean eligibleForSprint =
                    Boolean.TRUE.equals(sprintJoined)
                            && sprintActive;

            if (eligibleForSprint
                    && sprintProgress < SPRINT_GOAL) {

                sprintProgress++;
            }

            // 9. Update badges
            List<String> badges = new ArrayList<>();

            Object existingBadges = document.get("badges");

            if (existingBadges instanceof List<?>) {

                for (Object item : (List<?>) existingBadges) {

                    if (item instanceof String) {
                        badges.add((String) item);
                    }
                }
            }

            // Award Sprint Champion only during active sprint
            if (eligibleForSprint
                    && sprintProgress >= SPRINT_GOAL
                    && !badges.contains("Sprint Champion")) {

                badges.add("Sprint Champion");
            }

            // 10. Update user profile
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

            // 11. Get user information
            String name = document.getString("name");
            String college = document.getString("college");

            if (name == null || name.trim().isEmpty()) {
                name = "Eco Warrior";
            }

            if (college == null || college.trim().isEmpty()) {
                college = "Not specified";
            }

            // 12. Update leaderboard
            Map<String, Object> leaderboardData =
                    new HashMap<>();

            leaderboardData.put("name", name);
            leaderboardData.put("college", college);
            leaderboardData.put("ecoPoints", totalPoints);
            leaderboardData.put("carbonSaved", carbonSaved);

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
