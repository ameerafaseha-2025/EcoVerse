package com.example.umecoverse;

import android.app.Activity;
import android.view.View;

/**
 * Wires a header "←" up button (id: btnBack) to finish the hosting Activity.
 * HomeActivity is the root of the task and intentionally has no up button.
 */
public class BackButtonHelper {

    public static void setup(Activity activity, View backButton) {

        if (backButton == null) {
            return;
        }

        backButton.setOnClickListener(v -> activity.finish());
    }
}
