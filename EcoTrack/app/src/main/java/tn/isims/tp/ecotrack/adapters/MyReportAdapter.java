package tn.isims.tp.ecotrack.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.models.Report;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MyReportAdapter extends RecyclerView.Adapter<MyReportAdapter.VH> {

    public interface OnItemClick { void onClick(Report r); }

    private final List<Report> items;
    private final OnItemClick listener;

    public MyReportAdapter(List<Report> items, OnItemClick listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_my_report, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Report r = items.get(position);
        h.tvCategory.setText(r.category != null ? r.category : "Signalement");
        h.tvDescription.setText(r.description != null ? r.description : "");

        // Photo
        if (r.photoUrl != null && !r.photoUrl.isEmpty()) {
            h.ivPhoto.setVisibility(View.VISIBLE);
            Glide.with(h.ivPhoto).load(r.photoUrl).centerCrop().into(h.ivPhoto);
        } else {
            h.ivPhoto.setVisibility(View.GONE);
        }

        // Date
        if (r.createdAtMillis > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.FRENCH);
            h.tvDate.setText(sdf.format(new Date(r.createdAtMillis)));
        }

        // Statut
        String status = r.status != null ? r.status : "SOUMIS";
        h.tvStatus.setText(r.getStatusLabel().toUpperCase());
        switch (status) {
            case "EN_EXAMEN":
                h.tvStatus.setBackgroundResource(R.drawable.bg_status_en_examen); break;
            case "EN_COURS":
                h.tvStatus.setBackgroundResource(R.drawable.bg_status_en_cours); break;
            case "RESOLU":
                h.tvStatus.setBackgroundResource(R.drawable.bg_status_resolu); break;
            default:
                h.tvStatus.setBackgroundResource(R.drawable.bg_status_soumis); break;
        }

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onClick(r);
        });
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        ImageView ivPhoto;
        TextView tvCategory, tvStatus, tvDescription, tvDate;
        VH(@NonNull View v) {
            super(v);
            ivPhoto = v.findViewById(R.id.ivPhoto);
            tvCategory = v.findViewById(R.id.tvCategory);
            tvStatus = v.findViewById(R.id.tvStatus);
            tvDescription = v.findViewById(R.id.tvDescription);
            tvDate = v.findViewById(R.id.tvDate);
        }
    }
}