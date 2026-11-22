package tn.isims.tp.ecotrack.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.models.Report;

public class RecentReportAdapter extends RecyclerView.Adapter<RecentReportAdapter.VH> {

    public interface OnItemClick { void onClick(Report r); }

    private final List<Report> items;
    private final OnItemClick listener;

    public RecentReportAdapter(List<Report> items, OnItemClick listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_recent_report, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Report r = items.get(position);
        h.tvCategory.setText(r.category != null ? r.category : "Signalement");
        h.tvDescription.setText(r.description != null ? r.description : "");
        h.tvStatus.setText(r.getStatusLabel());

        int color;
        switch (r.status != null ? r.status : "SOUMIS") {
            case "EN_EXAMEN": color = 0xFFFFA000; break;
            case "EN_COURS": color = 0xFF1976D2; break;
            case "RESOLU": color = 0xFF2E7D32; break;
            default: color = 0xFF757575; break;
        }
        h.statusIndicator.setBackgroundColor(color);
        h.tvStatus.getBackground().setTint(color);

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onClick(r);
        });
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        View statusIndicator;
        TextView tvCategory, tvDescription, tvStatus;
        VH(@NonNull View v) {
            super(v);
            statusIndicator = v.findViewById(R.id.statusIndicator);
            tvCategory = v.findViewById(R.id.tvCategory);
            tvDescription = v.findViewById(R.id.tvDescription);
            tvStatus = v.findViewById(R.id.tvStatus);
        }
    }
}