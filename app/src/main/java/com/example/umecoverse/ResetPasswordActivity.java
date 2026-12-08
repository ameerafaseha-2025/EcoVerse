package com.example.umecoverse;

import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class ResetPasswordActivity extends AppCompatActivity {

    private EditText etResetEmail;
    private Button btnSendResetLink;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reset_password);

        etResetEmail = findViewById(R.id.etResetEmail);
        btnSendResetLink = findViewById(R.id.btnSendResetLink);

        btnSendResetLink.setOnClickListener(v -> {

            String email = etResetEmail.getText()
                    .toString().trim();

            // Check empty email
            if (email.isEmpty()) {
                etResetEmail.setError("Please enter your email");
                etResetEmail.requestFocus();
                return;
            }

            // Check valid email format
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                etResetEmail.setError("Enter a valid email address");
                etResetEmail.requestFocus();
                return;
            }

            FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(this,
                                    "Password reset email sent. Check your inbox.",
                                    Toast.LENGTH_LONG).show();
                            finish();
                        } else {
                            Toast.makeText(this,
                                    "Failed to send reset email: "
                                            + (task.getException() != null
                                                    ? task.getException().getMessage()
                                                    : "unknown error"),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
        });
    }
}
