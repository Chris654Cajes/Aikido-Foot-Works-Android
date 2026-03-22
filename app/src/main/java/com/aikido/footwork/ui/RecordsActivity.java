package com.aikido.footwork.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aikido.footwork.R;
import com.aikido.footwork.db.DatabaseHelper;
import com.aikido.footwork.model.SessionRecord;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.List;

public class RecordsActivity extends AppCompatActivity {

    private DatabaseHelper db;
    private RecordsAdapter adapter;

    private RecyclerView rvRecords;
    private LinearLayout layoutEmpty;
    private TextView tvRecordCount;

    // Filter state
    private String currentSort  = DatabaseHelper.COL_DATETIME + " DESC";
    private String currentStatus = null; // null = all

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_records);

        db = new DatabaseHelper(this);

        rvRecords      = findViewById(R.id.rvRecords);
        layoutEmpty    = findViewById(R.id.layoutEmpty);
        tvRecordCount  = findViewById(R.id.tvRecordCount);

        rvRecords.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RecordsAdapter(db.getSessions(currentSort, currentStatus));
        rvRecords.setAdapter(adapter);

        setupChips();
        updateEmpty();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnClearAll).setOnClickListener(v -> confirmClearAll());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadRecords();
    }

    private void setupChips() {
        // --- Sort chips ---
        ChipGroup sortGroup = findViewById(R.id.chipGroupSort);
        sortGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipSortDate) {
                currentSort = DatabaseHelper.COL_DATETIME + " DESC";
            } else if (id == R.id.chipSortScore) {
                currentSort = DatabaseHelper.COL_SCORE + " DESC";
            } else if (id == R.id.chipSortRelax) {
                currentSort = DatabaseHelper.COL_RELAXATION_PCT + " DESC";
            } else if (id == R.id.chipSortFeet) {
                currentSort = DatabaseHelper.COL_FEET_LEGS_PCT + " DESC";
            }
            loadRecords();
        });

        // --- Status filter chips ---
        ChipGroup statusGroup = findViewById(R.id.chipGroupStatus);
        statusGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty() || checkedIds.contains(R.id.chipAll)) {
                currentStatus = null;
            } else {
                int id = checkedIds.get(0);
                if (id == R.id.chipRelaxed)   currentStatus = "RELAXED";
                else if (id == R.id.chipModerate) currentStatus = "MODERATE";
                else if (id == R.id.chipTense)    currentStatus = "TENSE";
                else currentStatus = null;
            }
            loadRecords();
        });

        // Reset filter
        findViewById(R.id.btnResetFilter).setOnClickListener(v -> resetFilters());
    }

    private void resetFilters() {
        currentSort = DatabaseHelper.COL_DATETIME + " DESC";
        currentStatus = null;

        ChipGroup sortGroup   = findViewById(R.id.chipGroupSort);
        ChipGroup statusGroup = findViewById(R.id.chipGroupStatus);

        // Re-check defaults
        Chip dateChip = findViewById(R.id.chipSortDate);
        Chip allChip  = findViewById(R.id.chipAll);
        dateChip.setChecked(true);
        allChip.setChecked(true);

        // Uncheck others
        for (int i = 0; i < sortGroup.getChildCount(); i++) {
            Chip c = (Chip) sortGroup.getChildAt(i);
            if (c.getId() != R.id.chipSortDate) c.setChecked(false);
        }
        for (int i = 0; i < statusGroup.getChildCount(); i++) {
            Chip c = (Chip) statusGroup.getChildAt(i);
            if (c.getId() != R.id.chipAll) c.setChecked(false);
        }

        loadRecords();
    }

    private void loadRecords() {
        List<SessionRecord> records = db.getSessions(currentSort, currentStatus);
        adapter.setRecords(records);

        int count = records.size();
        tvRecordCount.setText(count + (count == 1 ? " record" : " records"));
        updateEmpty();
    }

    private void updateEmpty() {
        boolean empty = adapter.getItemCount() == 0;
        rvRecords.setVisibility(empty ? View.GONE : View.VISIBLE);
        layoutEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void confirmClearAll() {
        new AlertDialog.Builder(this)
            .setTitle("Clear All Records")
            .setMessage("This will permanently delete all session records. Continue?")
            .setPositiveButton("Clear All", (d, w) -> {
                db.clearAll();
                loadRecords();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }
}
