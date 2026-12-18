
package com.example.umecoverse;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class KnowledgeActivity extends AppCompatActivity {

    private TextView tvQuizStatus;
    private TextView tvKnowledgeBadge;
    private TextView tvChallengeAccess;

    private int questionIndex = 0;
    private int score = 0;

    private final String[] questions = {
            "Which action helps reduce plastic waste?",
            "What does SDG 13 focus on?",
            "Which item can commonly be recycled?"
    };

    private final String[][] answers = {
            {
                    "Using disposable plastic bottles",
                    "Using a reusable bottle",
                    "Throwing plastic into rivers"
            },
            {
                    "Climate Action",
                    "Quality Education",
                    "Zero Hunger"
            },
            {
                    "Food-contaminated tissue",
                    "Used chewing gum",
                    "Clean aluminium can"
            }
    };

    private final int[] correctAnswers = {1, 0, 2};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_knowledge);

        BackButtonHelper.setup(this, findViewById(R.id.btnBack));

        tvQuizStatus = findViewById(R.id.tvQuizStatus);
        tvKnowledgeBadge = findViewById(R.id.tvKnowledgeBadge);
        tvChallengeAccess = findViewById(R.id.tvChallengeAccess);

        // Knowledge Hub Article Feed
        setupArticleFeed();

        // Load previously saved quiz status
        loadQuizStatus();

        // Start Eco Quiz
        findViewById(R.id.btnStartQuiz).setOnClickListener(v -> {

            questionIndex = 0;
            score = 0;

            showQuestion();
        });
    }

    // FR5.2: Setup Knowledge Hub Article Feed
    private void setupArticleFeed() {

        RecyclerView rvArticles = findViewById(R.id.rvArticles);

        rvArticles.setLayoutManager(
                new LinearLayoutManager(this)
        );

        List<Article> articleList = new ArrayList<>();

        articleList.add(new Article(
                "Campus Solar Energy",
                "Learn how solar energy helps university campuses reduce fossil fuel usage.",
                "SDG 7 • Clean Energy",
                "Solar energy is a renewable energy source that converts sunlight into electricity using solar panels.\n\n" +
                        "University campuses can use solar energy to reduce dependence on fossil fuels and lower carbon emissions.\n\n" +
                        "Students can support clean energy by switching off unused lights and electrical devices.\n\n" +
                        "Related SDG: SDG 7 - Affordable and Clean Energy."
        ));

        articleList.add(new Article(
                "Zero-Waste Campus",
                "Discover ways to reduce single-use plastics and improve campus recycling.",
                "SDG 12 • Responsible Consumption",
                "A zero-waste campus aims to reduce the amount of waste sent to landfills.\n\n" +
                        "Students can contribute by bringing reusable bottles, avoiding single-use plastics and separating recyclable materials.\n\n" +
                        "Clean paper, aluminium cans and certain plastics can be recycled through suitable collection facilities.\n\n" +
                        "Related SDG: SDG 12 - Responsible Consumption and Production."
        ));

        articleList.add(new Article(
                "Protecting Campus Biodiversity",
                "Explore why trees, plants and wildlife are important for a healthy campus.",
                "SDG 15 • Life on Land",
                "Biodiversity helps maintain a healthy ecosystem.\n\n" +
                        "Protecting trees, plants and wildlife around campus supports cleaner air, healthier soil and a balanced environment.\n\n" +
                        "Students can help by protecting green spaces and avoiding activities that harm local wildlife.\n\n" +
                        "Related SDG: SDG 15 - Life on Land."
        ));

        articleList.add(new Article(
                "Climate Action Starts With Us",
                "Understand how small daily actions can help reduce climate change.",
                "SDG 13 • Climate Action",
                "Climate change affects people and ecosystems around the world.\n\n" +
                        "Students can take action by saving electricity, using public transport and reducing waste.\n\n" +
                        "Small everyday actions can contribute to a more sustainable future.\n\n" +
                        "Related SDG: SDG 13 - Climate Action."
        ));

        ArticleAdapter adapter = new ArticleAdapter(articleList);
        rvArticles.setAdapter(adapter);
    }

    // Load quiz status from Firestore
    private void loadQuizStatus() {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            return;
        }

        String uid = user.getUid();

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {

                    if (document.exists()) {

                        Boolean passed = document.getBoolean("quizPassed");

                        if (Boolean.TRUE.equals(passed)) {

                            updateQuizCompletedUI();

                        } else {

                            tvQuizStatus.setText("Status: Not Completed");

                            tvKnowledgeBadge.setText(
                                    "Eco Knowledge Beginner (Locked)"
                            );

                            tvChallengeAccess.setText(
                                    "🔒 Complete the quiz to unlock high-tier challenges"
                            );
                        }
                    }
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            this,
                            "Unable to load quiz status: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void updateQuizCompletedUI() {

        tvQuizStatus.setText("Status: Completed");

        tvKnowledgeBadge.setText(
                "🌍 Eco Knowledge Beginner (Unlocked)"
        );

        tvChallengeAccess.setText(
                "🔓 High-tier challenges: Quiz requirement met"
        );
    }

    // Display quiz questions
    private void showQuestion() {

        if (questionIndex >= questions.length) {
            showResult();
            return;
        }

        String[] options = answers[questionIndex];

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Question " + (questionIndex + 1) + " of 3")
                .setMessage(questions[questionIndex])
                .setCancelable(false)
                .setPositiveButton(options[0], null)
                .setNeutralButton(options[1], null)
                .setNegativeButton(options[2], null)
                .create();

        dialog.setOnShowListener(d -> {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {

                        dialog.dismiss();
                        answerSelected(0);
                    });

            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                    .setOnClickListener(v -> {

                        dialog.dismiss();
                        answerSelected(1);
                    });

            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                    .setOnClickListener(v -> {

                        dialog.dismiss();
                        answerSelected(2);
                    });
        });

        dialog.show();
    }

    private void answerSelected(int selected) {

        if (selected == correctAnswers[questionIndex]) {
            score++;
        }

        questionIndex++;
        showQuestion();
    }

    // Display quiz result
    private void showResult() {

        boolean passed = score >= 2;

        String message = "Your Score: " + score + "/3\n\n";

        if (passed) {

            message += "Congratulations! You passed the Eco Quiz.";

            updateQuizCompletedUI();

            saveQuizResult();

        } else {

            message += "Keep learning! Try again to unlock your badge.";

            tvQuizStatus.setText("Status: Try Again");
        }

        new AlertDialog.Builder(this)
                .setTitle(passed ? "Quiz Completed!" : "Quiz Result")
                .setMessage(message)
                .setPositiveButton("OK", (dialog, which) -> {
                    dialog.dismiss();
                })
                .show();
    }

    // FR5.1: Save quiz completion and badge to Firestore
    private void saveQuizResult() {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {

            Toast.makeText(
                    this,
                    "Please login first!",
                    Toast.LENGTH_LONG
            ).show();

            return;
        }

        String uid = user.getUid();

        Map<String, Object> updates = new HashMap<>();

        updates.put("quizPassed", true);

        updates.put(
                "badges",
                FieldValue.arrayUnion("Eco Knowledge Beginner")
        );

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .set(updates, SetOptions.merge())
                .addOnSuccessListener(unused -> {

                    tvQuizStatus.setText(
                            "Status: Completed (Saved)"
                    );

                    Toast.makeText(
                            this,
                            "Quiz result saved successfully!",
                            Toast.LENGTH_LONG
                    ).show();
                })
                .addOnFailureListener(e -> {

                    tvQuizStatus.setText(
                            "Status: Completed (Save failed)"
                    );

                    tvKnowledgeBadge.setText(
                            "Badge not saved: " + e.getMessage()
                    );

                    Toast.makeText(
                            this,
                            "Save failed: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }
}
