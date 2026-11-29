
package tn.isims.tp.ecotrack.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.models.Report;

public class ModeratorReportAdapter
        extends RecyclerView.Adapter<ModeratorReportAdapter.VH> {

    // =========================================================
    // CLICK LISTENER
    // =========================================================

    public interface OnReportClickListener {
        void onClick(Report report);
    }

    // =========================================================
    // DATA
    // =========================================================

    private final List<Report> originalItems = new ArrayList<>();
    private final List<Report> filteredItems = new ArrayList<>();

    private final OnReportClickListener listener;

    // =========================================================
    // FILTERS
    // =========================================================

    private String searchQuery = "";

    private String selectedStatus = "TOUS";

    private String selectedCategory = "TOUTES";

    private String selectedDate = "TOUTES";

    private String selectedSort = "RECENTS";

    // =========================================================
    // CONSTRUCTOR
    // =========================================================

    public ModeratorReportAdapter(
            List<Report> items,
            OnReportClickListener listener) {

        this.listener = listener;

        if (items != null) {
            originalItems.addAll(items);
        }

        applyFilters();
    }

    // =========================================================
    // CREATE VIEW HOLDER
    // =========================================================

    @NonNull
    @Override
    public VH onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_report_moderator, parent, false);

        return new VH(view);
    }

    // =========================================================
    // BIND VIEW HOLDER
    // =========================================================

    @Override
    public void onBindViewHolder(
            @NonNull VH holder,
            int position) {

        Report report = filteredItems.get(position);

        // -----------------------------------------------------
        // CATEGORY
        // -----------------------------------------------------

        holder.tvCategory.setText(
                report.category != null
                        && !report.category.trim().isEmpty()
                        ? report.category
                        : "Signalement"
        );

        // -----------------------------------------------------
        // DESCRIPTION
        // -----------------------------------------------------

        holder.tvDescription.setText(
                report.description != null
                        && !report.description.trim().isEmpty()
                        ? report.description
                        : "Aucune description"
        );

        // -----------------------------------------------------
        // PHOTO
        // -----------------------------------------------------

        if (report.photoUrl != null
                && !report.photoUrl.trim().isEmpty()) {

            holder.ivPhoto.setVisibility(View.VISIBLE);

            Glide.with(holder.ivPhoto)
                    .load(report.photoUrl)
                    .centerCrop()
                    .placeholder(R.color.mod_placeholder)
                    .error(R.color.mod_placeholder)
                    .into(holder.ivPhoto);

        } else {

            holder.ivPhoto.setVisibility(View.GONE);

            Glide.with(holder.ivPhoto)
                    .clear(holder.ivPhoto);
        }

        // -----------------------------------------------------
        // DATE
        // -----------------------------------------------------

        if (report.createdAtMillis > 0) {

            SimpleDateFormat sdf =
                    new SimpleDateFormat(
                            "dd MMM yyyy, HH:mm",
                            Locale.FRENCH
                    );

            holder.tvDate.setText(
                    sdf.format(new Date(report.createdAtMillis))
            );

        } else {

            holder.tvDate.setText("Date inconnue");
        }

        // -----------------------------------------------------
        // STATUS
        // -----------------------------------------------------

        String status = normalizeStatus(report.status);

        holder.tvStatus.setText(
                report.getStatusLabel().toUpperCase(Locale.FRENCH)
        );

        // -----------------------------------------------------
        // STATUS BACKGROUND + TEXT + INDICATOR COLOR
        // -----------------------------------------------------

        int statusColor;

        switch (status) {

            case "EN_EXAMEN":

                holder.tvStatus.setBackgroundResource(
                        R.drawable.bg_status_en_examen
                );

                statusColor = ContextCompat.getColor(
                        holder.itemView.getContext(),
                        R.color.status_review
                );
                break;

            case "EN_COURS":

                holder.tvStatus.setBackgroundResource(
                        R.drawable.bg_status_en_cours
                );

                statusColor = ContextCompat.getColor(
                        holder.itemView.getContext(),
                        R.color.status_progress
                );
                break;

            case "RESOLU":

                holder.tvStatus.setBackgroundResource(
                        R.drawable.bg_status_resolu
                );

                statusColor = ContextCompat.getColor(
                        holder.itemView.getContext(),
                        R.color.status_resolved
                );
                break;

            default: // SOUMIS

                holder.tvStatus.setBackgroundResource(
                        R.drawable.bg_status_soumis
                );

                statusColor = ContextCompat.getColor(
                        holder.itemView.getContext(),
                        R.color.status_submitted
                );
                break;
        }

        // Badge text color
        holder.tvStatus.setTextColor(statusColor);

        // Vertical indicator color
        holder.statusIndicator.setBackgroundColor(statusColor);

        // -----------------------------------------------------
        // CLICK ON CARD
        // -----------------------------------------------------

        holder.itemView.setOnClickListener(v -> {

            if (listener != null) {
                listener.onClick(report);
            }
        });

        // -----------------------------------------------------
        // CLICK ON CONSULT BUTTON
        // -----------------------------------------------------

        holder.tvConsult.setOnClickListener(v -> {

            if (listener != null) {
                listener.onClick(report);
            }
        });
    }

    // =========================================================
    // ITEM COUNT
    // =========================================================

    @Override
    public int getItemCount() {
        return filteredItems.size();
    }

    // =========================================================
    // UPDATE DATA
    // =========================================================

    public void updateReports(List<Report> newReports) {

        originalItems.clear();

        if (newReports != null) {
            originalItems.addAll(newReports);
        }

        applyFilters();
    }

    // =========================================================
    // SEARCH
    // =========================================================

    public void setSearchQuery(String query) {

        searchQuery = normalizeText(query);

        applyFilters();
    }

    // =========================================================
    // STATUS FILTER
    // =========================================================

    public void setStatusFilter(String status) {

        if (status == null || status.trim().isEmpty()) {
            selectedStatus = "TOUS";
        } else {
            selectedStatus = normalizeStatus(status);
        }

        applyFilters();
    }

    // =========================================================
    // CATEGORY FILTER
    // =========================================================

    public void setCategory(String category) {

        selectedCategory = category == null
                || category.trim().isEmpty()
                ? "TOUTES"
                : category.trim();

        applyFilters();
    }

    // =========================================================
    // DATE FILTER
    // =========================================================

    public void setDateFilter(String dateFilter) {

        selectedDate = dateFilter == null
                || dateFilter.trim().isEmpty()
                ? "TOUTES"
                : dateFilter.trim();

        applyFilters();
    }

    // =========================================================
    // SORT
    // =========================================================

    public void setSort(String sort) {

        selectedSort = sort == null
                || sort.trim().isEmpty()
                ? "RECENTS"
                : sort.trim();

        applyFilters();
    }

    // =========================================================
    // FILTERED COUNT
    // =========================================================

    public int getFilteredCount() {
        return filteredItems.size();
    }

    // =========================================================
    // APPLY ALL FILTERS
    // =========================================================

    private void applyFilters() {

        filteredItems.clear();

        long now = System.currentTimeMillis();

        // -----------------------------------------------------
        // TODAY START
        // -----------------------------------------------------

        Calendar today = Calendar.getInstance();

        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);

        long todayStart = today.getTimeInMillis();

        // -----------------------------------------------------
        // LAST 7 DAYS
        // -----------------------------------------------------

        Calendar last7Days = Calendar.getInstance();

        last7Days.add(Calendar.DAY_OF_YEAR, -7);

        long last7DaysStart =
                last7Days.getTimeInMillis();

        // -----------------------------------------------------
        // LAST 30 DAYS
        // -----------------------------------------------------

        Calendar last30Days = Calendar.getInstance();

        last30Days.add(Calendar.DAY_OF_YEAR, -30);

        long last30DaysStart =
                last30Days.getTimeInMillis();

        // -----------------------------------------------------
        // LOOP THROUGH REPORTS
        // -----------------------------------------------------

        for (Report report : originalItems) {

            if (report == null) {
                continue;
            }

            boolean matchesStatus = true;
            boolean matchesCategory = true;
            boolean matchesDate = true;
            boolean matchesSearch = true;

            // =================================================
            // STATUS FILTER
            // =================================================

            String reportStatus =
                    normalizeStatus(report.status);

            if (!"TOUS".equals(selectedStatus)) {

                matchesStatus =
                        selectedStatus.equals(reportStatus);
            }

            // =================================================
            // CATEGORY FILTER
            // =================================================

            if (!"TOUTES".equalsIgnoreCase(selectedCategory)) {

                matchesCategory =
                        report.category != null
                                && report.category.equalsIgnoreCase(
                                selectedCategory
                        );
            }

            // =================================================
            // DATE FILTER
            // =================================================

            long reportDate = report.createdAtMillis;

            switch (selectedDate) {

                case "AUJOURDHUI":

                    matchesDate =
                            reportDate >= todayStart
                                    && reportDate <= now;
                    break;

                case "7_JOURS":

                    matchesDate =
                            reportDate >= last7DaysStart
                                    && reportDate <= now;
                    break;

                case "30_JOURS":

                    matchesDate =
                            reportDate >= last30DaysStart
                                    && reportDate <= now;
                    break;

                default:

                    matchesDate = true;
                    break;
            }

            // =================================================
            // SEARCH FILTER
            // =================================================

            if (!searchQuery.isEmpty()) {

                String category =
                        normalizeText(report.category);

                String description =
                        normalizeText(report.description);

                String status =
                        normalizeText(report.status);

                String statusLabel =
                        normalizeText(report.getStatusLabel());

                String userId =
                        normalizeText(report.userId);

                matchesSearch =
                        category.contains(searchQuery)
                                || description.contains(searchQuery)
                                || status.contains(searchQuery)
                                || statusLabel.contains(searchQuery)
                                || userId.contains(searchQuery);
            }

            // =================================================
            // FINAL RESULT
            // ALL FILTERS MUST MATCH
            // =================================================

            if (matchesStatus
                    && matchesCategory
                    && matchesDate
                    && matchesSearch) {

                filteredItems.add(report);
            }
        }

        // =====================================================
        // SORT
        // =====================================================

        if ("PLUS_ANCIENS".equals(selectedSort)) {

            // Oldest first
            filteredItems.sort((r1, r2) -> {

                long date1 = r1.createdAtMillis;
                long date2 = r2.createdAtMillis;

                // Unknown dates last
                if (date1 <= 0 && date2 <= 0) {
                    return 0;
                }

                if (date1 <= 0) {
                    return 1;
                }

                if (date2 <= 0) {
                    return -1;
                }

                return Long.compare(date1, date2);
            });

        } else {

            // Newest first
            filteredItems.sort((r1, r2) -> {

                long date1 = r1.createdAtMillis;
                long date2 = r2.createdAtMillis;

                // Unknown dates last
                if (date1 <= 0 && date2 <= 0) {
                    return 0;
                }

                if (date1 <= 0) {
                    return 1;
                }

                if (date2 <= 0) {
                    return -1;
                }

                return Long.compare(date2, date1);
            });
        }

        notifyDataSetChanged();
    }

    // =========================================================
    // NORMALIZE STATUS
    // =========================================================

    private String normalizeStatus(String status) {

        if (status == null || status.trim().isEmpty()) {
            return "SOUMIS";
        }

        String value = status.trim().toUpperCase(Locale.ROOT);

        switch (value) {

            case "TOUS":
            case "TOUS LES STATUTS":
                return "TOUS";

            case "SOUMIS":
                return "SOUMIS";

            case "EN EXAMEN":
            case "EN_EXAMEN":
                return "EN_EXAMEN";

            case "EN COURS":
            case "EN_COURS":
                return "EN_COURS";

            case "RESOLU":
            case "RÉSOLU":
            case "RESOLUS":
            case "RÉSOLUS":
                return "RESOLU";

            default:
                return value;
        }
    }

    // =========================================================
    // NORMALIZE TEXT
    // Case-insensitive + accent-insensitive
    // =========================================================

    private String normalizeText(String text) {

        if (text == null) {
            return "";
        }

        String value = text.trim().toLowerCase(Locale.ROOT);

        value = Normalizer.normalize(
                value,
                Normalizer.Form.NFD
        );

        value = value.replaceAll("\\p{M}", "");

        value = value.replace("_", " ");

        return value.trim();
    }

    // =========================================================
    // VIEW HOLDER
    // =========================================================

    static class VH extends RecyclerView.ViewHolder {

        ImageView ivPhoto;

        TextView tvCategory;
        TextView tvStatus;
        TextView tvDescription;
        TextView tvDate;
        TextView tvConsult;

        View statusIndicator;

        VH(@NonNull View view) {

            super(view);

            ivPhoto = view.findViewById(R.id.ivPhoto);

            tvCategory = view.findViewById(R.id.tvCategory);

            tvStatus = view.findViewById(R.id.tvStatus);

            tvDescription = view.findViewById(R.id.tvDescription);

            tvDate = view.findViewById(R.id.tvDate);

            tvConsult = view.findViewById(R.id.tvConsult);

            statusIndicator = view.findViewById(R.id.statusIndicator);
        }
    }
}
