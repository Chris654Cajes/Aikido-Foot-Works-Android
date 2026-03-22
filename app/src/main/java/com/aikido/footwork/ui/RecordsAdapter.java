package com.aikido.footwork.ui;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.aikido.footwork.R;
import com.aikido.footwork.detection.FootworkAnalyzer;
import com.aikido.footwork.model.SessionRecord;

import java.util.List;

public class RecordsAdapter extends RecyclerView.Adapter<RecordsAdapter.VH> {

    private List<SessionRecord> records;

    public RecordsAdapter(List<SessionRecord> records) {
        this.records = records;
    }

    public void setRecords(List<SessionRecord> records) {
        this.records = records;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
            .inflate(R.layout.item_record, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        SessionRecord r = records.get(position);
        h.bind(r);
    }

    @Override
    public int getItemCount() {
        return records.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvFootworkType, tvStatusBadge, tvDatetime;
        TextView tvScore, tvFeetLegs, tvRelaxation, tvTension, tvDuration;

        VH(View v) {
            super(v);
            tvFootworkType = v.findViewById(R.id.tvFootworkType);
            tvStatusBadge  = v.findViewById(R.id.tvStatusBadge);
            tvDatetime     = v.findViewById(R.id.tvDatetime);
            tvScore        = v.findViewById(R.id.tvScore);
            tvFeetLegs     = v.findViewById(R.id.tvFeetLegs);
            tvRelaxation   = v.findViewById(R.id.tvRelaxation);
            tvTension      = v.findViewById(R.id.tvTension);
            tvDuration     = v.findViewById(R.id.tvDuration);
        }

        void bind(SessionRecord r) {
            tvFootworkType.setText(r.footworkType);
            tvDatetime.setText(r.datetime);
            tvScore.setText(String.valueOf(r.score));
            tvFeetLegs.setText(String.format("%.0f%%", r.feetLegsPct));
            tvRelaxation.setText(String.format("%.0f%%", r.relaxationPct));
            tvTension.setText(String.format("%.0f%%", r.tensionPct));
            tvDuration.setText("Duration: " + r.durationSec + "s");

            // Score color
            int scoreColor;
            if (r.score >= 80)      scoreColor = itemView.getContext().getColor(R.color.indigo_300);
            else if (r.score >= 60) scoreColor = itemView.getContext().getColor(R.color.status_relaxed);
            else if (r.score >= 40) scoreColor = itemView.getContext().getColor(R.color.status_moderate);
            else                    scoreColor = itemView.getContext().getColor(R.color.status_tense);
            tvScore.setTextColor(scoreColor);

            // Status badge colors
            int statusColor, statusBg;
            String statusText;
            switch (r.status) {
                case FootworkAnalyzer.STATUS_RELAXED:
                    statusColor = itemView.getContext().getColor(R.color.status_relaxed);
                    statusBg    = itemView.getContext().getColor(R.color.status_relaxed_bg);
                    statusText  = "RELAXED";
                    break;
                case FootworkAnalyzer.STATUS_TENSE:
                    statusColor = itemView.getContext().getColor(R.color.status_tense);
                    statusBg    = itemView.getContext().getColor(R.color.status_tense_bg);
                    statusText  = "TENSE";
                    break;
                default:
                    statusColor = itemView.getContext().getColor(R.color.status_moderate);
                    statusBg    = itemView.getContext().getColor(R.color.status_moderate_bg);
                    statusText  = "MODERATE";
                    break;
            }

            tvStatusBadge.setText(statusText);
            tvStatusBadge.setTextColor(statusColor);
            tvStatusBadge.setBackgroundTintList(ColorStateList.valueOf(statusBg));

            // Relaxation text color
            tvRelaxation.setTextColor(statusColor);
        }
    }
}
