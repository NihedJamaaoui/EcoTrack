package tn.isims.tp.ecotrack.adapters;

import android.content.Context;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.List;

import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.models.Report;
import tn.isims.tp.ecotrack.utils.StatusUtils;

/**
 * Ligne de signalement moderne (photo, catégorie, statut, description, date relative).
 * Utilisée par la liste du modérateur, ses derniers signalements et la liste « Communauté » du résident.
 */
public class ReportRowAdapter extends RecyclerView.Adapter<ReportRowAdapter.VH> {

    public interface OnClick { void onClick(Report report); }

    private final List<Report> items;
    private final OnClick listener;
    private final boolean moderatorLabels;

    public ReportRowAdapter(List<Report> items, boolean moderatorLabels, OnClick listener) {
        this.items = items;
        this.listener = listener;
        this.moderatorLabels = moderatorLabels;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_mod_report, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Report r = items.get(position);
        bind(h.itemView, r, moderatorLabels);
        h.itemView.setOnClickListener(v -> { if (listener != null) listener.onClick(r); });
    }

    @Override
    public int getItemCount() { return items.size(); }

    /** Remplit une vue item_mod_report (réutilisable hors RecyclerView). */
    public static void bind(View row, Report r, boolean moderatorLabels) {
        Context ctx = row.getContext();
        ImageView thumb = row.findViewById(R.id.ivReportThumb);
        View placeholder = row.findViewById(R.id.ivReportThumbPlaceholder);
        TextView category = row.findViewById(R.id.tvReportCategory);
        TextView status = row.findViewById(R.id.tvReportStatus);
        TextView description = row.findViewById(R.id.tvReportDescription);
        TextView meta = row.findViewById(R.id.tvReportMeta);

        category.setText(r.category != null && !r.category.trim().isEmpty()
                ? r.category : ctx.getString(R.string.report_default_title));
        description.setText(r.description != null && !r.description.trim().isEmpty()
                ? r.description : ctx.getString(R.string.no_description_available));

        status.setText(moderatorLabels ? StatusUtils.moderatorLabel(ctx, r.status) : StatusUtils.label(ctx, r.status));
        status.setBackgroundResource(StatusUtils.backgroundRes(r.status));
        status.setTextColor(ContextCompat.getColor(ctx, StatusUtils.colorRes(r.status)));

        if (r.photoUrl != null && !r.photoUrl.trim().isEmpty()) {
            placeholder.setVisibility(View.GONE);
            Glide.with(ctx).load(r.photoUrl).centerCrop().into(thumb);
        } else {
            Glide.with(ctx).clear(thumb);
            thumb.setImageDrawable(null);
            placeholder.setVisibility(View.VISIBLE);
        }

        String when = r.createdAtMillis > 0
                ? DateUtils.getRelativeTimeSpanString(r.createdAtMillis, System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS).toString()
                : ctx.getString(R.string.date_unavailable);
        if (moderatorLabels && Boolean.TRUE.equals(r.hasFeedback)) {
            when = when + "  ·  " + ctx.getString(R.string.mod_feedback_sent_badge);
        }
        if (moderatorLabels && Boolean.TRUE.equals(r.editedByResident)) {
            when = when + "  ·  " + ctx.getString(R.string.report_edited_badge);
        }
        if (r.location != null) when = "📍 " + when;
        meta.setText(when);
    }

    static class VH extends RecyclerView.ViewHolder {
        VH(@NonNull View v) { super(v); }
    }
}
