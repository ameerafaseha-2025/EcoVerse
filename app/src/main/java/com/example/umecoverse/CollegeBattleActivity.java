package com.example.umecoverse;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

public class CollegeBattleActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_college_battle);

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
}
