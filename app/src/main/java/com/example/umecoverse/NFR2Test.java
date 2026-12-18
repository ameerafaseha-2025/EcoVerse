package com.example.umecoverse;

import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class NFR2Test {

    private static final String TAG = "NFR2_TEST";

    public static void testEcoPoints() {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Log.e(TAG, "User is not logged in!");
            return;
        }

        String uid = FirebaseAuth.getInstance()
                .getCurrentUser().getUid();

        Map<String, Object> update = new HashMap<>();
        update.put("streak", 99);

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .update(update)
                .addOnSuccessListener(unused ->
                        Log.e(TAG,
                                "FAILED: ecoPoints update was allowed!"))
                .addOnFailureListener(error ->
                        Log.d(TAG,
                                "PASSED: ecoPoints update rejected: "
                                        + error.getMessage()));
    }
}

