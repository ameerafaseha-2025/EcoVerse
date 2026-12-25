package com.example.umecoverse;

import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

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
        update.put("ecoPoints", FieldValue.increment(1L));

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .update(update)
                .addOnSuccessListener(unused ->
                        Log.e(TAG, "FAIL: Unauthorised point increase allowed"))
                .addOnFailureListener(error -> {
                    if (error instanceof FirebaseFirestoreException
                            && ((FirebaseFirestoreException) error).getCode()
                            == FirebaseFirestoreException.Code.PERMISSION_DENIED) {

                        Log.d(TAG, "PASS: Unauthorised point increase denied");

                    } else {
                        Log.e(TAG, "INCONCLUSIVE: " + error.getMessage());
                    }
                });
    }
}

