package org.muslimtechnician.muajjin;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.util.DisplayMetrics;
import android.util.TypedValue;

import java.text.NumberFormat;
import java.util.Locale;

final class WidgetLayout {
    static final float LARGE_TEXT_SCALE = 1.2f;
    private static final float ARABIC_INDIC_OPTICAL_SCALE = 1.12f;
    private static final float MIN_TARGET_TIME_WIDTH_DP = 136f;
    private static final float COMPACT_RADIUS_MAX_HEIGHT_DP = 68f;
    private static final float WIDE_MIN_WIDTH_DP = 220f;
    private static final float WIDE_MAX_WIDTH_DP = 450f;
    private static final float WIDE_MIN_HEIGHT_DP = 92f;
    private static final float WIDE_MAX_HEIGHT_DP = 180f;
    private static final float MIN_WIDTH_FIT_SCALE = 0.70f;
    private static final float MIN_HEIGHT_FIT_SCALE = 0.55f;
    private static final float MIN_HEADER_FIT_SCALE = 0.76f;

    final PrayerWidgetHelper.WidgetTimelineState state;
    final int variant;
    final float widthDp, heightDp;
    final boolean wide, tight, compact, ultraTight, compactRadius;
    final boolean summaryOnly = false;
    final boolean showTargetTime;

    final int horizontalInsetPx, verticalInsetPx, countdownTopPadPx;
    final int countdownMinWidthPx, countdownMinHeightPx;
    final float labelSizePx, targetTimeSizePx, countdownSizePx;
    final String displayLabel;
    private final boolean fitsBounds;

    private static final class Tier {
        final boolean wide, tight, compact, ultraTight;
        final float hInsetDp, vInsetDp, countdownTopPadDp;
        final float labelSizePx, targetTimeSizePx, countdownSizePx;

        Tier(boolean wide, boolean tight, boolean compact, boolean ultraTight,
             float hInsetDp, float vInsetDp, float countdownTopPadDp,
             float labelSizePx, float targetTimeSizePx, float countdownSizePx) {
            this.wide = wide;
            this.tight = tight;
            this.compact = compact;
            this.ultraTight = ultraTight;
            this.hInsetDp = hInsetDp;
            this.vInsetDp = vInsetDp;
            this.countdownTopPadDp = countdownTopPadDp;
            this.labelSizePx = labelSizePx;
            this.targetTimeSizePx = targetTimeSizePx;
            this.countdownSizePx = countdownSizePx;
        }
    }

    WidgetLayout(Context context, PrayerWidgetHelper.WidgetTimelineState state,
                 int variant, float widthDp, float heightDp) {
        this.state = state;
        this.variant = variant;
        this.widthDp = widthDp > 0f ? widthDp : 160f;
        this.heightDp = heightDp > 0f ? heightDp : 96f;
        this.compactRadius = this.heightDp <= COMPACT_RADIUS_MAX_HEIGHT_DP;

        Resources res = context.getResources();
        DisplayMetrics dm = res.getDisplayMetrics();
        float scale = state.presentation.widgetLargeText ? LARGE_TEXT_SCALE : 1.0f;
        Typeface regularTf = WidgetTypeface.regular(context);
        Typeface boldTf = WidgetTypeface.bold(context);
        Locale textLocale = "rtl".equals(state.presentation.direction)
                ? state.presentation.locale() : state.numericLocale;

        int hostWidthPx = Math.max(1, Math.round(dpPx(dm, this.widthDp)));
        int hostHeightPx = Math.max(1, Math.round(dpPx(dm, this.heightDp)));

        String styledLabel = state.label == null ? "" : state.label;

        if (!state.valid) {
            int hInsetPx = Math.round(dpPx(dm, this.widthDp < 140f ? 10f : 14f));
            int vInsetPx = Math.round(dpPx(dm, compactRadius ? 6f : 10f));
            int contentWidthPx = Math.max(1, hostWidthPx - hInsetPx * 2);
            float resolvedLabelPx = res.getDimension(R.dimen.w_label_size) * scale;
            TextPaint lPaint = textPaint(boldTf, resolvedLabelPx, dm, textLocale, false);
            int wrappedH = measureWrappedHeight(styledLabel, lPaint, contentWidthPx, 4);
            int maxAvailH = Math.max(1, hostHeightPx - vInsetPx * 2);
            if (wrappedH > maxAvailH) {
                float r = Math.max(0.65f, maxAvailH / (float) wrappedH);
                resolvedLabelPx = Math.max(spPx(dm, 9f), resolvedLabelPx * r);
                lPaint.setTextSize(resolvedLabelPx);
                wrappedH = measureWrappedHeight(styledLabel, lPaint, contentWidthPx, 4);
            }
            this.wide = false;
            this.tight = compactRadius;
            this.compact = this.widthDp < 140f;
            this.ultraTight = compactRadius;
            this.showTargetTime = false;
            this.horizontalInsetPx = hInsetPx;
            this.verticalInsetPx = vInsetPx;
            this.countdownTopPadPx = 0;
            this.labelSizePx = resolvedLabelPx;
            this.targetTimeSizePx = res.getDimension(R.dimen.w_target_time_size_compact);
            this.countdownSizePx = res.getDimension(R.dimen.w_countdown_small_size_compact);
            this.displayLabel = styledLabel;
            this.countdownMinWidthPx = 0;
            this.countdownMinHeightPx = 0;
            this.fitsBounds = (vInsetPx * 2 + wrappedH) <= hostHeightPx + 1;
            return;
        }

        NumberFormat numbers = NumberFormat.getIntegerInstance(state.numericLocale);
        float opticalScale = state.numericLocale != null && numbers.format(0).charAt(0) > '9'
                ? ARABIC_INDIC_OPTICAL_SCALE : 1.0f;

        String[] samples = countdownSamples(state, numbers);

        float normalHInsetDp = dpFromRes(res, R.dimen.w_card_inset, dm);
        float compactHInsetDp = dpFromRes(res, R.dimen.w_compact_inset_horizontal, dm);
        float compactVInsetDp = dpFromRes(res, R.dimen.w_compact_inset_vertical, dm);

        float normalLabelPx = res.getDimension(R.dimen.w_label_size) * scale;
        float compactLabelPx = res.getDimension(R.dimen.w_label_size_compact) * scale;
        float normalTargetPx = res.getDimension(R.dimen.w_target_time_size) * scale;
        float compactTargetPx = res.getDimension(R.dimen.w_target_time_size_compact) * scale;
        float wideTargetPx = spPx(dm, 12f) * scale;

        float normalCountdownPx = res.getDimension(R.dimen.w_countdown_small_size) * scale * opticalScale;
        float compactCountdownPx = res.getDimension(R.dimen.w_countdown_small_size_compact) * scale * opticalScale;
        float wideCountdownPx = res.getDimension(R.dimen.w_countdown_wide_size) * scale * opticalScale;

        boolean allowWide = this.widthDp >= WIDE_MIN_WIDTH_DP && this.widthDp <= WIDE_MAX_WIDTH_DP
                && this.heightDp >= WIDE_MIN_HEIGHT_DP && this.heightDp <= WIDE_MAX_HEIGHT_DP;

        Tier[] candidates = new Tier[]{
                allowWide ? new Tier(true, false, false, false, 16f, 11f, 9f,
                        normalLabelPx, wideTargetPx, wideCountdownPx) : null,
                new Tier(false, false, false, false, normalHInsetDp, 10f, 7f,
                        normalLabelPx, normalTargetPx, normalCountdownPx),
                new Tier(false, true, false, false, normalHInsetDp, 7f, 5f,
                        normalLabelPx, normalTargetPx, normalCountdownPx),
                new Tier(false, true, true, false, compactHInsetDp, compactVInsetDp, 4f,
                        compactLabelPx, compactTargetPx, compactCountdownPx),
                new Tier(false, true, true, true, compactHInsetDp, 4f, 2f,
                        compactLabelPx, compactTargetPx, compactCountdownPx),
        };

        int dotReservePx = state.isWarm ? Math.round(dpPx(dm, 11f)) : 0;
        int targetMarginPx = Math.round(dpPx(dm, 6f));
        float clockReservePx = dpPx(dm, 2f);

        Tier selected = null;
        for (Tier candidate : candidates) {
            if (candidate == null) continue;
            if (fitsTier(candidate, styledLabel, samples, boldTf, textLocale, dm,
                    hostWidthPx, hostHeightPx, clockReservePx)) {
                selected = candidate;
                break;
            }
        }
        if (selected == null) {
            selected = candidates[candidates.length - 1];
        }

        int hInsetPx = Math.round(dpPx(dm, selected.hInsetDp));
        int vInsetPx = Math.round(dpPx(dm, selected.vInsetDp));
        int cTopPadPx = Math.round(dpPx(dm, selected.countdownTopPadDp));
        int contentWidthPx = Math.max(1, hostWidthPx - hInsetPx * 2);

        float resolvedCountdownPx = selected.countdownSizePx;
        TextPaint cPaint = textPaint(boldTf, resolvedCountdownPx, dm, textLocale, true);
        float maxRawDesiredW = maxSampleWidth(samples, cPaint);
        float reservedW = maxRawDesiredW + clockReservePx;
        if (reservedW > contentWidthPx) {
            float ratio = Math.max(MIN_WIDTH_FIT_SCALE,
                    Math.max(1f, contentWidthPx - clockReservePx) / Math.max(1f, maxRawDesiredW));
            resolvedCountdownPx = Math.max(spPx(dm, 13f), resolvedCountdownPx * ratio);
            cPaint.setTextSize(resolvedCountdownPx);
            maxRawDesiredW = maxSampleWidth(samples, cPaint);
            reservedW = maxRawDesiredW + clockReservePx;
        }

        float resolvedLabelPx = selected.labelSizePx;
        float resolvedTargetPx = Math.min(selected.targetTimeSizePx, resolvedLabelPx * 0.94f);
        TextPaint lPaint = textPaint(boldTf, resolvedLabelPx, dm, textLocale, false);
        int labelHeightPx = measureSingleLineHeight(styledLabel, lPaint);
        int countdownHeightPx = measureCountdownHeight(samples, cPaint);
        int totalHeightPx = vInsetPx * 2 + labelHeightPx + cTopPadPx + countdownHeightPx;

        if (totalHeightPx > hostHeightPx) {
            float reducedLabelPx = Math.max(spPx(dm, 10f), resolvedLabelPx * 0.85f);
            lPaint.setTextSize(reducedLabelPx);
            int reducedLabelH = measureSingleLineHeight(styledLabel, lPaint);
            int fixedPx = vInsetPx * 2 + cTopPadPx;
            if (fixedPx + reducedLabelH + countdownHeightPx <= hostHeightPx) {
                resolvedLabelPx = reducedLabelPx;
                resolvedTargetPx = Math.min(resolvedTargetPx, resolvedLabelPx * 0.94f);
                labelHeightPx = reducedLabelH;
                totalHeightPx = fixedPx + labelHeightPx + countdownHeightPx;
            } else {
                lPaint.setTextSize(resolvedLabelPx);
                int availableTextPx = Math.max(1, hostHeightPx - fixedPx);
                int curTextPx = Math.max(1, labelHeightPx + countdownHeightPx);
                float ratio = Math.max(MIN_HEIGHT_FIT_SCALE, availableTextPx / (float) curTextPx);
                resolvedCountdownPx = Math.max(spPx(dm, 12f), resolvedCountdownPx * ratio);
                resolvedLabelPx = Math.max(spPx(dm, 9f), resolvedLabelPx * ratio);
                resolvedTargetPx = Math.min(resolvedTargetPx * ratio, resolvedLabelPx * 0.94f);
                cPaint.setTextSize(resolvedCountdownPx);
                lPaint.setTextSize(resolvedLabelPx);
                maxRawDesiredW = maxSampleWidth(samples, cPaint);
                reservedW = maxRawDesiredW + clockReservePx;
                labelHeightPx = measureSingleLineHeight(styledLabel, lPaint);
                countdownHeightPx = measureCountdownHeight(samples, cPaint);
                totalHeightPx = fixedPx + labelHeightPx + countdownHeightPx;
            }
        }

        boolean canShowTarget = state.nextTime != null && !state.nextTime.isEmpty()
                && this.widthDp >= MIN_TARGET_TIME_WIDTH_DP;
        float splitSafetyPx = (state.isIqamaPhase || state.isIqamaNowPhase) ? dpPx(dm, 3f) : 0f;
        if (canShowTarget) {
            TextPaint tPaint = textPaint(regularTf, resolvedTargetPx, dm, state.numericLocale, true);
            float rawLabelW = Layout.getDesiredWidth(styledLabel, lPaint);
            float targetW = Layout.getDesiredWidth(state.nextTime, tPaint);
            float reserveW = dotReservePx + targetMarginPx + splitSafetyPx + dpPx(dm, 2f);
            if (reserveW + rawLabelW + targetW > contentWidthPx) {
                float availTextW = contentWidthPx - reserveW;
                float fitRatio = availTextW / Math.max(1f, rawLabelW + targetW);
                float minLabelPx = spPx(dm, 9.5f);
                float minTargetPx = spPx(dm, 8.5f);
                if (fitRatio >= MIN_HEADER_FIT_SCALE) {
                    float candidateLabelPx = Math.max(minLabelPx, resolvedLabelPx * fitRatio);
                    float candidateTargetPx = Math.max(minTargetPx,
                            Math.min(resolvedTargetPx * fitRatio, candidateLabelPx * 0.94f));
                    lPaint.setTextSize(candidateLabelPx);
                    tPaint.setTextSize(candidateTargetPx);
                    float fittedLabelW = Layout.getDesiredWidth(styledLabel, lPaint);
                    float fittedTargetW = Layout.getDesiredWidth(state.nextTime, tPaint);
                    if (reserveW + fittedLabelW + fittedTargetW <= contentWidthPx) {
                        resolvedLabelPx = candidateLabelPx;
                        resolvedTargetPx = candidateTargetPx;
                    } else {
                        lPaint.setTextSize(resolvedLabelPx);
                        canShowTarget = false;
                    }
                } else {
                    canShowTarget = false;
                }
            }
        }
        if (!canShowTarget) {
            float loneReserveW = dotReservePx + splitSafetyPx + dpPx(dm, 1f);
            float loneLabelW = Layout.getDesiredWidth(styledLabel, lPaint);
            if (loneReserveW + loneLabelW > contentWidthPx) {
                float ratio = Math.max(MIN_WIDTH_FIT_SCALE,
                        Math.max(1f, contentWidthPx - loneReserveW) / Math.max(1f, loneLabelW));
                resolvedLabelPx = Math.max(spPx(dm, 9f), resolvedLabelPx * ratio);
                lPaint.setTextSize(resolvedLabelPx);
            }
        }

        this.wide = selected.wide;
        this.tight = selected.tight;
        this.compact = selected.compact;
        this.ultraTight = selected.ultraTight;
        this.showTargetTime = canShowTarget;
        this.horizontalInsetPx = hInsetPx;
        this.verticalInsetPx = vInsetPx;
        this.countdownTopPadPx = cTopPadPx;
        this.labelSizePx = resolvedLabelPx;
        this.targetTimeSizePx = resolvedTargetPx;
        this.countdownSizePx = resolvedCountdownPx;
        this.displayLabel = styledLabel;
        this.countdownMinWidthPx = Math.round(reservedW);
        this.countdownMinHeightPx = countdownHeightPx;
        this.fitsBounds = reservedW <= contentWidthPx + 1f && totalHeightPx <= hostHeightPx + 1;
    }

    boolean fitsWithinBounds() {
        return fitsBounds;
    }

    private boolean fitsTier(Tier tier, CharSequence styledLabel, String[] samples, Typeface boldTf,
                             Locale textLocale, DisplayMetrics dm, int hostWidthPx, int hostHeightPx,
                             float clockReservePx) {
        int hInsetPx = Math.round(dpPx(dm, tier.hInsetDp));
        int vInsetPx = Math.round(dpPx(dm, tier.vInsetDp));
        int contentWidthPx = hostWidthPx - hInsetPx * 2;
        if (contentWidthPx <= 0) return false;

        TextPaint cPaint = textPaint(boldTf, tier.countdownSizePx, dm, textLocale, true);
        float reservedW = maxSampleWidth(samples, cPaint) + clockReservePx;
        if (reservedW > contentWidthPx) return false;

        TextPaint lPaint = textPaint(boldTf, tier.labelSizePx, dm, textLocale, false);
        int labelH = measureSingleLineHeight(styledLabel, lPaint);
        int countdownH = measureCountdownHeight(samples, cPaint);
        int totalH = vInsetPx * 2 + labelH + Math.round(dpPx(dm, tier.countdownTopPadDp)) + countdownH;
        return totalH <= hostHeightPx;
    }

    private static String[] countdownSamples(PrayerWidgetHelper.WidgetTimelineState state, NumberFormat numbers) {
        if (state.isIqamaNowPhase && state.nowHeroText != null && !state.nowHeroText.isEmpty()) {
            return new String[]{state.nowHeroText};
        }
        long seconds = Math.max(0L, state.targetTimestamp - state.now) / 1000L;
        return new String[]{
                WidgetLocale.elapsedTime(seconds, numbers),
                WidgetLocale.elapsedTime(seconds - seconds % 3600L + 3599L, numbers),
                WidgetLocale.elapsedTime(3599L, numbers)
        };
    }

    private static float maxSampleWidth(String[] samples, TextPaint paint) {
        float max = 0f;
        for (String s : samples) max = Math.max(max, Layout.getDesiredWidth(s, paint));
        return max;
    }

    private static int measureCountdownHeight(String[] samples, TextPaint paint) {
        int maxH = 0;
        for (String s : samples) {
            float desired = Layout.getDesiredWidth(s, paint);
            StaticLayout.Builder builder = StaticLayout.Builder
                    .obtain(s, 0, s.length(), paint, Math.max(1, (int) Math.ceil(desired) + 1))
                    .setTextDirection(TextDirectionHeuristics.LTR)
                    .setIncludePad(false);
            if (Build.VERSION.SDK_INT >= 28) builder.setUseLineSpacingFromFallbacks(true);
            maxH = Math.max(maxH, builder.build().getHeight());
        }
        return maxH;
    }

    private static int measureSingleLineHeight(CharSequence text, TextPaint paint) {
        return measureWrappedHeight(text, paint, 1_000_000, 1);
    }

    private static int measureWrappedHeight(CharSequence text, TextPaint paint, int widthPx, int maxLines) {
        CharSequence safe = (text == null || text.length() == 0) ? "0" : text;
        StaticLayout.Builder builder = StaticLayout.Builder
                .obtain(safe, 0, safe.length(), paint, Math.max(1, widthPx))
                .setMaxLines(maxLines)
                .setIncludePad(false);
        if (Build.VERSION.SDK_INT >= 28) builder.setUseLineSpacingFromFallbacks(true);
        return builder.build().getHeight();
    }

    private static TextPaint textPaint(Typeface tf, float sizePx, DisplayMetrics dm,
                                       Locale locale, boolean tabular) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.density = dm.density;
        if (tf != null) paint.setTypeface(tf);
        paint.setTextSize(sizePx);
        if (locale != null) paint.setTextLocale(locale);
        if (tabular) paint.setFontFeatureSettings("tnum");
        return paint;
    }

    private static float dpPx(DisplayMetrics dm, float dp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, dm);
    }

    private static float spPx(DisplayMetrics dm, float sp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, dm);
    }

    private static float dpFromRes(Resources res, int dimenId, DisplayMetrics dm) {
        return res.getDimension(dimenId) / Math.max(0.1f, dm.density);
    }
}
