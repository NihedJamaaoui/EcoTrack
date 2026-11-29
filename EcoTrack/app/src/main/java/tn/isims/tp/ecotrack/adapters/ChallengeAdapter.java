
package tn.isims.tp.ecotrack.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.List;
import java.util.Map;

import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.models.Challenge;
import tn.isims.tp.ecotrack.models.ChallengeEntry;

public class ChallengeAdapter
        extends RecyclerView.Adapter<ChallengeAdapter.VH> {

    public interface OnClick {
        void onClick(Challenge challenge);
    }

    private final List<Challenge> challenges;
    private final Map<String, ChallengeEntry> entriesByChallengeId;
    private final OnClick listener;

    public ChallengeAdapter(
            List<Challenge> challenges,
            Map<String, ChallengeEntry> entriesByChallengeId,
            OnClick listener) {

        this.challenges = challenges;
        this.entriesByChallengeId = entriesByChallengeId;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_challenge, parent, false);

        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {

        Challenge challenge = challenges.get(position);
        Context context = h.itemView.getContext();

        h.tvTitle.setText(
                challenge.title != null
                        ? challenge.title
                        : "Défi EcoTrack"
        );

        h.tvDescription.setText(
                challenge.description != null
                        ? challenge.description
                        : ""
        );

        h.tvReward.setText(
                "+" + challenge.rewardPoints + " pts"
        );

        // Challenge icon
        int iconResource = getChallengeIcon(
                context,
                challenge.icon
        );

        h.ivIcon.setImageResource(iconResource);

        // User progress
        ChallengeEntry entry =
                entriesByChallengeId.get(challenge.id);

        if (entry != null) {

            h.progressContainer.setVisibility(View.VISIBLE);

            int percentage = Math.max(
                    0,
                    Math.min(100, entry.percent())
            );

            h.progressBar.setProgressCompat(percentage, true);

            if (entry.completed) {

                h.tvProgressLabel.setText(
                        "Défi terminé - +" +
                                challenge.rewardPoints + " pts"
                );

                h.tvProgressLabel.setTextColor(
                        ContextCompat.getColor(
                                context,
                                R.color.green_primary
                        )
                );

            } else {

                h.tvProgressLabel.setText(
                        entry.progress + " / " +
                                entry.targetCount + " actions"
                );

                h.tvProgressLabel.setTextColor(
                        ContextCompat.getColor(
                                context,
                                R.color.gray_text
                        )
                );
            }

        } else {

            h.progressContainer.setVisibility(View.GONE);
            h.progressBar.setProgressCompat(0, false);
        }

        // Card interaction
        h.itemView.setOnClickListener(v -> {

            v.animate()
                    .scaleX(0.98f)
                    .scaleY(0.98f)
                    .setDuration(80)
                    .withEndAction(() ->
                            v.animate()
                                    .scaleX(1f)
                                    .scaleY(1f)
                                    .setDuration(100)
                                    .start()
                    )
                    .start();

            listener.onClick(challenge);
        });

        // Entrance animation
        h.itemView.animate().cancel();
        h.itemView.setAlpha(0f);
        h.itemView.setTranslationY(18f);

        h.itemView.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(250)
                .start();
    }

    private int getChallengeIcon(Context context, String icon) {

        if (icon == null) {
            return R.drawable.ic_challenge;
        }

        switch (icon.toLowerCase()) {

            case "recycle":
                return R.drawable.ic_recycle;

            case "bike":
            case "tree":
                return R.drawable.ic_challenge;

            default:
                int resource = context.getResources()
                        .getIdentifier(
                                "ic_" + icon,
                                "drawable",
                                context.getPackageName()
                        );

                return resource != 0
                        ? resource
                        : R.drawable.ic_challenge;
        }
    }

    @Override
    public int getItemCount() {
        return challenges.size();
    }

    static class VH extends RecyclerView.ViewHolder {

        ImageView ivIcon;

        TextView tvTitle;
        TextView tvDescription;
        TextView tvReward;
        TextView tvProgressLabel;

        LinearLayout progressContainer;

        LinearProgressIndicator progressBar;

        VH(@NonNull View view) {
            super(view);

            ivIcon = view.findViewById(R.id.ivIcon);
            tvTitle = view.findViewById(R.id.tvTitle);
            tvDescription = view.findViewById(R.id.tvDescription);
            tvReward = view.findViewById(R.id.tvReward);
            tvProgressLabel = view.findViewById(R.id.tvProgressLabel);

            progressContainer =
                    view.findViewById(R.id.progressContainer);

            progressBar =
                    view.findViewById(R.id.progressBar);
        }
    }
}
