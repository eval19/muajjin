package org.muslimtechnician.muajjin;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.DisplayMetrics;

final class WidgetMizanBackdrop {
    private static final int MAX_WIDTH_PX = 360;
    private static final int MAX_HEIGHT_PX = 200;

    private WidgetMizanBackdrop() {}

    private static final class Metrics {
        final int width, height;
        final float dpScale, radius, strokePx, capHalfW, capH, capRadius;
        final float progressFraction, bx, distFromEdge, featherPx, leadPx;
        final float lineEmergence, capEmergence, topCapBottom, bottomCapTop;

        Metrics(Context context, float widthDp, float heightDp, boolean compactRadius,
                int progress, boolean rtl) {
            float safeWDp = widthDp > 0f ? widthDp : 160f;
            float safeHDp = heightDp > 0f ? heightDp : 96f;
            DisplayMetrics dm = context.getResources().getDisplayMetrics();

            float rawW = Math.max(1f, safeWDp * dm.density);
            float rawH = Math.max(1f, safeHDp * dm.density);
            float scaleDown = Math.min(1f, Math.min(MAX_WIDTH_PX / rawW, MAX_HEIGHT_PX / rawH));
            this.width = Math.max(8, Math.round(rawW * scaleDown));
            this.height = Math.max(8, Math.round(rawH * scaleDown));
            this.dpScale = dm.density * scaleDown;

            float rawRadius = context.getResources().getDimension(
                    compactRadius ? R.dimen.w_card_radius_compact : R.dimen.w_card_radius) * scaleDown;
            this.radius = Math.min(rawRadius, Math.min(width, height) * 0.45f);
            this.strokePx = Math.max(1f, 1f * dpScale);
            this.capHalfW = Math.max(1.5f, 1.5f * dpScale);
            this.capH = Math.max(4f, 6.5f * dpScale);
            this.capRadius = Math.max(1f, 1.5f * dpScale);

            this.progressFraction = Math.max(0f, Math.min(1f, progress / 1000f));
            this.bx = rtl ? width * (1f - progressFraction) : width * progressFraction;
            this.distFromEdge = Math.min(bx, width - bx);
            this.featherPx = 16f * dpScale;
            this.leadPx = featherPx * 0.35f;
            this.lineEmergence = smoothstep(radius * 0.35f, radius * 1.05f, distFromEdge);
            this.capEmergence = smoothstep(radius * 0.85f, radius * 1.15f, distFromEdge);
            this.topCapBottom = Math.min(height * 0.48f, strokePx + capH);
            this.bottomCapTop = Math.max(height * 0.52f, height - strokePx - capH);
        }
    }

    static Bitmap render(Context themedContext, boolean night, PrayerWidgetHelper.WidgetTimelineState state,
                         PrayerWidgetHelper.HeaderTone tone, float widthDp, float heightDp,
                         boolean compactRadius, boolean rtl) {
        Metrics m = new Metrics(themedContext, widthDp, heightDp, compactRadius, state.progress, rtl);

        Bitmap bitmap = Bitmap.createBitmap(m.width, m.height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        RectF bounds = new RectF(0f, 0f, m.width, m.height);
        Path clip = new Path();
        clip.addRoundRect(bounds, m.radius, m.radius, Path.Direction.CW);

        if (tone == PrayerWidgetHelper.HeaderTone.IQAMA_NOW) {
            Paint gradPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            gradPaint.setStyle(Paint.Style.FILL);
            gradPaint.setShader(new LinearGradient(
                    0f, 0f, m.width, m.height,
                    night ? 0xFF1F4136 : 0xFFBDE8D4,
                    night ? 0xFF263421 : 0xFFEFE2BA,
                    Shader.TileMode.CLAMP));
            canvas.save();
            canvas.clipPath(clip);
            canvas.drawRect(bounds, gradPaint);

            int haloRgb = night ? 0x00FACC15 : 0x00B4780A;
            Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            glowPaint.setStyle(Paint.Style.STROKE);
            float blurPx = Math.max(2f, (night ? 7.0f : 6.0f) * m.dpScale);
            glowPaint.setStrokeWidth(Math.max(2f, (night ? 3.4f : 3.2f) * m.dpScale));
            glowPaint.setMaskFilter(new BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL));
            glowPaint.setColor(haloRgb | (night ? 0x9E000000 : 0x94000000));
            canvas.drawRoundRect(bounds, m.radius, m.radius, glowPaint);
            canvas.restore();

            Paint nowBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
            nowBorder.setStyle(Paint.Style.STROKE);
            float activeStroke = m.strokePx * (night ? 1.3f : 1.55f);
            nowBorder.setStrokeWidth(activeStroke);
            int rimRgb = night ? 0x00FACC15 : 0x00A66E06;
            nowBorder.setColor(rimRgb | (night ? 0xE6000000 : 0xF0000000));
            float hs = activeStroke * 0.5f;
            canvas.drawRoundRect(
                    new RectF(hs, hs, m.width - hs, m.height - hs),
                    Math.max(1f, m.radius - hs), Math.max(1f, m.radius - hs), nowBorder);
            return bitmap;
        }

        int surfaceColor = themedContext.getColor(
                tone == PrayerWidgetHelper.HeaderTone.URGENT
                        ? R.color.w_warm_surface : R.color.w_mizan_surface);
        int borderColor = themedContext.getColor(
                tone == PrayerWidgetHelper.HeaderTone.URGENT
                        ? R.color.w_warm_border
                        : tone == PrayerWidgetHelper.HeaderTone.IQAMA
                                ? R.color.w_iqama_border
                                : R.color.w_border);

        int iqamaLiveCapColor = borderColor;
        if (tone == PrayerWidgetHelper.HeaderTone.IQAMA && state.valid) {
            WidgetProgressColor.Palette palette = night
                    ? WidgetProgressPalette.dark(themedContext)
                    : WidgetProgressPalette.light(themedContext);
            iqamaLiveCapColor = WidgetProgressColor.sample(
                    palette, state.startTimestamp, state.targetTimestamp, state.now);
            float p = Math.max(0f, Math.min(1f, state.progress / 1000f));
            float warmMix = smoothstep(0.78f, 0.94f, p);
            if (warmMix > 0.005f) {
                surfaceColor = blendRgb(surfaceColor, themedContext.getColor(R.color.w_warm_surface), warmMix);
            }
        }

        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(surfaceColor);

        canvas.save();
        canvas.clipPath(clip);
        canvas.drawRect(bounds, fillPaint);

        if (state.valid && state.progressStage != WidgetProgress.UNAVAILABLE) {
            WidgetProgressColor.Palette palette = night
                    ? WidgetProgressPalette.dark(themedContext)
                    : WidgetProgressPalette.light(themedContext);
            int capColor = tone == PrayerWidgetHelper.HeaderTone.IQAMA
                    ? iqamaLiveCapColor
                    : WidgetProgressColor.sample(
                            palette, state.startTimestamp, state.targetTimestamp, state.now);

            int floodColor;
            switch (tone) {
                case URGENT:
                case APPROACHING_WARM:
                    floodColor = themedContext.getColor(R.color.w_mizan_flood_warm);
                    break;
                case APPROACHING:
                    floodColor = themedContext.getColor(R.color.w_mizan_flood_gold);
                    break;
                case IQAMA:
                    if (!night && state.progress <= 365) {
                        floodColor = themedContext.getColor(R.color.w_mizan_flood_iqama);
                    } else {
                        floodColor = blendRgb(surfaceColor, capColor, night ? 0.25f : 0.30f);
                    }
                    break;
                case CALM:
                default:
                    floodColor = themedContext.getColor(R.color.w_mizan_flood_calm);
                    break;
            }

            boolean isIqama = tone == PrayerWidgetHelper.HeaderTone.IQAMA;
            float p = m.progressFraction;
            float bx = m.bx;

            // Unified natural feathered tide: glides smoothly out of the start corner and melts into the finish corner
            if (p > 0.002f) {
                float startOpacity = smoothstep(0f, 0.03f, p);
                float remainingPx = rtl ? bx : (m.width - bx);
                float finishFill = 1f - smoothstep(0f, m.radius * 0.72f, remainingPx);
                drawFeatheredFlood(canvas, fillPaint, floodColor, m.width, m.height, bx,
                        m.featherPx, m.leadPx, startOpacity, finishFill, rtl);
            }

            // Vertical hairline: fades in naturally past the start corner and fades out cleanly into the finish corner
            float lineHalfW = Math.max(0.75f, 0.8f * m.dpScale);
            if (m.lineEmergence > 0.01f) {
                int peakAlpha = Math.round((isIqama ? (night ? 142f : 152f) : (night ? 105f : 112f)) * m.lineEmergence);
                int edgeAlpha = Math.round(peakAlpha * 0.38f);
                int capRgb = capColor & 0x00FFFFFF;
                Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                linePaint.setStyle(Paint.Style.FILL);
                linePaint.setShader(new LinearGradient(
                        0f, 0f, 0f, m.height,
                        new int[]{capRgb | (edgeAlpha << 24), capRgb | (peakAlpha << 24),
                                capRgb | (peakAlpha << 24), capRgb | (edgeAlpha << 24)},
                        new float[]{0f, 0.18f, 0.82f, 1f},
                        Shader.TileMode.CLAMP));
                canvas.drawRect(bx - lineHalfW, 0f, bx + lineHalfW, m.height, linePaint);
            }

            // Meridian caps: emerge smoothly once clear of the start curve and dissolve gracefully before the finish curve
            if (m.capEmergence > 0.01f) {
                int capAlpha = Math.max(0, Math.min(255, Math.round(255f * m.capEmergence)));
                fillPaint.setShader(null);
                fillPaint.setColor((capColor & 0x00FFFFFF) | (capAlpha << 24));
                canvas.drawRoundRect(
                        new RectF(bx - m.capHalfW, 0f, bx + m.capHalfW, m.topCapBottom),
                        m.capRadius, m.capRadius, fillPaint);
                canvas.drawRoundRect(
                        new RectF(bx - m.capHalfW, m.bottomCapTop, bx + m.capHalfW, m.height),
                        m.capRadius, m.capRadius, fillPaint);
            }
        }

        if (tone == PrayerWidgetHelper.HeaderTone.IQAMA) {
            int glowBase = iqamaLiveCapColor & 0x00FFFFFF;
            Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            glowPaint.setStyle(Paint.Style.STROKE);
            float blurPx = Math.max(2f, (night ? 6.2f : 5.8f) * m.dpScale);
            glowPaint.setStrokeWidth(Math.max(2f, (night ? 3.0f : 3.4f) * m.dpScale));
            glowPaint.setMaskFilter(new BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL));
            glowPaint.setColor(glowBase | (night ? 0x90000000 : 0xA4000000));
            canvas.drawRoundRect(bounds, m.radius, m.radius, glowPaint);
        }
        canvas.restore();

        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setStyle(Paint.Style.STROKE);
        float activeStroke = tone == PrayerWidgetHelper.HeaderTone.IQAMA
                ? m.strokePx * (night ? 1.3f : 1.55f) : m.strokePx;
        borderPaint.setStrokeWidth(activeStroke);
        borderPaint.setColor(tone == PrayerWidgetHelper.HeaderTone.IQAMA
                ? ((iqamaLiveCapColor & 0x00FFFFFF) | (night ? 0xDC000000 : 0xF0000000))
                : borderColor);
        float halfStroke = activeStroke * 0.5f;
        canvas.drawRoundRect(
                new RectF(halfStroke, halfStroke, m.width - halfStroke, m.height - halfStroke),
                Math.max(1f, m.radius - halfStroke), Math.max(1f, m.radius - halfStroke), borderPaint);

        return bitmap;
    }

    private static void drawFeatheredFlood(Canvas canvas, Paint paint, int floodColor,
                                           int width, int height, float bx, float feather,
                                           float lead, float startOpacity, float finishFill, boolean rtl) {
        int rgb = floodColor & 0x00FFFFFF;
        int solidAlpha = Math.max(0, Math.min(255, Math.round(255f * startOpacity)));
        int midAlpha = Math.max(0, Math.min(255, Math.round((208f + (255f - 208f) * finishFill) * startOpacity)));
        int clearAlpha = Math.max(0, Math.min(255, Math.round(255f * finishFill * startOpacity)));
        int solid = rgb | (solidAlpha << 24);
        int mid = rgb | (midAlpha << 24);
        int clear = rgb | (clearAlpha << 24);
        // Single clamped-shader rect avoids subpixel AA seams where solid and feathered regions meet.
        float gradStart = rtl ? (bx - lead) : (bx - feather);
        float gradEnd = rtl ? (bx + feather) : (bx + lead);
        paint.setShader(new LinearGradient(
                gradStart, 0f, gradEnd, 0f,
                rtl ? new int[]{clear, mid, solid} : new int[]{solid, mid, clear},
                rtl ? new float[]{0f, 0.55f, 1f} : new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, width, height, paint);
        paint.setShader(null);
    }

    private static float smoothstep(float e0, float e1, float x) {
        if (e1 <= e0) return x >= e1 ? 1f : 0f;
        float t = Math.max(0f, Math.min(1f, (x - e0) / (e1 - e0)));
        return t * t * (3f - 2f * t);
    }

    private static int blendRgb(int a, int b, float t) {
        float c = Math.max(0f, Math.min(1f, t));
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * c);
        int g = Math.round(ag + (bg - ag) * c);
        int bl = Math.round(ab + (bb - ab) * c);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    static float capEmergence(Context context, float widthDp, float heightDp,
                              boolean compactRadius, int progress, boolean rtl) {
        Metrics m = new Metrics(context, widthDp, heightDp, compactRadius, progress, rtl);
        return m.capEmergence;
    }

    static int[] capSamplePoint(Context context, float widthDp, float heightDp,
                                boolean compactRadius, int progress, boolean rtl) {
        Metrics m = new Metrics(context, widthDp, heightDp, compactRadius, progress, rtl);
        int x = Math.max(0, Math.min(m.width - 1, Math.round(m.bx)));
        int y = Math.max(0, Math.min(m.height - 1,
                Math.round(m.strokePx + m.capH * 0.5f)));
        return new int[]{x, y};
    }

    static int[] floodAndSurfaceSampleX(Context context, float widthDp, float heightDp,
                                        boolean compactRadius, int progress, boolean rtl) {
        Metrics m = new Metrics(context, widthDp, heightDp, compactRadius, progress, rtl);
        int floodX = rtl
                ? Math.min(m.width - 4, Math.max(Math.round(m.bx + m.featherPx + 2f), m.width - 10))
                : Math.max(3, Math.min(Math.round(m.bx - m.featherPx - 2f), 10));
        int surfaceX = rtl
                ? Math.max(3, Math.min(Math.round(m.bx - m.leadPx - 2f), 10))
                : Math.min(m.width - 4, Math.max(Math.round(m.bx + m.leadPx + 2f), m.width - 10));
        return new int[]{floodX, surfaceX, m.height / 2};
    }
}
