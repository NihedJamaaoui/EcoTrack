package tn.isims.tp.ecotrack.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.models.Report;
import tn.isims.tp.ecotrack.utils.StatusUtils;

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
        Context ctx = h.itemView.getContext();

        h.tvCategory.setText(r.category != null ? r.category : ctx.getString(R.string.report_default_title));

        // Si le modérateur a envoyé un retour non lu, on le signale directement dans la carte
        if (r.hasUnreadFeedback()) {
            h.tvDescription.setText(ctx.getString(R.string.feedback_new_badge));
            h.tvDescription.setTextColor(ContextCompat.getColor(ctx, R.color.green_primary));
        } else {
            h.tvDescription.setText(r.description != null ? r.description : "");
            h.tvDescription.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));
        }

        h.tvStatus.setText(StatusUtils.label(ctx, r.status));
        int color = ContextCompat.getColor(ctx, StatusUtils.colorRes(r.status));
        h.statusIndicator.setBackgroundColor(color);
        if (h.tvStatus.getBackground() != null) {
            h.tvStatus.getBackground().mutate().setTint(color);
        }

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
