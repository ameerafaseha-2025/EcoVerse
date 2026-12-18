package com.example.umecoverse;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CollegeBattleActivity extends AppCompatActivity {

    private static final String[] RANK_EMOJIS = {"🥇", "🥈", "🥉"};

    private FirebaseFirestore db;
    private ListenerRegistration leaderboardListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_college_battle);

        BackButtonHelper.setup(this, findViewById(R.id.btnBack));

        db = FirebaseFirestore.getInstance();

        View.OnClickListener openMap = v -> startActivity(
                new Intent(CollegeBattleActivity.this, CollegeMapActivity.class)
        );

        findViewById(R.id.btnViewCollegeMap).setOnClickListener(openMap);
        findViewById(R.id.layoutCollegeMap).setOnClickListener(openMap);

        findViewById(R.id.btnCreateChallenge).setOnClickListener(v ->
                startActivity(new Intent(
                        CollegeBattleActivity.this,
                        CreateChallengeActivity.class
                ))
        );
    }

    @Override
    protected void onStart() {
        super.onStart();
        startLiveLeaderboard();
    }

    @Override
    protected void onStop() {
        if (leaderboardListener != null) {
            leaderboardListener.remove();
            leaderboardListener = null;
        }
        super.onStop();
    }

    private static class CollegeTotals {
        final String college;
        long ecoPoints = 0;
        double carbonSaved = 0;

        CollegeTotals(String college) {
            this.college = college;
        }
    }

    private void startLiveLeaderboard() {
        if (leaderboardListener != null) {
            leaderboardListener.remove();
        }

        leaderboardListener = db.collection("leaderboard")
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        Toast.makeText(
                                CollegeBattleActivity.this,
                                "Unable to sync live leaderboard.",
                                Toast.LENGTH_SHORT
                        ).show();
                        return;
                    }

                    if (snapshot == null) {
                        return;
                    }

                    Map<String, CollegeTotals> totalsByCollege = new HashMap<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        String college = doc.getString("college");
                        if (college == null || college.trim().isEmpty()
                                || "Not specified".equals(college)) {
                            continue;
                        }
                        CollegeTotals totals = totalsByCollege.computeIfAbsent(
                                college, CollegeTotals::new
                        );

                        Long points = doc.getLong("ecoPoints");
                        if (points != null) {
                            totals.ecoPoints += points;
                        }

                        Double carbon = doc.getDouble("carbonSaved");
                        if (carbon == null) {
                            Long carbonLong = doc.getLong("carbonSaved");
                            carbon = carbonLong != null ? carbonLong.doubleValue() : 0.0;
                        }
                        totals.carbonSaved += carbon;
                    }

                    List<CollegeTotals> ranked = new ArrayList<>(totalsByCollege.values());
                    ranked.sort((a, b) -> Long.compare(b.ecoPoints, a.ecoPoints));

                    double totalCarbon = 0;
                    for (CollegeTotals totals : ranked) {
                        totalCarbon += totals.carbonSaved;
                    }

                    TextView tvTotalCarbon = findViewById(R.id.tvTotalCarbon);
                    tvTotalCarbon.setText(String.format(
                            Locale.US, "%.1f kg CO₂", totalCarbon
                    ));

                    for (int i = 0; i < 3; i++) {
                        int rank = i + 1;
                        TextView tvRank = findViewById(
                                getResources().getIdentifier(
                                        "tvRank" + rank, "id", getPackageName()
                                )
                        );
                        TextView tvCarbon = findViewById(
                                getResources().getIdentifier(
                                        "tvCarbonRank" + rank, "id", getPackageName()
                                )
                        );
                        ProgressBar progress = findViewById(
                                getResources().getIdentifier(
                                        "progressRank" + rank, "id", getPackageName()
                                )
                        );

                        if (i < ranked.size()) {
                            CollegeTotals totals = ranked.get(i);
                            tvRank.setText(String.format(
                                    Locale.US, "%s %s     %,d EP",
                                    RANK_EMOJIS[i], totals.college, totals.ecoPoints
                            ));
                            tvCarbon.setText(String.format(
                                    Locale.US, "%.1f kg CO₂ saved", totals.carbonSaved
                            ));
                            long topPoints = ranked.get(0).ecoPoints;
                            int progressValue = topPoints > 0
                                    ? (int) (totals.ecoPoints * 100 / topPoints)
                                    : 0;
                            progress.setProgress(Math.max(progressValue, 1));
                        } else {
                            tvRank.setText(RANK_EMOJIS[i] + " —");
                            tvCarbon.setText("No data yet");
                            progress.setProgress(0);
                        }
                    }
                });
    }
}