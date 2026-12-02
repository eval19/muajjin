package org.muslimtechnician.muajjin;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.DisplayMetrics;

final class WidgetMizanBackdrop {
    private static final int MAX_WIDTH_PX = 560;
    private static final int MAX_HEIGHT_PX = 320;

    private WidgetMizanBackdrop() {}

    private static final class Metrics {
        final int width, height;
        final float dpScale, radius, strokePx, capHalfW, capH, capRadius;
        final float boundaryX, capInset, topCapBottom, bottomCapTop, yEdge;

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

            float pct = Math.max(0.02f, Math.min(0.98f, progress / 1000f));
            float rawBx = rtl ? width * (1f - pct) : width * pct;
            float minX = strokePx + capHalfW + Math.max(1f, 1.5f * dpScale);
            this.boundaryX = Math.max(minX, Math.min(width - minX, rawBx));

            float edge = 0f;
            float leftDist = (boundaryX - capHalfW) - radius;
            if (leftDist < 0f) {
                float dy = (float) Math.sqrt(Math.max(0f, radius * radius - leftDist * leftDist));
                edge = Math.max(edge, radius - dy);
            }
            float rightDist = (boundaryX + capHalfW) - (width - radius);
            if (rightDist > 0f) {
                float dy = (float) Math.sqrt(Math.max(0f, radius * radius - rightDist * rightDist));
                edge = Math.max(edge, radius - dy);
            }
            this.yEdge = edge;
            this.capInset = edge + strokePx;
            this.topCapBottom = Math.min(height * 0.48f, capInset + capH);
            this.bottomCapTop = Math.max(height * 0.52f, height - capInset - capH);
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

        int surfaceColor = themedContext.getColor(
                tone == PrayerWidgetHelper.HeaderTone.URGENT
                        ? R.color.w_warm_surface : R.color.w_mizan_surface);
        int borderColor = themedContext.getColor(
                tone == PrayerWidgetHelper.HeaderTone.URGENT
                        ? R.color.w_warm_border : R.color.w_border);

        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(surfaceColor);

        canvas.save();
        canvas.clipPath(clip);
        canvas.drawRect(bounds, fillPaint);

        if (state.valid && state.progressStage != WidgetProgress.UNAVAILABLE) {
            int floodColor;
            switch (tone) {
                case URGENT:
                case APPROACHING_WARM:
                    floodColor = themedContext.getColor(R.color.w_mizan_flood_warm);
                    break;
                case APPROACHING:
                    floodColor = themedContext.getColor(R.color.w_mizan_flood_gold);
                    break;
                case CALM:
                default:
                    floodColor = themedContext.getColor(R.color.w_mizan_flood_calm);
                    break;
            }

            WidgetProgressColor.Palette palette = night
                    ? WidgetProgressPalette.dark(themedContext)
                    : WidgetProgressPalette.light(themedContext);
            int capColor = WidgetProgressColor.sample(
                    palette, state.startTimestamp, state.targetTimestamp, state.now);
            int lineColor = (capColor & 0x00FFFFFF) | (night ? 0x52000000 : 0x4A000000);

            fillPaint.setColor(floodColor);
            if (rtl) {
                canvas.drawRect(m.boundaryX, 0f, m.width, m.height, fillPaint);
            } else {
                canvas.drawRect(0f, 0f, m.boundaryX, m.height, fillPaint);
            }

            float lineHalfW = Math.max(0.75f, 0.75f * m.dpScale);
            fillPaint.setColor(lineColor);
            canvas.drawRect(m.boundaryX - lineHalfW, 0f, m.boundaryX + lineHalfW, m.height, fillPaint);

            fillPaint.setColor(capColor);
            canvas.drawRoundRect(
                    new RectF(m.boundaryX - m.capHalfW, m.yEdge,
                            m.boundaryX + m.capHalfW, m.topCapBottom),
                    m.capRadius, m.capRadius, fillPaint);
            canvas.drawRoundRect(
                    new RectF(m.boundaryX - m.capHalfW, m.bottomCapTop,
                            m.boundaryX + m.capHalfW, m.height - m.yEdge),
                    m.capRadius, m.capRadius, fillPaint);
        }
        canvas.restore();

        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(m.strokePx);
        borderPaint.setColor(borderColor);
        float halfStroke = m.strokePx * 0.5f;
        canvas.drawRoundRect(
                new RectF(halfStroke, halfStroke, m.width - halfStroke, m.height - halfStroke),
                Math.max(1f, m.radius - halfStroke), Math.max(1f, m.radius - halfStroke), borderPaint);

        return bitmap;
    }

    static int[] capSamplePoint(Context context, float widthDp, float heightDp,
                                boolean compactRadius, int progress, boolean rtl) {
        Metrics m = new Metrics(context, widthDp, heightDp, compactRadius, progress, rtl);
        int x = Math.max(0, Math.min(m.width - 1, Math.round(m.boundaryX)));
        int y = Math.max(0, Math.min(m.height - 1,
                Math.round((m.capInset + m.topCapBottom) * 0.5f)));
        return new int[]{x, y};
    }

    static int[] floodAndSurfaceSampleX(Context context, float widthDp, float heightDp,
                                        boolean compactRadius, int progress, boolean rtl) {
        Metrics m = new Metrics(context, widthDp, heightDp, compactRadius, progress, rtl);
        int margin = Math.max(3, Math.round(m.capHalfW + 3f));
        int floodX = rtl
                ? Math.min(m.width - 4, Math.max(Math.round(m.boundaryX) + margin, m.width - 10))
                : Math.max(3, Math.min(Math.round(m.boundaryX) - margin, 10));
        int surfaceX = rtl
                ? Math.max(3, Math.min(Math.round(m.boundaryX) - margin, 10))
                : Math.min(m.width - 4, Math.max(Math.round(m.boundaryX) + margin, m.width - 10));
        return new int[]{floodX, surfaceX, m.height / 2};
    }
}
