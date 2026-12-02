package org.muslimtechnician.muajjin;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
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
    private static final long TRANSITION_FALLBACK_MS = 2000L;
    static final long TRANSITION_DELIVERY_LEEWAY_MS = 50L;
    static final Class<?>[] PROVIDERS = {PrayerWidgetStripProvider.class};
    private static final int[] ROOTS = {R.id.widget_strip_root};
    private static final int[] PRIMARY_GROUPS = {R.id.widget_primary_group};
    private static final int[] BACKDROPS = {R.id.iv_mizan_backdrop};
    private static final int[] LABELS = {R.id.tv_strip_label};
    private static final int[] DOTS = {R.id.iv_strip_dot};
    private static final int[] TARGET_TIMES = {R.id.tv_strip_target_time};
    private static final int[] COUNTDOWNS = {R.id.tv_strip_countdown};

    enum HeaderTone {
        CALM,
        APPROACHING,
        APPROACHING_WARM,
        URGENT,
        RECOVERY
    }

    static HeaderTone headerTone(WidgetTimelineState state) {
        if (!state.valid) return HeaderTone.RECOVERY;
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
        public final boolean valid,isWarm;
        public final int progress;
        public final String label,nextName,nextTime,footerText,contextLine2,summaryText,lockTime,activePrayerId,nextPrayerId,hijriText,currentStartTime;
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
            chronometerBase=SystemClock.elapsedRealtime()+Math.max(0,targetTimestamp-now);
            isWarm=valid&&timeline.warm;progress=valid?timeline.progress:0;
            progressStage=WidgetProgress.at(valid,startTimestamp,targetTimestamp,now);
            activePrayerId=valid?timeline.currentId:"";nextPrayerId=valid?timeline.nextId:"";
            nextName=valid?presentation.label(nextPrayerId):presentation.label("recovery");
            nextTime=formatWidgetClock(clock,targetTimestamp);
            // Keep the clock as an independent LTR run when it is embedded in an
            // Arabic sentence; otherwise bidi reordering can move the AM/PM word.
            boolean rtl="rtl".equals(presentation.direction);
            String embeddedTime=rtl
                ? BidiFormatter.getInstance(true).unicodeWrap(nextTime, TextDirectionHeuristics.LTR)
                : nextTime;
            label=valid?nextName+" "+presentation.label("in"):presentation.label("recovery");
            footerText=valid?(activePrayerId.isEmpty()?presentation.label("current")+": —":presentation.label("now")+": "+presentation.label(activePrayerId)):presentation.label("recovery");
            contextLine2=valid?nextName+" "+presentation.label("at")+" "+embeddedTime:"";
            summaryText=valid?nextName+" · "+embeddedTime:nextName;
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
            // RemoteViews supports at most sixteen size alternatives.
            if (sizes != null && !sizes.isEmpty() && sizes.size() <= 16) {
                Map<SizeF, RemoteViews> layouts = new LinkedHashMap<>();
                for (SizeF size : sizes) {
                    if (size != null && size.getWidth() > 0 && size.getHeight() > 0)
                        layouts.put(size, createWidgetViews(context, state, variant, size.getWidth(),
                            size.getHeight()));
                }
                if (!layouts.isEmpty()) {
                    manager.updateAppWidget(id, new RemoteViews(layouts));
                    return;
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
            manager.updateAppWidget(id, new RemoteViews(landscape, portrait));
        } else {
            manager.updateAppWidget(id, portrait);
        }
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
        views.setTextViewText(LABELS[variant], layout.displayLabel);
        views.setInt(LABELS[variant], "setMaxLines", state.valid ? 1 : 4);
        setSize(views, LABELS[variant], layout.labelSizePx);
        if (layout.showTargetTime) {
            views.setViewVisibility(TARGET_TIMES[variant], View.VISIBLE);
            views.setTextViewText(TARGET_TIMES[variant], state.nextTime);
            setSize(views, TARGET_TIMES[variant], layout.targetTimeSizePx);
        } else {
            views.setViewVisibility(TARGET_TIMES[variant], View.GONE);
        }
        setupChronometer(views, COUNTDOWNS[variant], state);
        views.setViewVisibility(COUNTDOWNS[variant], state.valid ? View.VISIBLE : View.GONE);
        setSize(views, COUNTDOWNS[variant], layout.countdownSizePx);
        views.setInt(COUNTDOWNS[variant], "setMinWidth", layout.countdownMinWidthPx);
        views.setInt(COUNTDOWNS[variant], "setMinHeight", layout.countdownMinHeightPx);
        views.setViewPadding(COUNTDOWNS[variant], 0, layout.countdownTopPadPx, 0, 0);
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
        switch (tone) {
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
    }

    private static long scheduledTransition=0,scheduledCosmetic=0,scheduledFallback=0;
    private static boolean scheduledExact=false;
    private static PendingIntent alarmIntent(Context context,int request,String action) {
        Intent intent=new Intent(context,PrayerWidgetAlarmReceiver.class);intent.setAction(action);
        return PendingIntent.getBroadcast(context,request,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    public static void cancelAlarms(Context context) {
        AlarmManager am=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
        if(am!=null) {
            am.cancel(alarmIntent(context,0,PrayerWidgetAlarmReceiver.ACTION_PRAYER_TRANSITION));
            am.cancel(alarmIntent(context,1,PrayerWidgetAlarmReceiver.ACTION_BAR_PROGRESS_REFRESH));
            am.cancel(alarmIntent(context,2,PrayerWidgetAlarmReceiver.ACTION_TRANSITION_FALLBACK));
        }
        scheduledTransition=scheduledCosmetic=scheduledFallback=0;
        context.getSharedPreferences(PREFS_NAME,Context.MODE_PRIVATE).edit().remove("next_transition_at").apply();
    }
    public static void scheduleNextAlarm(Context context,WidgetTimelineState state,boolean force) {
        if(!state.valid) {cancelAlarms(context);return;}
        AlarmManager am=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);if(am==null)return;
        boolean exact=Build.VERSION.SDK_INT<Build.VERSION_CODES.S||am.canScheduleExactAlarms();
        if(force||scheduledTransition!=state.targetTimestamp||scheduledExact!=exact) {
            PendingIntent pi=alarmIntent(context,0,PrayerWidgetAlarmReceiver.ACTION_PRAYER_TRANSITION);
            long triggerAt=state.targetTimestamp+TRANSITION_DELIVERY_LEEWAY_MS;
            try {
                if(exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,triggerAt,pi);
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,triggerAt,pi);
            } catch(SecurityException denied) {
                exact=false;
                Log.w("MuajjinWidget","Exact permission denied; transition delivery is approximate",denied);
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,triggerAt,pi);
            }
            scheduledTransition=state.targetTimestamp;scheduledExact=exact;
            context.getSharedPreferences(PREFS_NAME,Context.MODE_PRIVATE).edit()
                .putLong("next_transition_at",state.targetTimestamp).apply();
        }
        // One non-wakeup recovery refresh after the boundary. A successful
        // transition re-schedules a new fallback and replaces this one.
        long fallbackAt=state.targetTimestamp+TRANSITION_FALLBACK_MS;
        PendingIntent fallback=alarmIntent(context,2,PrayerWidgetAlarmReceiver.ACTION_TRANSITION_FALLBACK);
        if(force||scheduledFallback!=fallbackAt) {
            am.set(AlarmManager.RTC,fallbackAt,fallback);
            scheduledFallback=fallbackAt;
        }
        long next=state.timeline.cosmeticTrigger();
        PendingIntent bar=alarmIntent(context,1,PrayerWidgetAlarmReceiver.ACTION_BAR_PROGRESS_REFRESH);
        if(next==0) {am.cancel(bar);scheduledCosmetic=0;}
        else if(force||scheduledCosmetic<=state.now||scheduledCosmetic>next) {
            am.set(AlarmManager.RTC,next,bar);scheduledCosmetic=next;
        }
    }
}
