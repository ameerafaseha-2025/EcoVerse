
package com.example.umecoverse;

import android.widget.TextView;

import androidx.lifecycle.LifecycleOwner;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

public class StreakManager {

    public static ListenerRegistration syncStreak(
            TextView streakTextView) {

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            streakTextView.setText("🔥 0 Days");
            return null;
        }

        return FirebaseFirestore.getInstance()
                .collection("users")
                .document(user.getUid())
                .addSnapshotListener((snapshot, error) -> {

                    if (error != null ||
                            snapshot == null ||
                            !snapshot.exists()) {
                        return;
                    }

                    Long streak = snapshot.getLong("streak");

                    long days = streak != null ? streak : 0;

                    streakTextView.setText(
                            "🔥 " + days + " Days"
                    );
                });
    }
}
