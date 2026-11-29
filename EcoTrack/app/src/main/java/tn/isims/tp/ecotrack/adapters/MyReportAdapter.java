package tn.isims.tp.ecotrack.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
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

public class MyReportAdapter
        extends RecyclerView.Adapter<MyReportAdapter.VH> {

    public interface OnItemClick {
        void onClick(Report report);
    }

    private final List<Report> items;
    private final OnItemClick listener;

    public MyReportAdapter(List<Report> items, OnItemClick listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_my_report, parent, false);

        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {

        Report report = items.get(position);

        // CATEGORY
        holder.tvCategory.setText(
                report.category != null
                        ? report.category
                        : "Signalement"
        );

        // DESCRIPTION
        holder.tvDescription.setText(
                report.description != null
                        ? report.description
                        : ""
        );

        // PHOTO
        if (report.photoUrl != null && !report.photoUrl.trim().isEmpty()) {

            holder.ivPhoto.setVisibility(View.VISIBLE);
            holder.photoPlaceholder.setVisibility(View.GONE);

            Glide.with(holder.ivPhoto)
                    .load(report.photoUrl)
                    .centerCrop()
                    .placeholder(R.color.green_light)
                    .error(R.color.green_light)
                    .into(holder.ivPhoto);

        } else {

            Glide.with(holder.ivPhoto).clear(holder.ivPhoto);

            holder.ivPhoto.setVisibility(View.GONE);
            holder.photoPlaceholder.setVisibility(View.VISIBLE);
        }

        // DATE
        if (report.createdAtMillis > 0) {

            SimpleDateFormat sdf = new SimpleDateFormat(
                    "dd MMM yyyy, HH:mm",
                    Locale.FRENCH
            );

            holder.tvDate.setText(
                    sdf.format(new Date(report.createdAtMillis))
            );

        } else {
            holder.tvDate.setText("Date non disponible");
        }

        // STATUS
        String status = report.status != null
                ? report.status
                : "SOUMIS";

        holder.tvStatus.setText(report.getStatusLabel().toUpperCase(Locale.getDefault()));

        switch (status) {

            case "EN_EXAMEN":
                holder.tvStatus.setBackgroundResource(
                        R.drawable.bg_status_en_examen
                );
                break;

            case "EN_COURS":
                holder.tvStatus.setBackgroundResource(
                        R.drawable.bg_status_en_cours
                );
                break;

            case "RESOLU":
                holder.tvStatus.setBackgroundResource(
                        R.drawable.bg_status_resolu
                );
                break;

            default:
                holder.tvStatus.setBackgroundResource(
                        R.drawable.bg_status_soumis
                );
                break;
        }

        // CLICK ANIMATION
        holder.itemView.setOnClickListener(v -> {

            v.animate()
                    .scaleX(0.98f)
                    .scaleY(0.98f)
                    .setDuration(90)
                    .withEndAction(() -> {

                        v.animate()
                                .scaleX(1f)
                                .scaleY(1f)
                                .setDuration(120)
                                .setInterpolator(
                                        new DecelerateInterpolator()
                                )
                                .start();

                        if (listener != null) {
                            listener.onClick(report);
                        }
                    })
                    .start();
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {

        ImageView ivPhoto;
        View photoPlaceholder;

        TextView tvCategory;
        TextView tvStatus;
        TextView tvDescription;
        TextView tvDate;

        VH(@NonNull View view) {
            super(view);

            ivPhoto = view.findViewById(R.id.ivPhoto);
            photoPlaceholder = view.findViewById(R.id.photoPlaceholder);

            tvCategory = view.findViewById(R.id.tvCategory);
            tvStatus = view.findViewById(R.id.tvStatus);
            tvDescription = view.findViewById(R.id.tvDescription);
            tvDate = view.findViewById(R.id.tvDate);
        }
    }
}