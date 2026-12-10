package com.irremotelab.app.ui.debug;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.irremotelab.app.R;

public class WaveformView extends View {
    private final Paint markPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spacePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int[] pattern = new int[0];
    private long totalUs;

    public WaveformView(Context context) {
        this(context, null);
    }

    public WaveformView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public WaveformView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        markPaint.setStyle(Paint.Style.FILL);
        spacePaint.setStyle(Paint.Style.FILL);
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(dp(1));
        textPaint.setTextSize(sp(12));
        setWillNotDraw(false);
    }

    public void setPattern(@Nullable int[] pattern) {
        this.pattern = pattern == null ? new int[0] : pattern;
        totalUs = 0;
        for (int value : this.pattern) {
            totalUs += value;
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        markPaint.setColor(ContextCompat.getColor(getContext(), R.color.candidate_blue));
        spacePaint.setColor(ContextCompat.getColor(getContext(), R.color.secondary));
        gridPaint.setColor(ContextCompat.getColor(getContext(), R.color.outline));
        textPaint.setColor(ContextCompat.getColor(getContext(), R.color.on_surface_variant));
        if (pattern.length == 0 || totalUs <= 0) {
            spacePaint.setAlpha(40);
            canvas.drawRect(0, 0, getWidth(), getHeight(), spacePaint);
            textPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("生成编码后显示 Mark / Space 波形",
                    getWidth() / 2f, getHeight() / 2f + textPaint.getTextSize() / 3f, textPaint);
            return;
        }
        float width = getWidth();
        float height = getHeight();
        float centerY = height * 0.58f;
        float amplitude = height * 0.29f;
        canvas.drawLine(0, centerY, width, centerY, gridPaint);
        for (int i = 1; i < 4; i++) {
            float x = width * i / 4f;
            canvas.drawLine(x, 0, x, height, gridPaint);
        }
        float x = 0f;
        for (int i = 0; i < pattern.length; i++) {
            float segment = (float) pattern[i] / totalUs * width;
            if (segment < 0.35f) {
                segment = 0.35f;
            }
            if ((i & 1) == 0) {
                markPaint.setAlpha(i < 2 ? 255 : 230);
                canvas.drawRect(x, centerY - amplitude, x + segment, centerY + amplitude, markPaint);
            } else {
                spacePaint.setAlpha(i == 1 ? 150 : 90);
                canvas.drawRect(x, centerY - amplitude * 0.55f, x + segment,
                        centerY + amplitude * 0.55f, spacePaint);
            }
            x += segment;
        }
        textPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("Mark", dp(4), dp(14), textPaint);
        textPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(String.format(java.util.Locale.US, "%.1f ms · %d pulses",
                totalUs / 1000.0, pattern.length), width - dp(4), dp(14), textPaint);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private float sp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value,
                getResources().getDisplayMetrics());
    }
}
