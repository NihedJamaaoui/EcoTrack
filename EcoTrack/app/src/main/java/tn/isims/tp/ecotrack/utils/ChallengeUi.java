package tn.isims.tp.ecotrack.utils;

import android.content.Context;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.text.DateFormat;
import java.util.Date;

import tn.isims.tp.ecotrack.R;
import tn.isims.tp.ecotrack.models.Challenge;

/** Affichage commun d'un défi (période, état) pour le résident et le modérateur. */
public final class ChallengeUi {

    private ChallengeUi() {}

    public static String period(Context ctx, Challenge c) {
        DateFormat f = DateFormat.getDateInstance(DateFormat.MEDIUM,
                ctx.getResources().getConfiguration().getLocales().get(0));
        if (c.startDate != null && c.endDate != null) {
            return ctx.getString(R.string.challenge_period_range, f.format(c.startDate), f.format(c.endDate));
        }
        if (c.endDate != null) return ctx.getString(R.string.challenge_period_until, f.format(c.endDate));
        if (c.startDate != null) return ctx.getString(R.string.challenge_period_from, f.format(c.startDate));
        return ctx.getString(R.string.challenge_period_open);
    }

    /** Pastille d'état : En cours · À venir · Terminé. */
    public static void bindState(TextView tv, Challenge c) {
        Context ctx = tv.getContext();
        int text, bg, fg;
        if (c.isUpcoming()) {
            text = R.string.challenge_state_upcoming; bg = R.drawable.bg_status_en_cours; fg = R.color.status_progress;
        } else if (c.isFinished()) {
            text = R.string.challenge_state_finished; bg = R.drawable.bg_status_soumis; fg = R.color.text_secondary;
        } else {
            text = R.string.challenge_state_active; bg = R.drawable.bg_status_resolu; fg = R.color.status_resolved;
        }
        tv.setText(text);
        if (c.isUpcoming()) {
            // « À venir » = la date de début n'est pas encore arrivée → on indique quand il commence
            long days = (long) Math.ceil((c.startDate.getTime() - System.currentTimeMillis()) / 86_400_000.0);
            tv.setText(days <= 1 ? ctx.getString(R.string.challenge_starts_tomorrow)
                    : ctx.getString(R.string.challenge_starts_in, (int) days));
        }
        tv.setBackgroundResource(bg);
        tv.setTextColor(ContextCompat.getColor(ctx, fg));
    }

    public static long daysLeft(Challenge c) {
        if (c.endDate == null) return -1;
        long diff = c.endDate.getTime() - new Date().getTime();
        return Math.max(0, (long) Math.ceil(diff / 86_400_000.0));
    }
}
