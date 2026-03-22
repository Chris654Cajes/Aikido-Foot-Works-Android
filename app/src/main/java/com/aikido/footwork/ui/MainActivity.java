package com.aikido.footwork.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.card.MaterialCardView;

import com.aikido.footwork.R;
import com.aikido.footwork.db.DatabaseHelper;
import com.aikido.footwork.detection.FootworkAnalyzer;
import com.aikido.footwork.model.SessionRecord;
import com.google.android.material.button.MaterialButton;

import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final String[] FOOTWORK_NAMES = {
            FootworkAnalyzer.FOOTWORK_TSUGI_ASHI,
            FootworkAnalyzer.FOOTWORK_AYUMI_ASHI,
            FootworkAnalyzer.FOOTWORK_OKURI_ASHI,
            FootworkAnalyzer.FOOTWORK_TENKAN,
            FootworkAnalyzer.FOOTWORK_IRIMI_TENKAN,
            FootworkAnalyzer.FOOTWORK_TENSHIN,
            FootworkAnalyzer.FOOTWORK_TENKAI,
            FootworkAnalyzer.FOOTWORK_KOSA_ASHI
    };

    private static final String[] FOOTWORK_DESC = {
            "Shuffling Step — back foot meets front before forward movement",
            "Walking Step — natural alternating rear-to-front motion",
            "Sliding Foot — maintain distance, one foot follows the other",
            "Turning — 180° pivot, back foot sweeps in circular motion",
            "Entering & Turning — irimi entry combined with tenkan pivot",
            "Retreating — diagonal retreat off the line of attack",
            "Pivoting — stationary 180° pivot on balls of the feet",
            "Cross Step — one foot crosses over the other off-line"
    };

    // Japanese kanji/characters for visual flair
    private static final String[] FOOTWORK_KANJI = {
            "継", "歩", "送", "転", "入転", "転身", "転回", "交"
    };

    private int selectedIndex = 0;
    private DatabaseHelper db;

    private android.widget.LinearLayout llFootworkCards;
    private TextView tvSelectedName, tvSelectedDesc;
    private TextView tvTotalSessions, tvBestScore, tvAvgRelax;
    private MaterialButton btnBeginTraining, btnViewRecords;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        db = new DatabaseHelper(this);

        llFootworkCards   = findViewById(R.id.llFootworkCards);
        tvSelectedName    = findViewById(R.id.tvSelectedName);
        tvSelectedDesc    = findViewById(R.id.tvSelectedDesc);
        tvTotalSessions   = findViewById(R.id.tvTotalSessions);
        tvBestScore       = findViewById(R.id.tvBestScore);
        tvAvgRelax        = findViewById(R.id.tvAvgRelax);
        btnBeginTraining  = findViewById(R.id.btnBeginTraining);
        btnViewRecords    = findViewById(R.id.btnViewRecords);

        buildFootworkCards();
        selectCard(0);

        btnBeginTraining.setOnClickListener(v -> {
            Intent intent = new Intent(this, DetectionActivity.class);
            intent.putExtra(DetectionActivity.EXTRA_FOOTWORK, FOOTWORK_NAMES[selectedIndex]);
            startActivity(intent);
        });

        btnViewRecords.setOnClickListener(v ->
                startActivity(new Intent(this, RecordsActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStats();
    }

    private void buildFootworkCards() {
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < FOOTWORK_NAMES.length; i++) {
            final int idx = i;
            View card = inflater.inflate(R.layout.item_footwork_card, llFootworkCards, false);

            TextView tvKanji      = card.findViewById(R.id.tvJapaneseChar);
            TextView tvName       = card.findViewById(R.id.tvFootworkCardName);
            MaterialCardView cv   = card.findViewById(R.id.cardFootwork);

            tvKanji.setText(FOOTWORK_KANJI[i]);
            tvName.setText(FOOTWORK_NAMES[i]);

            cv.setOnClickListener(v -> selectCard(idx));
            llFootworkCards.addView(card);
        }
    }

    private void selectCard(int idx) {
        selectedIndex = idx;
        tvSelectedName.setText(FOOTWORK_NAMES[idx]);
        tvSelectedDesc.setText(FOOTWORK_DESC[idx]);

        // Update card stroke colors to show selection
        for (int i = 0; i < llFootworkCards.getChildCount(); i++) {
            View child = llFootworkCards.getChildAt(i);
            MaterialCardView cv = child.findViewById(R.id.cardFootwork);
            TextView kanji = child.findViewById(R.id.tvJapaneseChar);
            if (cv == null) continue;
            if (i == idx) {
                cv.setStrokeColor(getColor(R.color.indigo_500));
                cv.setStrokeWidth(2);
                kanji.setTextColor(getColor(R.color.indigo_300));
            } else {
                cv.setStrokeColor(getColor(R.color.indigo_900));
                cv.setStrokeWidth(1);
                kanji.setTextColor(getColor(R.color.gray_600));
            }
        }
    }

    private void refreshStats() {
        int total = db.getTotalCount();
        tvTotalSessions.setText(String.valueOf(total));

        List<SessionRecord> all = db.getSessions(null, null);
        if (all.isEmpty()) {
            tvBestScore.setText("—");
            tvAvgRelax.setText("—");
        } else {
            int best = 0;
            float totalRelax = 0;
            for (SessionRecord r : all) {
                if (r.score > best) best = r.score;
                totalRelax += r.relaxationPct;
            }
            tvBestScore.setText(String.valueOf(best));
            tvAvgRelax.setText(String.format("%.0f%%", totalRelax / all.size()));
        }
    }
}