package com.optiiphone.app.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Nullable;

/**
 * Mostrador analógico-digital de precisão (240 graus) inspirado em instrumentos físicos,
 * harmonizando com o dial rotativo do logotipo OptiiPhone.
 */
public class HealthGaugeView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private float animatedScore = 0f;
    private int targetScore = 0;
    private String subtitle = "SAÚDE";
    private ValueAnimator animator;

    public HealthGaugeView(Context context) {
        super(context);
        init();
    }

    public HealthGaugeView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public HealthGaugeView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setStrokeWidth(9f * density);
        trackPaint.setColor(0x33F2F7F3);

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setStrokeWidth(9f * density);
        progressPaint.setColor(0xFF4ADE80);

        tickPaint.setStyle(Paint.Style.STROKE);
        tickPaint.setStrokeWidth(1.4f * density);
        tickPaint.setColor(0x44A6C7B5);

        scorePaint.setColor(0xFFF2F7F3);
        scorePaint.setTextAlign(Paint.Align.CENTER);
        scorePaint.setTextSize(30f * density);
        scorePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));

        labelPaint.setColor(0xFFA6C7B5);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(10f * density);
        labelPaint.setLetterSpacing(0.12f);
        labelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    public void setScore(int score, String label) {
        int clamped = Math.max(0, Math.min(100, score));
        this.targetScore = clamped;
        if (label != null) {
            this.subtitle = label;
        }
        if (clamped >= 80) {
            progressPaint.setColor(0xFF4ADE80);
        } else if (clamped >= 60) {
            progressPaint.setColor(0xFFF0B44C);
        } else {
            progressPaint.setColor(0xFFF07368);
        }

        if (animator != null) {
            animator.cancel();
        }
        animator = ValueAnimator.ofFloat(animatedScore, clamped);
        animator.setDuration(620L);
        animator.setInterpolator(new DecelerateInterpolator(2.0f));
        animator.addUpdateListener(a -> {
            animatedScore = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float size = Math.min(w, h);
        float pad = trackPaint.getStrokeWidth() + (6f * getResources().getDisplayMetrics().density);
        float left = (w - size) / 2f + pad;
        float top = (h - size) / 2f + pad;
        arcBounds.set(left, top, left + size - 2f * pad, top + size - 2f * pad);

        // Marcações sutis no perímetro interno do mostrador
        float cx = w / 2f;
        float cy = h / 2f;
        float outerTickR = (arcBounds.width() / 2f) - (10f * getResources().getDisplayMetrics().density);
        float innerTickR = outerTickR - (5f * getResources().getDisplayMetrics().density);
        for (int i = 0; i <= 12; i++) {
            double deg = 150.0 + (240.0 * i / 12.0);
            double rad = Math.toRadians(deg);
            float x1 = (float) (cx + Math.cos(rad) * innerTickR);
            float y1 = (float) (cy + Math.sin(rad) * innerTickR);
            float x2 = (float) (cx + Math.cos(rad) * outerTickR);
            float y2 = (float) (cy + Math.sin(rad) * outerTickR);
            canvas.drawLine(x1, y1, x2, y2, tickPaint);
        }

        // Arco base (240 graus)
        canvas.drawArc(arcBounds, 150f, 240f, false, trackPaint);

        // Arco de progresso animado
        float sweep = (animatedScore / 100f) * 240f;
        canvas.drawArc(arcBounds, 150f, sweep, false, progressPaint);

        // Valor central e legenda
        int displayNum = Math.round(animatedScore);
        canvas.drawText(String.valueOf(displayNum), cx, cy + (6f * getResources().getDisplayMetrics().density), scorePaint);
        canvas.drawText(subtitle, cx, cy + (23f * getResources().getDisplayMetrics().density), labelPaint);
    }

    public int getTargetScore() {
        return targetScore;
    }
}
