package org.muslimtechnician.muajjin;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.BidiFormatter;
import android.text.TextDirectionHeuristics;
import android.util.Log;
import android.util.SizeF;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public final class PrayerWidgetHelper {
    public static final String PREFS_NAME = "MuajjinPrayerData";
    private static final long TRANSITION_FALLBACK_MS = 5_000L;
    static final long TRANSITION_DELIVERY_LEEWAY_MS = 25L;
    static final long CHRONOMETER_ROUNDING_OFFSET_MS = 750L;
    static final long MIN_ALARM_FUTURITY_GUARD_MS = 5_500L;
    static final long INTERACTIVE_COSMETIC_INTERVAL_MS = 180_000L;
    static final long INTERACTIVE_WAKE_INTERVAL_MS = 60_000L;
    static final Class<?>[] PROVIDERS = {PrayerWidgetStripProvider.class};
    private static final int[] ROOTS = {R.id.widget_strip_root};
    private static final int[] PRIMARY_GROUPS = {R.id.widget_primary_group};
    private static final int[] BACKDROPS = {R.id.iv_mizan_backdrop};
    private static final int[] LABELS = {R.id.tv_strip_label};
    private static final int[] LABEL_ACCENTS = {R.id.tv_strip_label_accent};
    private static final int[] LABEL_SUFFIXES = {R.id.tv_strip_label_suffix};
    private static final int[] DOTS = {R.id.iv_strip_dot};
    private static final int[] TARGET_TIMES = {R.id.tv_strip_target_time};
    private static final int[] COUNTDOWNS = {R.id.tv_strip_countdown};
    private static final int[] NOW_HEROES = {R.id.tv_strip_now_hero};

    enum HeaderTone {
        CALM,
        IQAMA,
        IQAMA_NOW,
        APPROACHING,
        APPROACHING_WARM,
        URGENT,
        RECOVERY
    }

    static HeaderTone headerTone(WidgetTimelineState state) {
        if (!state.valid) return HeaderTone.RECOVERY;
        if (state.isIqamaNowPhase) return HeaderTone.IQAMA_NOW;
        if (state.isIqamaPhase) return HeaderTone.IQAMA;
        if (state.isWarm) return HeaderTone.URGENT;
        if (state.progress >= 818 || state.progressStage == WidgetProgress.AMBER
                || state.progressStage == WidgetProgress.SOFT_RED) {
            return HeaderTone.APPROACHING_WARM;
        }
        if (state.progress >= 636 || state.progressStage == WidgetProgress.GOLD) {
            return HeaderTone.APPROACHING;
        }
        return HeaderTone.CALM;
    }

    /** Immutable, fully formatted once per dispatch; no renderer reads/parses preferences. */
    public static final class WidgetTimelineState {
        public final long now,targetTimestamp,startTimestamp,chronometerBase;
        public final boolean valid,isWarm,isIqamaPhase,isIqamaNowPhase;
        public final int progress;
        public final String label,iqamaTitle,nowHeroText,nextName,nextTime,footerText,contextLine2,summaryText,lockTime,activePrayerId,nextPrayerId,hijriText,currentStartTime;
        public final long fajrTs,sunriseTs,dhuhrTs,asrTs,maghribTs,ishaTs;
        public final NativePresentation presentation;
        final PrayerTimeline timeline;
        final Locale numericLocale;
        final WidgetProgress progressStage;
        public WidgetTimelineState(Context context,NativePresentation presentation,PrayerTimeline timeline,long now,long[] localEvents) {
            this(context,presentation,timeline,now,localEvents,WidgetLocale.resolve(context),null);
        }
        WidgetTimelineState(Context context,NativePresentation presentation,PrayerTimeline timeline,long now,
                            long[] localEvents,PrayerSchedule.Upcoming upcoming) {
            this(context,presentation,timeline,now,localEvents,WidgetLocale.resolve(context),upcoming);
        }
        WidgetTimelineState(Context context,NativePresentation presentation,PrayerTimeline timeline,long now,
                            long[] localEvents,Locale numericLocale) {
            this(context,presentation,timeline,now,localEvents,numericLocale,null);
        }
        WidgetTimelineState(Context context,NativePresentation presentation,PrayerTimeline timeline,long now,
                            long[] localEvents,Locale numericLocale,PrayerSchedule.Upcoming upcoming) {
            this.numericLocale=numericLocale;
            this.presentation=presentation;this.timeline=timeline;this.now=now;valid=timeline!=null;
            java.text.SimpleDateFormat clock=valid?presentation.clockFormatter(context,numericLocale):null;
            targetTimestamp=valid?timeline.target:0;startTimestamp=valid?timeline.start:0;
            chronometerBase=computeChronometerBase(SystemClock.elapsedRealtime(),now,targetTimestamp);
            isIqamaPhase=valid&&timeline.iqamaPhase;
            isIqamaNowPhase=valid&&timeline.iqamaNowPhase;
            isWarm=valid&&timeline.warm;progress=valid?timeline.progress:0;
            progressStage=WidgetProgress.at(valid,startTimestamp,targetTimestamp,now);
            activePrayerId=valid?timeline.currentId:"";nextPrayerId=valid?timeline.nextId:"";
            nextName=valid?presentation.label(nextPrayerId):presentation.label("recovery");
            long displayClockTs = isIqamaNowPhase ? startTimestamp : targetTimestamp;
            nextTime=formatWidgetClock(clock,displayClockTs);
            // Keep the clock as an independent LTR run when it is embedded in an
            // Arabic sentence; otherwise bidi reordering can move the AM/PM word.
            boolean rtl="rtl".equals(presentation.direction);
            String embeddedTime=rtl
                ? BidiFormatter.getInstance(true).unicodeWrap(nextTime, TextDirectionHeuristics.LTR)
                : nextTime;
            if (valid && isIqamaNowPhase) {
                String iqamaWord = presentation.label("iqama");
                String rawNow = presentation.label("now");
                nowHeroText = rawNow.isEmpty() ? "NOW" : rawNow.toUpperCase(presentation.locale());
                iqamaTitle = rtl ? iqamaWord + " " + nextName : nextName + " " + iqamaWord;
                label = iqamaTitle;
                summaryText = iqamaTitle + " · " + nowHeroText;
            } else if (valid && isIqamaPhase) {
                String iqamaWord = presentation.label("iqama");
                String inWord = presentation.label("in");
                nowHeroText = "";
                iqamaTitle = rtl ? iqamaWord + " " + nextName : nextName + " " + iqamaWord;
                label = iqamaTitle + " " + inWord;
                summaryText = iqamaTitle + " · " + embeddedTime;
            } else {
                nowHeroText = "";
                iqamaTitle = "";
                label = valid ? nextName + " " + presentation.label("in") : presentation.label("recovery");
                summaryText = valid ? nextName + " · " + embeddedTime : nextName;
            }
            footerText=valid?(activePrayerId.isEmpty()?presentation.label("current")+": —":presentation.label("now")+": "+presentation.label(activePrayerId)):presentation.label("recovery");
            contextLine2=valid?nextName+" "+presentation.label("at")+" "+embeddedTime:"";
            lockTime=valid?presentation.label("at")+" "+embeddedTime:"";
            currentStartTime=valid&&!activePrayerId.isEmpty()?formatWidgetClock(clock,startTimestamp):"";
            fajrTs=valid?localEvents[0]:0;sunriseTs=valid?localEvents[1]:0;dhuhrTs=valid?localEvents[2]:0;
            asrTs=valid?localEvents[3]:0;maghribTs=valid?localEvents[4]:0;ishaTs=valid?localEvents[5]:0;
            String hijri="";
            try {
                Calendar date=Calendar.getInstance(TimeZone.getDefault());date.setTimeInMillis(now);
                Calendar sunset=(Calendar)date.clone();sunset.setTimeInMillis(maghribTs);
                boolean sunsetToday=valid && date.get(Calendar.YEAR)==sunset.get(Calendar.YEAR) &&
                    date.get(Calendar.DAY_OF_YEAR)==sunset.get(Calendar.DAY_OF_YEAR);
                // Unknown Maghrib cannot safely apply a rollover. The civil date is still fresh.
                hijri=presentation.hijri(NativeHijriCalculator.calculate(date,presentation.hijriAdjustment,
                    sunsetToday&&presentation.hijriDateChangeAtMaghrib,now,maghribTs),numericLocale);
            } catch(IllegalArgumentException error) { Log.w("MuajjinWidget","Hijri date outside supported range",error); }
            hijriText=hijri;
        }
        private String formatWidgetClock(java.text.SimpleDateFormat formatter,long timestamp) {
            String text=presentation.clock(formatter,timestamp);
            if(!"rtl".equals(presentation.direction)) return text;
            int separator=text.indexOf(' ');
            // Arabic-Indic digits are weak bidi characters. A strong LTR boundary
            // keeps the translated day period after the numeric clock in every field.
            return separator<0?text:text.substring(0,separator)+"\u200E"+text.substring(separator);
        }
    }

    static int[][] widgetIds(Context context,AppWidgetManager manager) {
        int[][] ids=new int[PROVIDERS.length][];
        for(int i=0;i<ids.length;i++) ids[i]=manager.getAppWidgetIds(new ComponentName(context,PROVIDERS[i]));
        return ids;
    }
    public static void updateAllWidgets(Context context,WidgetTimelineState state,int[][] ids) {
        context=themeContext(context,state.presentation.theme);
        AppWidgetManager manager=AppWidgetManager.getInstance(context);
        for(int i=0;i<ids.length;i++) for(int id:ids[i])
            updateWidget(context,manager,id,state,i);
    }

    private static void setupChronometer(RemoteViews views,int viewId,WidgetTimelineState state) {
        long diff=state.targetTimestamp-state.now;
        views.setChronometerCountDown(viewId,true);
        views.setChronometer(viewId,state.chronometerBase,null,diff>=1000L);
        if(diff<=0) views.setTextViewText(viewId,"—");
        else if(diff<1000L) {
            java.text.NumberFormat numbers=java.text.NumberFormat.getIntegerInstance(state.numericLocale);
            views.setTextViewText(viewId,WidgetLocale.elapsedTime(0,numbers));
        }
    }

    private static void applyDirection(RemoteViews views,int root,WidgetTimelineState state) {
        views.setInt(root,"setLayoutDirection","rtl".equals(state.presentation.direction)?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
    }

    private static PendingIntent getOpenAppIntent(Context context) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void updateStripWidget(Context context, AppWidgetManager manager, int id, WidgetTimelineState state) {
        updateWidget(context, manager, id, state, 0);
    }

    private static void updateWidget(Context context, AppWidgetManager manager, int id,
                                     WidgetTimelineState state, int variant) {
        Bundle options = manager.getAppWidgetOptions(id);
        if (options == null) options = Bundle.EMPTY;
        if (Build.VERSION.SDK_INT >= 31) {
            ArrayList<SizeF> sizes = Build.VERSION.SDK_INT >= 33
                ? options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF.class)
                : options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
            // RemoteViews supports at most sixteen size alternatives; cap distinct multi-size
            // bitmap payloads conservatively and fall back to portrait/landscape or a single layout on IPC overflow.
            if (sizes != null && !sizes.isEmpty()) {
                ArrayList<SizeF> distinct = new ArrayList<>();
                for (SizeF size : sizes) {
                    if (size != null && size.getWidth() > 0 && size.getHeight() > 0 && !distinct.contains(size)) {
                        distinct.add(size);
                    }
                }
                if (!distinct.isEmpty() && distinct.size() <= 2) {
                    Map<SizeF, RemoteViews> layouts = new LinkedHashMap<>();
                    for (SizeF size : distinct) {
                        layouts.put(size, createWidgetViews(context, state, variant, size.getWidth(),
                            size.getHeight()));
                    }
                    try {
                        manager.updateAppWidget(id, new RemoteViews(layouts));
                        return;
                    } catch (RuntimeException ipcError) {
                        Log.w("MuajjinWidget", "Multi-size widget IPC failed; falling back to portrait/landscape", ipcError);
                    }
                }
            }
        }
        float minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        float maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0);
        float minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
        float maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        RemoteViews portrait = createWidgetViews(context, state, variant, minWidth,
            maxHeight > 0 ? maxHeight : minHeight);
        if (maxWidth > 0 && minHeight > 0 && (maxWidth != minWidth || minHeight != maxHeight)) {
            RemoteViews landscape = createWidgetViews(context, state, variant, maxWidth, minHeight);
            try {
                manager.updateAppWidget(id, new RemoteViews(landscape, portrait));
                return;
            } catch (RuntimeException ipcError) {
                Log.w("MuajjinWidget", "Portrait/landscape widget IPC failed; falling back to single layout", ipcError);
            }
        }
        manager.updateAppWidget(id, portrait);
    }

    /** The same per-size native presentation used by the host and native visual regressions. */
    static RemoteViews createWidgetViews(Context context, WidgetTimelineState state,
                                         int requestedVariant, float widthDp, float heightDp) {
        String theme = state.presentation.theme;
        Context themed = themeContext(context, theme);
        WidgetLayout layout = new WidgetLayout(themed, state, 0, widthDp, heightDp);
        int variant = layout.variant;
        HeaderTone tone = headerTone(state);
        RemoteViews views = new RemoteViews(themed.getPackageName(), R.layout.widget_prayer_strip);
        boolean rtl = "rtl".equals(state.presentation.direction);
        if (tone == HeaderTone.IQAMA || tone == HeaderTone.IQAMA_NOW) {
            String iqamaWord = state.presentation.label("iqama");
            String inWord = state.presentation.label("in");
            boolean includeIn = tone == HeaderTone.IQAMA;
            if (rtl) {
                views.setViewVisibility(LABELS[variant], View.GONE);
                views.setTextViewText(LABELS[variant], "");
                setSize(views, LABELS[variant], layout.labelSizePx);
                views.setViewVisibility(LABEL_ACCENTS[variant], View.VISIBLE);
                views.setTextViewText(LABEL_ACCENTS[variant], iqamaWord);
                setSize(views, LABEL_ACCENTS[variant], layout.labelSizePx);
                views.setViewVisibility(LABEL_SUFFIXES[variant], View.VISIBLE);
                views.setTextViewText(LABEL_SUFFIXES[variant],
                        includeIn ? " " + state.nextName + " " + inWord : " " + state.nextName);
                setSize(views, LABEL_SUFFIXES[variant], layout.labelSizePx);
            } else {
                views.setViewVisibility(LABELS[variant], View.VISIBLE);
                views.setTextViewText(LABELS[variant], state.nextName);
                views.setInt(LABELS[variant], "setMaxLines", 1);
                setSize(views, LABELS[variant], layout.labelSizePx);
                views.setViewVisibility(LABEL_ACCENTS[variant], View.VISIBLE);
                views.setTextViewText(LABEL_ACCENTS[variant], " " + iqamaWord);
                setSize(views, LABEL_ACCENTS[variant], layout.labelSizePx);
                if (includeIn) {
                    views.setViewVisibility(LABEL_SUFFIXES[variant], View.VISIBLE);
                    views.setTextViewText(LABEL_SUFFIXES[variant], " " + inWord);
                } else {
                    views.setViewVisibility(LABEL_SUFFIXES[variant], View.GONE);
                    views.setTextViewText(LABEL_SUFFIXES[variant], "");
                }
                setSize(views, LABEL_SUFFIXES[variant], layout.labelSizePx);
            }
        } else {
            views.setViewVisibility(LABELS[variant], View.VISIBLE);
            views.setTextViewText(LABELS[variant], layout.displayLabel);
            views.setInt(LABELS[variant], "setMaxLines", state.valid ? 1 : 4);
            setSize(views, LABELS[variant], layout.labelSizePx);
            views.setViewVisibility(LABEL_ACCENTS[variant], View.GONE);
            views.setTextViewText(LABEL_ACCENTS[variant], "");
            setSize(views, LABEL_ACCENTS[variant], layout.labelSizePx);
            views.setViewVisibility(LABEL_SUFFIXES[variant], View.GONE);
            views.setTextViewText(LABEL_SUFFIXES[variant], "");
            setSize(views, LABEL_SUFFIXES[variant], layout.labelSizePx);
        }
        if (layout.showTargetTime) {
            views.setViewVisibility(TARGET_TIMES[variant], View.VISIBLE);
            views.setTextViewText(TARGET_TIMES[variant], state.nextTime);
            setSize(views, TARGET_TIMES[variant], layout.targetTimeSizePx);
        } else {
            views.setViewVisibility(TARGET_TIMES[variant], View.GONE);
        }
        if (tone == HeaderTone.IQAMA_NOW) {
            views.setChronometerCountDown(COUNTDOWNS[variant], true);
            views.setChronometer(COUNTDOWNS[variant], state.chronometerBase, null, false);
            views.setViewVisibility(COUNTDOWNS[variant], View.GONE);
            setSize(views, COUNTDOWNS[variant], layout.countdownSizePx);
            views.setViewVisibility(NOW_HEROES[variant], View.VISIBLE);
            views.setTextViewText(NOW_HEROES[variant], state.nowHeroText);
            setSize(views, NOW_HEROES[variant], layout.countdownSizePx);
            views.setViewPadding(NOW_HEROES[variant], 0, layout.countdownTopPadPx, 0, 0);
        } else {
            setupChronometer(views, COUNTDOWNS[variant], state);
            views.setViewVisibility(COUNTDOWNS[variant], state.valid ? View.VISIBLE : View.GONE);
            setSize(views, COUNTDOWNS[variant], layout.countdownSizePx);
            views.setInt(COUNTDOWNS[variant], "setMinWidth", layout.countdownMinWidthPx);
            views.setInt(COUNTDOWNS[variant], "setMinHeight", layout.countdownMinHeightPx);
            views.setViewPadding(COUNTDOWNS[variant], 0, layout.countdownTopPadPx, 0, 0);
            views.setViewVisibility(NOW_HEROES[variant], View.GONE);
            views.setTextViewText(NOW_HEROES[variant], "");
            setSize(views, NOW_HEROES[variant], layout.countdownSizePx);
        }
        views.setViewPadding(PRIMARY_GROUPS[variant], layout.horizontalInsetPx, layout.verticalInsetPx,
                layout.horizontalInsetPx, layout.verticalInsetPx);
        views.setContentDescription(ROOTS[variant], state.valid ? state.summaryText : state.label);
        views.setOnClickPendingIntent(ROOTS[variant], getOpenAppIntent(themed));
        applyTheme(themed, views, state, layout, variant, tone);
        applyDirection(views, ROOTS[variant], state);
        return views;
    }

    private static void setSize(RemoteViews views, int id, float pixels) {
        views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_PX, pixels);
    }

    private static void setTextColorResource(Context context, RemoteViews views, int id, int resource, String theme) {
        if (Build.VERSION.SDK_INT >= 31 && "system".equals(theme))
            views.setColor(id, "setTextColor", resource);
        else views.setTextColor(id, context.getColor(resource));
    }

    private static Context themeContext(Context context, String theme) {
        if ("system".equals(theme)) return context;
        int night = "dark".equals(theme) ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
        Configuration current = context.getResources().getConfiguration();
        if ((current.uiMode & Configuration.UI_MODE_NIGHT_MASK) == night) return context;
        Configuration selected = new Configuration(current);
        selected.uiMode = (selected.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | night;
        return context.createConfigurationContext(selected);
    }

    private static String effectiveTheme(Context context, String theme) {
        if (Build.VERSION.SDK_INT >= 31 || !"system".equals(theme)) return theme;
        boolean night = (context.getResources().getConfiguration().uiMode
            & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        return night ? "dark" : "light";
    }

    private static int themeResource(String theme, int system, int light, int dark) {
        return "light".equals(theme) ? light : "dark".equals(theme) ? dark : system;
    }

    private static void applyTheme(Context context, RemoteViews views, WidgetTimelineState state,
                                   WidgetLayout layout, int variant, HeaderTone tone) {
        String theme = state.presentation.theme;
        String effectiveTheme = effectiveTheme(context, theme);
        boolean rtl = "rtl".equals(state.presentation.direction);

        if (Build.VERSION.SDK_INT >= 31) {
            if ("system".equals(theme)) {
                Bitmap lightBmp = WidgetMizanBackdrop.render(themeContext(context, "light"), false,
                        state, tone, layout.widthDp, layout.heightDp, layout.compactRadius, rtl);
                Bitmap darkBmp = WidgetMizanBackdrop.render(themeContext(context, "dark"), true,
                        state, tone, layout.widthDp, layout.heightDp, layout.compactRadius, rtl);
                views.setIcon(BACKDROPS[variant], "setImageIcon",
                        Icon.createWithBitmap(lightBmp), Icon.createWithBitmap(darkBmp));
            } else {
                boolean night = "dark".equals(theme);
                Bitmap bmp = WidgetMizanBackdrop.render(context, night,
                        state, tone, layout.widthDp, layout.heightDp, layout.compactRadius, rtl);
                Icon icon = Icon.createWithBitmap(bmp);
                views.setIcon(BACKDROPS[variant], "setImageIcon", icon, icon);
            }
        } else {
            boolean night = "dark".equals(effectiveTheme);
            views.setImageViewBitmap(BACKDROPS[variant],
                    WidgetMizanBackdrop.render(context, night, state, tone,
                            layout.widthDp, layout.heightDp, layout.compactRadius, rtl));
        }

        setTextColorResource(context, views, COUNTDOWNS[variant], R.color.w_text_primary, theme);
        setTextColorResource(context, views, TARGET_TIMES[variant], R.color.w_text_secondary, theme);

        int labelColor;
        int accentColor = R.color.w_iqama_text;
        switch (tone) {
            case IQAMA_NOW:
                labelColor = R.color.w_accent;
                accentColor = R.color.w_iqama_text;
                views.setViewVisibility(DOTS[variant], View.GONE);
                break;
            case IQAMA:
                if (state.progress >= 800) {
                    labelColor = R.color.w_iqama_label_warm;
                    accentColor = R.color.w_iqama_text_warm;
                } else if (state.progress >= 600) {
                    labelColor = R.color.w_iqama_label_gold;
                    accentColor = R.color.w_iqama_text;
                } else {
                    labelColor = R.color.w_accent;
                    accentColor = R.color.w_iqama_text;
                }
                views.setViewVisibility(DOTS[variant], View.GONE);
                break;
            case URGENT:
                labelColor = R.color.w_warm_text;
                views.setViewVisibility(DOTS[variant], View.VISIBLE);
                views.setImageViewResource(DOTS[variant], themeResource(effectiveTheme,
                        R.drawable.widget_dot_warm, R.drawable.widget_dot_warm_light, R.drawable.widget_dot_warm_dark));
                break;
            case APPROACHING_WARM:
                labelColor = R.color.w_warm_text;
                views.setViewVisibility(DOTS[variant], View.GONE);
                break;
            case APPROACHING:
                labelColor = R.color.w_gold_text;
                views.setViewVisibility(DOTS[variant], View.GONE);
                break;
            case RECOVERY:
                labelColor = R.color.w_text_primary;
                views.setViewVisibility(DOTS[variant], View.GONE);
                break;
            case CALM:
            default:
                labelColor = R.color.w_accent;
                views.setViewVisibility(DOTS[variant], View.GONE);
                break;
        }
        setTextColorResource(context, views, LABELS[variant], labelColor, theme);
        setTextColorResource(context, views, LABEL_ACCENTS[variant], accentColor, theme);
        setTextColorResource(context, views, LABEL_SUFFIXES[variant], labelColor, theme);
        setTextColorResource(context, views, NOW_HEROES[variant], R.color.w_iqama_now_hero, theme);
    }

    private static volatile long lastKnownNextTransitionAt = 0L;
    private static volatile long lastKnownRenderAt = 0L;

    /**
     * Compensates AOSP Chronometer.updateText's (mBase - now - 499) / 1000f rounding offset
     * so displayed seconds match true nearest-second rounding and hold "00:00" for 500ms past
     * targetTimestamp while the setAlarmClock broadcast swaps RemoteViews to the next prayer.
     * Source: https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/java/android/widget/Chronometer.java
     */
    static long computeChronometerBase(long elapsedRealtime, long now, long targetTimestamp) {
        long remaining = targetTimestamp - now;
        return remaining > 0L
                ? elapsedRealtime + remaining + CHRONOMETER_ROUNDING_OFFSET_MS
                : elapsedRealtime;
    }

    static void recordRenderedState(long now, long nextTransitionAt) {
        lastKnownRenderAt = now;
        lastKnownNextTransitionAt = nextTransitionAt;
    }

    static void clearRenderedState() {
        lastKnownNextTransitionAt = 0L;
        lastKnownRenderAt = 0L;
    }

    private static long resolveNextTransitionAt(Context context) {
        long target = lastKnownNextTransitionAt;
        if (target <= 0L && context != null) {
            target = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getLong("next_transition_at", 0L);
            if (target > 0L) {
                lastKnownNextTransitionAt = target;
            }
        }
        return target;
    }

    static boolean hasReachedScheduledTransition(Context context, long now) {
        long target = resolveNextTransitionAt(context);
        return target > 0L && now >= target;
    }

    static boolean shouldDispatchOnScreenSignal(Context context, long now, boolean interactiveWake) {
        return shouldDispatchOnScreenSignal(resolveNextTransitionAt(context), lastKnownRenderAt, now, interactiveWake);
    }

    static boolean shouldDispatchOnScreenSignal(long target, long lastRender, long now, boolean interactiveWake) {
        if (target <= 0L) return false;
        if (now >= target) return true;
        if (lastRender <= 0L) return interactiveWake;
        long minInterval = interactiveWake ? INTERACTIVE_WAKE_INTERVAL_MS : INTERACTIVE_COSMETIC_INTERVAL_MS;
        return (now - lastRender) >= minInterval;
    }

    static Intent buildAlarmBroadcastIntent(Context context, String action, boolean foreground) {
        Intent intent = new Intent(context, PrayerWidgetAlarmReceiver.class)
                .setAction(action)
                .setPackage(context.getPackageName());
        if (foreground) {
            intent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
        }
        return intent;
    }

    private static PendingIntent alarmIntent(Context context, int request, String action, boolean foreground) {
        return PendingIntent.getBroadcast(
                context,
                request,
                buildAlarmBroadcastIntent(context, action, foreground),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void cancelAlarms(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.cancel(alarmIntent(context, 0, PrayerWidgetAlarmReceiver.ACTION_PRAYER_TRANSITION, true));
            am.cancel(alarmIntent(context, 1, PrayerWidgetAlarmReceiver.ACTION_BAR_PROGRESS_REFRESH, false));
            am.cancel(alarmIntent(context, 2, PrayerWidgetAlarmReceiver.ACTION_TRANSITION_FALLBACK, true));
        }
        PrayerUpdateCoordinator.cancelShortFuturityTransition();
        clearRenderedState();
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove("next_transition_at")
                .apply();
    }

    public static void scheduleNextAlarm(Context context, WidgetTimelineState state, boolean force) {
        if (!state.valid || state.targetTimestamp <= 0L) {
            cancelAlarms(context);
            return;
        }
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        boolean exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms();
        PendingIntent transitionPi = alarmIntent(
                context, 0, PrayerWidgetAlarmReceiver.ACTION_PRAYER_TRANSITION, true);
        long triggerAt = state.targetTimestamp;
        boolean scheduledExact = exact;
        if (exact) {
            try {
                // Use setAlarmClock for the 6 daily prayer transitions so Doze, Battery Saver,
                // App Standby Buckets, and OEM power managers never delay boundary swaps.
                // Source: https://developer.android.com/develop/background-work/services/alarms#exact
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(triggerAt, getOpenAppIntent(context)), transitionPi);
            } catch (RuntimeException denied) {
                Log.w("MuajjinWidget", "setAlarmClock failed; trying setExactAndAllowWhileIdle", denied);
                try {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, transitionPi);
                } catch (SecurityException exactDenied) {
                    scheduledExact = false;
                    Log.w("MuajjinWidget", "Exact alarm permission denied; transition delivery is approximate", exactDenied);
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, transitionPi);
                }
            }
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, transitionPi);
        }

        lastKnownNextTransitionAt = state.targetTimestamp;
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putLong("next_transition_at", state.targetTimestamp).apply();

        // Independent exact-while-idle wakeup safety net +5s past boundary; rolled forward or cancelled
        // as soon as the primary setAlarmClock broadcast swaps to the next prayer.
        long fallbackAt = state.targetTimestamp + TRANSITION_FALLBACK_MS;
        PendingIntent fallbackPi = alarmIntent(
                context, 2, PrayerWidgetAlarmReceiver.ACTION_TRANSITION_FALLBACK, true);
        if (scheduledExact) {
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fallbackAt, fallbackPi);
            } catch (SecurityException exactDenied) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fallbackAt, fallbackPi);
            }
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fallbackAt, fallbackPi);
        }

        long nextCosmetic = state.timeline.cosmeticTrigger();
        PendingIntent barPi = alarmIntent(
                context, 1, PrayerWidgetAlarmReceiver.ACTION_BAR_PROGRESS_REFRESH, false);
        if (nextCosmetic <= 0L) {
            am.cancel(barPi);
        } else if (scheduledExact && state.timeline.isWarmBoundaryTrigger(nextCosmetic)) {
            try {
                am.setExact(AlarmManager.RTC, nextCosmetic, barPi);
            } catch (SecurityException exactDenied) {
                am.set(AlarmManager.RTC, nextCosmetic, barPi);
            }
        } else {
            am.set(AlarmManager.RTC, nextCosmetic, barPi);
        }

        // Android's AlarmManagerService enforces DEFAULT_MIN_FUTURITY = 5000ms on kernel alarms;
        // when the app is alive within 5.5s of a prayer boundary, schedule an in-process wakeup too.
        long remainingMs = state.targetTimestamp - System.currentTimeMillis();
        if (remainingMs > 0L && remainingMs <= MIN_ALARM_FUTURITY_GUARD_MS) {
            PrayerUpdateCoordinator.scheduleShortFuturityTransition(
                    context.getApplicationContext(),
                    remainingMs + TRANSITION_DELIVERY_LEEWAY_MS);
        } else {
            PrayerUpdateCoordinator.cancelShortFuturityTransition();
        }
    }
}
