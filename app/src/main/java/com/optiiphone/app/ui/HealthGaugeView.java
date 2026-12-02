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

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Mostrador analógico-digital de precisão (240 graus) inspirado em instrumentos físicos.
 * Livre de alocações em onDraw(), com ticks pré-calculados em onSizeChanged(),
 * limpeza de animador em onDetachedFromWindow() e suporte seguro à escala 0,0x.
 */
public class HealthGaugeView extends View {

    private static final int TICK_COUNT = 13;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();
    private final float[] tickLines = new float[TICK_COUNT * 4];

    private float density = 1f;
    private float centerX = 0f;
    private float centerY = 0f;
    private float scoreBaselineY = 0f;
    private float labelBaselineY = 0f;

    private float animatedScore = 0f;
    private int targetScore = 0;
    private int lastDrawnScoreInt = -1;
    private String cachedScoreText = "0";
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
        density = getResources().getDisplayMetrics().density;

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

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float size = Math.min(w, h);
        float pad = trackPaint.getStrokeWidth() + (6f * density);
        float left = (w - size) / 2f + pad;
        float top = (h - size) / 2f + pad;
        arcBounds.set(left, top, left + size - 2f * pad, top + size - 2f * pad);

        centerX = w / 2f;
        centerY = h / 2f;
        scoreBaselineY = centerY + (6f * density);
        labelBaselineY = centerY + (23f * density);

        float outerTickR = (arcBounds.width() / 2f) - (10f * density);
        float innerTickR = outerTickR - (5f * density);
        for (int i = 0; i < TICK_COUNT; i++) {
            double deg = 150.0 + (240.0 * i / (TICK_COUNT - 1));
            double rad = Math.toRadians(deg);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            int idx = i * 4;
            tickLines[idx] = centerX + cos * innerTickR;
            tickLines[idx + 1] = centerY + sin * innerTickR;
            tickLines[idx + 2] = centerX + cos * outerTickR;
            tickLines[idx + 3] = centerY + sin * outerTickR;
        }
    }

    public void setScore(int score, @Nullable String label) {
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

        cancelAnimator();

        // Respeita animações desligadas (0,0x) sem travar nem disparar frames ociosos
        if (!ValueAnimator.areAnimatorsEnabled() || !isAttachedToWindow()) {
            animatedScore = clamped;
            invalidate();
            return;
        }

        animator = ValueAnimator.ofFloat(animatedScore, clamped);
        animator.setDuration(520L);
        animator.setInterpolator(new DecelerateInterpolator(2.0f));
        animator.addUpdateListener(a -> {
            animatedScore = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (arcBounds.width() <= 0f) {
            return;
        }

        canvas.drawLines(tickLines, tickPaint);
        canvas.drawArc(arcBounds, 150f, 240f, false, trackPaint);

        float sweep = (animatedScore / 100f) * 240f;
        canvas.drawArc(arcBounds, 150f, sweep, false, progressPaint);

        int displayNum = Math.round(animatedScore);
        if (displayNum != lastDrawnScoreInt) {
            lastDrawnScoreInt = displayNum;
            cachedScoreText = Integer.toString(displayNum);
        }
        canvas.drawText(cachedScoreText, centerX, scoreBaselineY, scorePaint);
        canvas.drawText(subtitle, centerX, labelBaselineY, labelPaint);
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelAnimator();
        super.onDetachedFromWindow();
    }

    private void cancelAnimator() {
        if (animator != null) {
            animator.cancel();
            animator.removeAllUpdateListeners();
            animator = null;
        }
    }

    public int getTargetScore() {
        return targetScore;
    }
}
