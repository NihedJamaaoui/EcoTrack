package tn.isims.tp.ecotrack.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.models.RecyclingPoint;

import java.util.List;

public class RecyclingPointAdapter extends RecyclerView.Adapter<RecyclingPointAdapter.VH> {

    public interface OnClick { void onClick(RecyclingPoint p); }

    private final List<RecyclingPoint> items;
    private final OnClick listener;

    public RecyclingPointAdapter(List<RecyclingPoint> items, OnClick listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_recycling_point, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        RecyclingPoint p = items.get(position);
        h.tvName.setText(p.name);
        h.tvAddress.setText(p.address);
        h.tvMaterials.setText(p.materials != null ? String.join(" • ", p.materials) : "");

        h.itemView.setOnClickListener(v -> listener.onClick(p));
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvName, tvAddress, tvMaterials;
        VH(@NonNull View v) {
            super(v);
            tvName = v.findViewById(R.id.tvName);
            tvAddress = v.findViewById(R.id.tvAddress);
            tvMaterials = v.findViewById(R.id.tvMaterials);
        }
    }
}