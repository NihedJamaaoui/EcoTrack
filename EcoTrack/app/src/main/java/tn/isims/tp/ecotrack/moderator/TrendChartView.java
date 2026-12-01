
package tn.isims.tp.ecotrack.moderator;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

// Graphique personnalisé utilisant les outils natifs Android.
public class TrendChartView extends View {

    private int[] data = new int[7];

    private String[] labels = {
            "", "", "", "", "", "", ""
    };

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Constructeurs nécessaires à Android et au XML.
    public TrendChartView(Context context) {
        super(context);
        init();
    }

    public TrendChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public TrendChartView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    // Configuration visuelle du graphique.
    private void init() {
        linePaint.setColor(Color.parseColor("#219653"));
        linePaint.setStrokeWidth(4f);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);

        gridPaint.setColor(Color.parseColor("#E6EEE8"));
        gridPaint.setStrokeWidth(1f);

        pointPaint.setColor(Color.parseColor("#219653"));
        pointPaint.setStyle(Paint.Style.FILL);

        textPaint.setColor(Color.parseColor("#78857C"));
        textPaint.setTextSize(11f * getResources().getDisplayMetrics().scaledDensity);
        textPaint.setTypeface(Typeface.create(
                Typeface.DEFAULT,
                Typeface.NORMAL
        ));

        fillPaint.setColor(Color.parseColor("#22219653"));
        fillPaint.setStyle(Paint.Style.FILL);
    }

    // Reçoit les données et les labels depuis l'Activity.
    public void setData(int[] values, String[] newLabels) {
        if (values == null || newLabels == null) {
            return;
        }

        data = values.clone();
        labels = newLabels.clone();

        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        if (data.length == 0) {
            return;
        }

        float left = 48f;
        float right = getWidth() - 16f;
        float top = 20f;
        float bottom = getHeight() - 42f;

        if (right <= left || bottom <= top) {
            return;
        }

        // Grille horizontale.
        for (int i = 0; i < 4; i++) {
            float y = top + (bottom - top) * i / 3f;

            canvas.drawLine(left, y, right, y, gridPaint);
        }

        // Détermination de la valeur maximale.
        int max = 1;

        for (int value : data) {
            max = Math.max(max, value);
        }

        float stepX = (right - left) / Math.max(data.length - 1, 1);

        Path linePath = new Path();
        Path areaPath = new Path();

        // Construction de la courbe.
        for (int i = 0; i < data.length; i++) {
            float x = left + i * stepX;
            float y = bottom - (data[i] / (float) max) * (bottom - top);

            if (i == 0) {
                linePath.moveTo(x, y);
                areaPath.moveTo(x, bottom);
                areaPath.lineTo(x, y);
            } else {
                linePath.lineTo(x, y);
                areaPath.lineTo(x, y);
            }
        }

        // Fermeture de la zone sous la courbe.
        areaPath.lineTo(right, bottom);
        areaPath.close();

        canvas.drawPath(areaPath, fillPaint);
        canvas.drawPath(linePath, linePaint);

        // Affichage des points.
        for (int i = 0; i < data.length; i++) {
            float x = left + i * stepX;
            float y = bottom - (data[i] / (float) max) * (bottom - top);

            canvas.drawCircle(x, y, 5f, pointPaint);
        }

        // Affichage des labels.
        for (int i = 0; i < labels.length && i < data.length; i++) {
            float x = left + i * stepX;

            String label = labels[i] == null ? "" : labels[i];
            float labelWidth = textPaint.measureText(label);

            canvas.drawText(
                    label,
                    x - labelWidth / 2f,
                    getHeight() - 8f,
                    textPaint
            );
        }
    }
}
