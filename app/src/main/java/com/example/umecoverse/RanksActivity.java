package com.example.umecoverse;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Ranks screen: shows the signed-in user's own rank and the top
 * individual Eco Warriors, live from the leaderboard collection
 * (mirrored from users/{uid} ecoPoints by the reward transactions).
 */
public class RanksActivity extends AppCompatActivity {

    private static final int TOP_COUNT = 10;

    private FirebaseFirestore db;

    private TextView tvMyRank;
    private TextView tvMyRankPoints;
    private LinearLayout leaderboardContainer;
    private TextView tvEmptyLeaderboard;

    private ListenerRegistration ranksListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ranks);

        BackButtonHelper.setup(this, findViewById(R.id.btnBack));
        BottomNavHelper.setup(this);

        db = FirebaseFirestore.getInstance();

        tvMyRank = findViewById(R.id.tvMyRank);
        tvMyRankPoints = findViewById(R.id.tvMyRankPoints);
        leaderboardContainer = findViewById(R.id.leaderboardContainer);
        tvEmptyLeaderboard = findViewById(R.id.tvEmptyLeaderboard);

        startLiveRanks();
    }

    private void startLiveRanks() {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            Toast.makeText(this, "Please login first", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        final String myUid = user.getUid();

        ranksListener = db.collection("leaderboard")
                .addSnapshotListener((snapshot, error) -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (error != null) {
                        Toast.makeText(this,
                                "Unable to sync ranks.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (snapshot == null) {
                        return;
                    }

                    List<DocumentSnapshot> ranked =
                            new ArrayList<>(snapshot.getDocuments());

                    // Highest ecoPoints first; ties broken by name
                    ranked.sort((a, b) -> {
                        long pa = a.getLong("ecoPoints") != null
                                ? a.getLong("ecoPoints") : 0;
                        long pb = b.getLong("ecoPoints") != null
                                ? b.getLong("ecoPoints") : 0;
                        if (pa != pb) {
                            return Long.compare(pb, pa);
                        }
                        String na = a.getString("name");
                        String nb = b.getString("name");
                        return (na == null ? "" : na)
                                .compareTo(nb == null ? "" : nb);
                    });

                    renderMyRank(ranked, myUid);
                    renderTopList(ranked);
                });
    }

    private void renderMyRank(List<DocumentSnapshot> ranked, String myUid) {

        for (int i = 0; i < ranked.size(); i++) {

            DocumentSnapshot doc = ranked.get(i);

            if (myUid.equals(doc.getId())) {

                long points = doc.getLong("ecoPoints") != null
                        ? doc.getLong("ecoPoints") : 0;

                tvMyRank.setText("#" + (i + 1));
                tvMyRankPoints.setText(
                        String.format(Locale.US, "%,d EP", points)
                );
                return;
            }
        }

        // Not on the leaderboard yet — no scans/challenges recorded
        tvMyRank.setText("# -");
        tvMyRankPoints.setText("0 EP");
    }

    private void renderTopList(List<DocumentSnapshot> ranked) {

        leaderboardContainer.removeAllViews();

        if (ranked.isEmpty()) {
            tvEmptyLeaderboard.setVisibility(View.VISIBLE);
            return;
        }

        tvEmptyLeaderboard.setVisibility(View.GONE);

        int shown = Math.min(TOP_COUNT, ranked.size());

        for (int i = 0; i < shown; i++) {

            DocumentSnapshot doc = ranked.get(i);

            String name = doc.getString("name");
            if (name == null || name.trim().isEmpty()) {
                name = "Eco Warrior";
            }

            long points = doc.getLong("ecoPoints") != null
                    ? doc.getLong("ecoPoints") : 0;

            leaderboardContainer.addView(
                    buildRankRow(i + 1, name, points, doc.getId())
            );
        }
    }

    private TextView buildRankRow(int rank, String name,
                                  long points, String docId) {

        String medal = rank <= 3
                ? new String[]{"🥇", "🥈", "🥉"}[rank - 1]
                : "#" + rank;

        TextView row = new TextView(this);
        row.setText(String.format(
                Locale.US, "%s  %s     %,d EP", medal, name, points
        ));
        row.setTextSize(15);
        row.setTextColor(0xFF28572D);
        row.setPadding(0, 14, 0, 14);
        row.setGravity(Gravity.START);

        // Highlight the signed-in user's own row
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null && user.getUid().equals(docId)) {
            row.setText(row.getText() + "  (You)");
            row.setTextColor(0xFF456B47);
            row.setTypeface(null, android.graphics.Typeface.BOLD);
        }

        return row;
    }

    @Override
    protected void onDestroy() {

        if (ranksListener != null) {
            ranksListener.remove();
            ranksListener = null;
        }

        super.onDestroy();
    }
}
