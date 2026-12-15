
package com.example.umecoverse;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

public class CreateChallengeActivity extends AppCompatActivity {

    private EditText etTitle, etDescription, etTarget;
    private Button btnDeadline, btnSubmitChallenge;

    private String selectedDeadline = "";
    private String currentUserId = "";

    private FirebaseFirestore db;
    private boolean isEcoAmbassador = false;
    private boolean isCheckingPermission = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_challenge);

        etTitle = findViewById(R.id.etChallengeTitle);
        etDescription = findViewById(R.id.etChallengeDescription);
        etTarget = findViewById(R.id.etChallengeTarget);

        btnDeadline = findViewById(R.id.btnSelectDeadline);
        btnSubmitChallenge = findViewById(R.id.btnSubmitChallenge);

        db = FirebaseFirestore.getInstance();

        // Disable form until ambassador status is checked
        setFormEnabled(false);

        checkEcoAmbassadorAccess();

        btnDeadline.setOnClickListener(v -> {
            if (!isEcoAmbassador || isCheckingPermission) {
                return;
            }

            Calendar calendar = Calendar.getInstance();

            DatePickerDialog datePicker = new DatePickerDialog(
                    this,
                    (view, year, month, day) -> {
                        selectedDeadline =
                                day + "/" + (month + 1) + "/" + year;

                        btnDeadline.setText(selectedDeadline);
                    },
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH)
            );

            datePicker.getDatePicker().setMinDate(
                    System.currentTimeMillis()
            );

            datePicker.show();
        });

        btnSubmitChallenge.setOnClickListener(v -> {
            if (!isEcoAmbassador || isCheckingPermission) {
                return;
            }

            submitChallenge();
        });
    }

    private void checkEcoAmbassadorAccess() {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            Toast.makeText(
                    this,
                    "Please log in first.",
                    Toast.LENGTH_LONG
            ).show();

            finish();
            return;
        }

        currentUserId = user.getUid();

        db.collection("users")
                .document(currentUserId)
                .get()
                .addOnSuccessListener(document -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (document.exists()) {

                        Boolean ambassadorStatus =
                                document.getBoolean("isEcoAmbassador");

                        isEcoAmbassador =
                                ambassadorStatus != null && ambassadorStatus;

                    } else {
                        isEcoAmbassador = false;
                    }

                    isCheckingPermission = false;

                    if (isEcoAmbassador) {
                        setFormEnabled(true);

                        Toast.makeText(
                                this,
                                "Welcome, Eco Ambassador!",
                                Toast.LENGTH_SHORT
                        ).show();

                    } else {
                        new AlertDialog.Builder(this)
                                .setTitle("Access Denied")
                                .setMessage(
                                        "Only Eco Ambassadors can create challenges."
                                )
                                .setPositiveButton("OK", (dialog, which) -> finish())
                                .setCancelable(false)
                                .show();
                    }
                })
                .addOnFailureListener(e -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    Toast.makeText(
                            this,
                            "Unable to verify your access. Please try again.",
                            Toast.LENGTH_LONG
                    ).show();

                    finish();
                });
    }

    private void setFormEnabled(boolean enabled) {
        etTitle.setEnabled(enabled);
        etDescription.setEnabled(enabled);
        etTarget.setEnabled(enabled);
        btnDeadline.setEnabled(enabled);
        btnSubmitChallenge.setEnabled(enabled);
    }

    private void submitChallenge() {

        String title = etTitle.getText().toString().trim();
        String description = etDescription.getText().toString().trim();
        String targetText = etTarget.getText().toString().trim();

        if (title.isEmpty()) {
            etTitle.setError("Please enter a challenge title");
            return;
        }

        if (description.isEmpty()) {
            etDescription.setError("Please enter a description");
            return;
        }

        if (targetText.isEmpty()) {
            etTarget.setError("Please enter a target");
            return;
        }

        int target;

        try {
            target = Integer.parseInt(targetText);
        } catch (NumberFormatException e) {
            etTarget.setError("Enter a valid number");
            return;
        }

        if (target <= 0) {
            etTarget.setError("Target must be greater than zero");
            return;
        }

        if (selectedDeadline.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setMessage("Please select a deadline.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Challenge Preview")
                .setMessage(
                        "Title: " + title +
                                "\n\nDescription: " + description +
                                "\n\nTarget: " + target + " actions" +
                                "\n\nDeadline: " + selectedDeadline +
                                "\n\nYour challenge will be submitted for approval."
                )
                .setPositiveButton("Submit", (dialog, which) -> {
                    saveChallengeToFirestore(
                            title,
                            description,
                            target,
                            selectedDeadline
                    );
                })
                .setNegativeButton("Edit", null)
                .show();
    }

    private void saveChallengeToFirestore(
            String title,
            String description,
            int target,
            String deadline
    ) {

        if (!isEcoAmbassador || currentUserId.isEmpty()) {
            Toast.makeText(
                    this,
                    "You are not authorised to submit challenges.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        btnSubmitChallenge.setEnabled(false);

        Map<String, Object> challenge = new HashMap<>();

        challenge.put("title", title);
        challenge.put("description", description);
        challenge.put("target", target);
        challenge.put("deadline", deadline);
        challenge.put("status", "pending");
        challenge.put("createdBy", currentUserId);
        challenge.put("createdAt", FieldValue.serverTimestamp());

        db.collection("challenges_pending")
                .add(challenge)
                .addOnSuccessListener(documentReference -> {

                    Toast.makeText(
                            this,
                            "Challenge submitted for approval!",
                            Toast.LENGTH_LONG
                    ).show();

                    new AlertDialog.Builder(this)
                            .setTitle("Submission Successful")
                            .setMessage(
                                    "Your challenge has been submitted and is waiting for approval."
                            )
                            .setPositiveButton("OK", (dialog, which) -> finish())
                            .setCancelable(false)
                            .show();
                })
                .addOnFailureListener(e -> {

                    btnSubmitChallenge.setEnabled(true);

                    Toast.makeText(
                            this,
                            "Failed to submit challenge: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }
}
