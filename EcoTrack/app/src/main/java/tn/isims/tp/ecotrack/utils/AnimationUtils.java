
package tn.isims.tp.ecotrack.utils;

import android.animation.ValueAnimator;
import android.animation.TypeEvaluator;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

public class AnimationUtils {

    public static void animateCounter(
            final TextView tv,
            final long from,
            final long to,
            long duration
    ) {
        ValueAnimator anim = ValueAnimator.ofObject(
                (TypeEvaluator<Long>) (fraction, startValue, endValue) ->
                        startValue + (long) (fraction * (endValue - startValue)),
                from,
                to
        );

        anim.setDuration(duration);
        anim.setInterpolator(new DecelerateInterpolator());

        anim.addUpdateListener(a ->
                tv.setText(String.valueOf(a.getAnimatedValue()))
        );

        anim.start();
    }
}
