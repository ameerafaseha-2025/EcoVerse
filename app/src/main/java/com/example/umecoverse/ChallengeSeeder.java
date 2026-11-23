
package com.example.umecoverse;


import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.google.firebase.firestore.DocumentReference;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChallengeSeeder {

    public static List<Map<String, Object>> getChallenges() {

        List<Map<String, Object>> challenges =
                new ArrayList<>();

        String[][] data = {
                {"Reusable Water Bottle",
                        "Use a refillable water bottle today.",
                        "bottle_photo"},

                {"No Plastic Straw",
                        "Avoid using plastic straws today.",
                        "no_straw_photo"},

                {"Bring a Reusable Bag",
                        "Use a reusable bag when shopping.",
                        "bag_photo"},

                {"Plastic-Free Lunch",
                        "Eat lunch without single-use plastic packaging.",
                        "lunch_photo"},

                {"Switch Off Unused Lights",
                        "Switch off lights when not needed.",
                        "lights_photo"},

                {"Save Water Today",
                        "Practice water-saving habits today.",
                        "water_photo"},

                {"Walk Around Campus",
                        "Walk instead of using transport for a short trip.",
                        "walking_photo"},

                {"Use Public Transport",
                        "Use public transport for a journey.",
                        "transport_photo"},

                {"Paperless Notes",
                        "Use digital notes instead of paper.",
                        "notes_photo"},

                {"Double-Sided Printing",
                        "Print on both sides of paper when needed.",
                        "printing_photo"},

                {"Reuse Old Stationery",
                        "Reuse stationery that is still usable.",
                        "stationery_photo"},

                {"Recycle a Plastic Bottle",
                        "Recycle a plastic bottle properly.",
                        "plastic_photo"},

                {"Recycle Paper",
                        "Separate used paper for recycling.",
                        "paper_photo"},

                {"Zero Food Waste",
                        "Finish your meal without wasting food.",
                        "food_photo"},

                {"Meat-Free Meal",
                        "Choose one meat-free meal today.",
                        "meal_photo"},

                {"Unplug Unused Chargers",
                        "Unplug chargers when not in use.",
                        "charger_photo"},

                {"Reuse a Container",
                        "Reuse an old jar or container.",
                        "container_photo"},

                {"Share an Eco Tip",
                        "Share one sustainability tip with a friend.",
                        "tip_photo"},

                {"Clean Up Your Space",
                        "Collect and separate litter safely.",
                        "cleanup_photo"}
        };

        for (int i = 0; i < data.length; i++) {

            Map<String, Object> challenge =
                    new HashMap<>();

            challenge.put("title", data[i][0]);
            challenge.put("description", data[i][1]);
            challenge.put("verificationType", data[i][2]);
            challenge.put("points", 10);
            challenge.put("rotationOrder", i + 2);
            challenge.put("proofType", "photo");
            challenge.put("status", "approved");
            challenge.put("source", "official");

            challenges.add(challenge);
        }

        return challenges;
    }

    public static void uploadChallenges() {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Log.e("ChallengeSeeder", "Please login first.");
            return;
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        List<Map<String, Object>> challenges = getChallenges();

        WriteBatch batch = db.batch();

        for (int i = 0; i < challenges.size(); i++) {

            String documentId =
                    String.format(java.util.Locale.US,
                            "challenge_%02d", i + 2);

            DocumentReference ref =
                    db.collection("challenges")
                            .document(documentId);

            batch.set(ref, challenges.get(i));
        }

        batch.commit()
                .addOnSuccessListener(unused -> {
                    Log.d("ChallengeSeeder",
                            "19 challenges uploaded successfully!");
                })
                .addOnFailureListener(e -> {
                    Log.e("ChallengeSeeder",
                            "Upload failed: " + e.getMessage(), e);
                });
    }

}
