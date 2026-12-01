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

import com.bumptech.glide.Glide;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.models.Challenge;
import tn.isims.tp.ecotrack.models.ChallengeEntry;
import tn.isims.tp.ecotrack.utils.ChallengeUi;

/**
 * Carte d'un défi : image, titre, récompense, état, période, lieu.
 * - Résident : affiche sa progression.
 * - Modérateur (moderatorMode) : affiche le nombre de participants, pas de progression.
 */
public class ChallengeAdapter extends RecyclerView.Adapter<ChallengeAdapter.VH> {

    public interface OnClick { void onClick(Challenge challenge); }
    public interface OnMore { void onMore(Challenge challenge, View anchor); }
    /** Actions du modérateur sur un défi. */
    public interface OnModeratorAction {
        void onEdit(Challenge challenge);
        void onDelete(Challenge challenge);
    }
    private OnModeratorAction moderatorAction;

    public void setOnModeratorAction(OnModeratorAction action) {
        this.moderatorAction = action;
        notifyDataSetChanged();
    }

    private final List<Challenge> challenges;
    private final Map<String, ChallengeEntry> entriesByChallengeId;
    private final OnClick listener;

    private boolean moderatorMode = false;
    private OnMore moreListener;
    private final Map<String, Integer> participantsByChallengeId = new HashMap<>();

    public ChallengeAdapter(List<Challenge> challenges,
                            Map<String, ChallengeEntry> entriesByChallengeId,
                            OnClick listener) {
        this.challenges = challenges;
        this.entriesByChallengeId = entriesByChallengeId;
        this.listener = listener;
    }

    public void setModeratorMode(boolean moderatorMode) {
        this.moderatorMode = moderatorMode;
    }

    /** Bouton « ⋮ » (modifier / supprimer) — modérateur uniquement. */
    public void setOnMoreListener(OnMore listener) {
        this.moreListener = listener;
    }

    public void setParticipants(Map<String, Integer> counts) {
        participantsByChallengeId.clear();
        if (counts != null) participantsByChallengeId.putAll(counts);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_challenge, parent, false);
        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Challenge challenge = challenges.get(position);
        Context context = h.itemView.getContext();

        h.tvTitle.setText(challenge.title != null ? challenge.title : context.getString(R.string.challenge_default_title));
        h.tvDescription.setText(challenge.description != null ? challenge.description : "");
        h.tvReward.setText(context.getString(R.string.challenge_reward_pts, challenge.rewardPoints));
        h.ivIcon.setImageResource(getChallengeIcon(context, challenge.icon));

        // Image de couverture
        if (challenge.imageUrl != null && !challenge.imageUrl.trim().isEmpty()) {
            h.cardCover.setVisibility(View.VISIBLE);
            Glide.with(context).load(challenge.imageUrl).centerCrop()
                    .placeholder(R.color.green_light).into(h.ivCover);
        } else {
            h.cardCover.setVisibility(View.GONE);
        }

        // État + période + lieu
        ChallengeUi.bindState(h.tvChallengeState, challenge);
        h.tvPeriod.setText(ChallengeUi.period(context, challenge));
        if (challenge.location != null && !challenge.location.trim().isEmpty()) {
            h.tvLocation.setVisibility(View.VISIBLE);
            h.tvLocation.setText(challenge.location.trim());
        } else {
            h.tvLocation.setVisibility(View.GONE);
        }

        // Nombre de participants : visible par le modérateur ET par les résidents
        Integer count = participantsByChallengeId.get(challenge.id);
        boolean hasCounts = moderatorMode || !participantsByChallengeId.isEmpty();
        h.tvParticipants.setVisibility(hasCounts ? View.VISIBLE : View.GONE);
        h.tvParticipants.setText(context.getString(R.string.challenge_participants, count != null ? count : 0));

        if (moderatorMode) {
            h.progressContainer.setVisibility(View.GONE);
            h.tvFooterAction.setText(R.string.mod_challenge_open_details);
            h.btnMore.setVisibility(moreListener != null && moderatorAction == null ? View.VISIBLE : View.GONE);
            h.btnMore.setOnClickListener(v -> { if (moreListener != null) moreListener.onMore(challenge, v); });
            h.moderatorActions.setVisibility(moderatorAction != null ? View.VISIBLE : View.GONE);
            h.btnEdit.setOnClickListener(v -> { if (moderatorAction != null) moderatorAction.onEdit(challenge); });
            h.btnDelete.setOnClickListener(v -> { if (moderatorAction != null) moderatorAction.onDelete(challenge); });
        } else {
            h.btnMore.setVisibility(View.GONE);
            h.moderatorActions.setVisibility(View.GONE);
            h.tvFooterAction.setText(R.string.d_couvrir_le_d_fi);
            bindProgress(h, context, challenge);
        }

        h.itemView.setOnClickListener(v -> {
            v.animate().scaleX(0.98f).scaleY(0.98f).setDuration(80)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(100).start())
                    .start();
            listener.onClick(challenge);
        });

        h.itemView.animate().cancel();
        h.itemView.setAlpha(0f);
        h.itemView.setTranslationY(18f);
        h.itemView.animate().alpha(1f).translationY(0f).setDuration(250).start();
    }

    private void bindProgress(VH h, Context context, Challenge challenge) {
        ChallengeEntry entry = entriesByChallengeId != null ? entriesByChallengeId.get(challenge.id) : null;
        if (entry == null) {
            h.progressContainer.setVisibility(View.GONE);
            h.progressBar.setProgressCompat(0, false);
            return;
        }
        h.progressContainer.setVisibility(View.VISIBLE);
        h.progressBar.setProgressCompat(Math.max(0, Math.min(100, entry.percent())), true);
        if (entry.completed) {
            h.tvProgressLabel.setText(context.getString(R.string.challenge_completed_label, challenge.rewardPoints));
            h.tvProgressLabel.setTextColor(ContextCompat.getColor(context, R.color.green_primary));
        } else {
            h.tvProgressLabel.setText(context.getString(R.string.challenge_progress_actions,
                    entry.progress, entry.targetCount));
            h.tvProgressLabel.setTextColor(ContextCompat.getColor(context, R.color.gray_text));
        }
    }

    private int getChallengeIcon(Context context, String icon) {
        if (icon == null) return R.drawable.ic_challenge;
        switch (icon.toLowerCase()) {
            case "recycle": return R.drawable.ic_recycle;
            case "bike":
            case "tree": return R.drawable.ic_challenge;
            default:
                int resource = context.getResources().getIdentifier("ic_" + icon, "drawable", context.getPackageName());
                return resource != 0 ? resource : R.drawable.ic_challenge;
        }
    }

    @Override
    public int getItemCount() { return challenges.size(); }

    static class VH extends RecyclerView.ViewHolder {
        ImageView ivIcon, ivCover;
        View btnMore, moderatorActions, btnEdit, btnDelete;
        View cardCover;
        TextView tvTitle, tvDescription, tvReward, tvProgressLabel;
        TextView tvChallengeState, tvPeriod, tvLocation, tvParticipants, tvFooterAction;
        LinearLayout progressContainer;
        LinearProgressIndicator progressBar;

        VH(@NonNull View view) {
            super(view);
            ivIcon = view.findViewById(R.id.ivIcon);
            ivCover = view.findViewById(R.id.ivCover);
            btnMore = view.findViewById(R.id.btnChallengeMore);
            moderatorActions = view.findViewById(R.id.moderatorActions);
            btnEdit = view.findViewById(R.id.btnChallengeEdit);
            btnDelete = view.findViewById(R.id.btnChallengeDelete);
            cardCover = view.findViewById(R.id.cardCover);
            tvTitle = view.findViewById(R.id.tvTitle);
            tvDescription = view.findViewById(R.id.tvDescription);
            tvReward = view.findViewById(R.id.tvReward);
            tvProgressLabel = view.findViewById(R.id.tvProgressLabel);
            tvChallengeState = view.findViewById(R.id.tvChallengeState);
            tvPeriod = view.findViewById(R.id.tvPeriod);
            tvLocation = view.findViewById(R.id.tvLocation);
            tvParticipants = view.findViewById(R.id.tvParticipants);
            tvFooterAction = view.findViewById(R.id.tvFooterAction);
            progressContainer = view.findViewById(R.id.progressContainer);
            progressBar = view.findViewById(R.id.progressBar);
        }
    }
}
