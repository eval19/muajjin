package org.muslimtechnician.muajjin;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Layout;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.text.format.DateUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.ScaleXSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Chronometer;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Real RemoteViews in the non-exported native host; never writes app preferences.
 * Run once per externally selected light/dark mode. This is not launcher/keyguard proof. */
@RunWith(AndroidJUnit4.class)
public class WidgetPresentationInstrumentedTest {
    private static final String[] PRAYERS = {"fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha"};
    private static final String[] VARIANTS = {"strip"};
    private static final int[] ROOTS = {R.id.widget_strip_root};
    private static final int[] PRIMARY_GROUPS = {R.id.widget_primary_group};
    private static final int[] BACKDROPS = {R.id.iv_mizan_backdrop};
    private static final int[] COUNTDOWNS = {R.id.tv_strip_countdown};
    private static final int[] LABELS = {R.id.tv_strip_label};
    private static final Profile[] NORMAL = {
        new Profile(0, 160, 96)
    };
    /** Declared provider minimums: the smallest host box a launcher may hand over. */
    private static final Profile[] HOST_MINIMUMS = {
        new Profile(0, 120, 88)
    };
    /** Approved anchors, independent of the production helper. */
    private static final int[] LIGHT_PALETTE = {
        0xFF369679, 0xFF369679, 0xFF369679, 0xFF369679, 0xFF369679, 0xFF258E52,
        0xFF4E8E16, 0xFFA67C06, 0xFFCC640B, 0xFFD9550E, 0xFFD9550E, 0xFFD9550E
    };
    private static final int[] DARK_PALETTE = {
        0xFF369679, 0xFF369679, 0xFF369679, 0xFF369679, 0xFF369679, 0xFF4ADE80,
        0xFFA3E635, 0xFFFACC15, 0xFFFBBF24, 0xFFFB923C, 0xFFFB923C, 0xFFF97316
    };
    /** Independently computed OKLab midpoints; index is the segment. */
    private static final int[] LIGHT_INTERIOR = {
        0, 0xFF369679, 0xFF369679, 0xFF369679, 0xFF2E9266, 0xFF3D8E3B,
        0xFF808610, 0xFFBA7109, 0xFFD35D0D, 0xFFD9550E, 0xFFD9550E, 0
    };
    private static final int[] DARK_INTERIOR = {
        0, 0xFF369679, 0xFF369679, 0xFF369679, 0xFF40B97E, 0xFF7DE263,
        0xFFD3DA28, 0xFFFBC61E, 0xFFFCA933, 0xFFFB923C, 0xFFFA832C, 0
    };

    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private final List<String> failures = new ArrayList<>();
    private Context target;
    private Activity activity;
    private FrameLayout surface;
    private PrayerSchedule schedule;
    private PrayerSchedule.Day day;
    private TimeZone zone;
    private boolean capture;
    private int cases;

    private static final class Profile {
        final int variant;
        final float width, height;
        Profile(int variant, float width, float height) {
            this.variant = variant; this.width = width; this.height = height;
        }
        Profile scaled(float scale) {
            // Accessibility may require a larger user-selected host, not smaller sp text.
            return new Profile(variant, (float)Math.ceil(width * scale), (float)Math.ceil(height * scale));
        }
        String name() { return VARIANTS[variant] + "-" + Math.round(width) + "x" + Math.round(height); }
    }

    private final int[] compatibleReapplies = new int[1];

    private static final class Rendered {
        final Context context;
        final Profile profile;
        final FrameLayout host;
        final ViewGroup root;
        final PrayerWidgetHelper.WidgetTimelineState state;
        final int layoutId;
        Rendered(Context context, Profile profile, FrameLayout host, ViewGroup root,
                 PrayerWidgetHelper.WidgetTimelineState state, int layoutId) {
            this.context = context; this.profile = profile; this.host = host;
            this.root = root; this.state = state;
            this.layoutId = layoutId;
        }
    }

    @Test public void actualRemoteViewsKeepContentGeometryAndStateAcrossThePresentationMatrix() throws Exception {
        target = instrumentation.getTargetContext();
        assertTrue("Only the disposable debug application may host synthetic widgets",
            target.getPackageName().endsWith(".debug"));
        Locale originalLocale=Locale.getDefault();
        Locale originalDisplay=Locale.getDefault(Locale.Category.DISPLAY);
        Locale originalFormat=Locale.getDefault(Locale.Category.FORMAT);
        capture = Boolean.parseBoolean(InstrumentationRegistry.getArguments().getString("captureWidgetDesign", "false"));
        prepareSchedule(Calendar.OCTOBER,13);
        activity = instrumentation.startActivitySync(new Intent(target, WidgetTestActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            instrumentation.runOnMainSync(() -> {
                surface = new FrameLayout(activity);
                activity.setContentView(surface);
                // English + Arabic at normal Strip size.
                for (Profile profile : NORMAL) runCase(profile, "en", 1f, "midday", true, null);
                for (Profile profile : NORMAL) runCase(profile, "ar", 1f, "midday", true, null);
                for (Profile profile : NORMAL) runCase(profile, "en", 1f, "midday-24h", false, null);

                // Same attached native hierarchy is reapplied, never replaced with a mock.
                for (Profile profile : NORMAL) runReapplySequence(profile);
                Profile[] minimums = {new Profile(0,120,88)};
                for (String language : new String[]{"en","bn","ar"}) {
                    for (Profile profile : minimums) {
                        runCase(profile,language,1f,"midday",false,null);
                        runCase(profile,language,1f,"invalid",false,null);
                    }
                }
                if (capture) {
                    captureOverview();
                    capturePickerPreviews();
                }

                // Grouped risk matrix, not a full Cartesian product. uiMode is never overridden.
                for (String language : new String[]{"en", "bn", "ar"}) {
                    for (float scale : new float[]{1f, 1.3f, 1.5f, 2f}) {
                        if (language.equals("en") && scale == 1f) continue;
                        for (Profile profile : NORMAL)
                            runCase(profile.scaled(scale), language, scale, "midday", false, null);
                    }
                }
                // Winter noon has a two-digit PM clock; early winter nights exceed ten hours.
                for(int month : new int[]{Calendar.JANUARY,Calendar.JULY}) {
                    prepareSchedule(month,1);
                    audit("seasonal-clock-check month="+(month+1));
                    for(String language : new String[]{"en","bn","ar"}) {
                        runCase(new Profile(0,120,88),language,1f,"midday",false,null);
                    }
                    if(month==Calendar.JANUARY) {
                        runCase(NORMAL[0],"en",1f,"night-start",false,null);
                        runCase(new Profile(0,120,88),"en",1f,"night-start",false,null);
                    }
                }
            });
        } finally {
            if (activity != null) instrumentation.runOnMainSync(() -> {
                if (surface != null) surface.removeAllViews();
                activity.finish();
            });
            Locale.setDefault(originalLocale);
            Locale.setDefault(Locale.Category.DISPLAY,originalDisplay);
            Locale.setDefault(Locale.Category.FORMAT,originalFormat);
            audit("summary cases=" + cases + " failures=" + failures.size()
                + " theme=" + theme(target) + " density=" + target.getResources().getDisplayMetrics().density
                + " captures=" + capture + " host=native-debug not-launcher-or-keyguard");
        }
        assertTrue("Native widget presentation defects (first 24):\n" + joinFailures(), failures.isEmpty());
    }



    /** Normal is the shipped scale; Larger is one fixed step and never shrinks below Normal. */
    @Test public void normalAndLargerKeepTypeAndEveryVariantAtTheSameBounds() throws Exception {
        target = instrumentation.getTargetContext();
        assertTrue(target.getPackageName().endsWith(".debug"));
        Locale originalLocale = Locale.getDefault();
        prepareSchedule(Calendar.OCTOBER, 13);
        activity = instrumentation.startActivitySync(new Intent(target, WidgetTestActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            instrumentation.runOnMainSync(() -> {
                surface = new FrameLayout(activity);
                activity.setContentView(surface);
                try {
                    for (String language : new String[]{"en", "ar"}) {
                        Context context = configured(language, 1f);
                        PrayerWidgetHelper.WidgetTimelineState normal = state(context, language, "midday");
                        PrayerWidgetHelper.WidgetTimelineState larger = state(context, language, "midday", true);
                        assertFalse("Normal is the existing type scale", normal.presentation.widgetLargeText);
                        assertTrue("Larger uses the approved second scale", larger.presentation.widgetLargeText);
                        for (Profile profile : NORMAL) {
                            Rendered base = render(profile, context, normal);
                            Rendered big = null;
                            try {
                                big = render(profile, context, larger);
                                assertTrue("Larger must keep every displayed value: " + profile.name(),
                                    texts(big.root).containsAll(texts(base.root)));
                                float expectedScale = WidgetLayout.LARGE_TEXT_SCALE;
                                boolean compared = false;
                                for (TextView small : textViews(base.root)) {
                                    TextView large = big.root.findViewById(small.getId());
                                    if (large == null || small.getTextSize() <= 0 || !small.getText().toString().equals(large.getText().toString())) continue;
                                    assertTrue("Larger text must never shrink: " + profile.name() + " " + resourceName(small),
                                        large.getTextSize() >= small.getTextSize() - .01f);
                                    assertEquals("Approved text scale for " + profile.name() + " " + resourceName(small),
                                        small.getTextSize() * expectedScale, large.getTextSize(),
                                        WidgetLayout.LARGE_TEXT_SCALE);
                                    compared = true;
                                }
                                assertTrue("Larger fixture must exercise real text: " + profile.name(), compared);
                                verifyTextGeometry(big.root, big.root);
                            } catch (Throwable error) {
                                throw new AssertionError("Two-size fixture failed for " + profile.name(), error);
                            } finally {
                                if (big != null) surface.removeView(big.host);
                                surface.removeView(base.host);
                            }
                        }
                    }
                } catch (Throwable error) {
                    throw new AssertionError("Normal/Larger matrix failed", error);
                }
            });
        } finally {
            instrumentation.runOnMainSync(() -> {
                surface.removeAllViews();
                activity.finish();
            });
            Locale.setDefault(originalLocale);
        }
    }

    @Test public void finalNativeCountdownReservationsCoverScaleAndSummaryReentry()
            throws Exception {
        Locale originalLocale = Locale.getDefault();
        Locale originalDisplay = Locale.getDefault(Locale.Category.DISPLAY);
        Locale originalFormat = Locale.getDefault(Locale.Category.FORMAT);
        try {
            openHost();
            // Existing winter fixture supports both one- and two-digit hours.
            prepareSchedule(Calendar.JANUARY, 1);
            instrumentation.runOnMainSync(() -> {
                try {
                    for (String language : new String[]{"en", "ar", "bn"}) {
                        for (float fontScale : new float[]{1f, 1.3f, 1.5f, 2f}) {
                            Context context = configured(language, fontScale);
                            float width = 720f * fontScale;
                            float height = 600f * fontScale;
                            for (String fixture : new String[]{"midday", "night-start"}) {
                                PrayerWidgetHelper.WidgetTimelineState normal =
                                    state(context, language, fixture);
                                PrayerWidgetHelper.WidgetTimelineState larger =
                                    state(context, language, fixture, true);
                                Rendered strip = null, bigStrip = null;
                                try {
                                    Profile stripProfile = new Profile(0, width, height);
                                    strip = checkedCountdown(stripProfile, context, normal,
                                        false, R.dimen.w_countdown_small_size);
                                    bigStrip = checkedCountdown(stripProfile, context, larger,
                                        false, R.dimen.w_countdown_small_size);

                                    for (int pass = 0; pass < 2; pass++) {
                                        PrayerWidgetHelper.WidgetTimelineState snapshot =
                                            pass == 0 ? normal : larger;
                                        // Two dp inside this snapshot's own checked regular
                                        // reservation forces the real width-based compact selection.
                                        Profile compactProfile = compactProfile(
                                            pass == 0 ? strip : bigStrip, height);
                                        Rendered compact = checkedCountdown(
                                            compactProfile, context, snapshot, true,
                                            R.dimen.w_countdown_small_size_compact);
                                        surface.removeView(compact.host);
                                    }
                                } finally {
                                    for (Rendered rendered : new Rendered[]{strip, bigStrip}) {
                                        if (rendered != null) surface.removeView(rendered.host);
                                    }
                                }
                            }
                        }
                    }
                } catch (Throwable error) {
                    record("final-countdown-reservation", error);
                }
            });
        } finally {
            closeHost();
            Locale.setDefault(originalLocale);
            Locale.setDefault(Locale.Category.DISPLAY, originalDisplay);
            Locale.setDefault(Locale.Category.FORMAT, originalFormat);
        }
        assertTrue("Final countdown reservation defects:\n" + joinFailures(), failures.isEmpty());
    }

    private Rendered checkedCountdown(Profile profile, Context context,
            PrayerWidgetHelper.WidgetTimelineState snapshot, boolean compact,
            int normalDimension) {
        WidgetLayout selected = new WidgetLayout(context, snapshot, profile.variant,
            profile.width, profile.height);
        String tag = profile.name() + "/"
            + context.getResources().getConfiguration().getLocales().get(0)
            + "/font" + context.getResources().getConfiguration().fontScale
            + "/larger=" + snapshot.presentation.widgetLargeText;
        assertEquals("Fixture must reach the intended native profile: " + tag,
            compact, selected.compact);
        assertTrue("Fixture must fit without a simpler variant: " + tag,
            selected.fitsWithinBounds());

        Rendered rendered = render(profile, context, snapshot);
        try {
            Chronometer clock = rendered.root.findViewById(COUNTDOWNS[profile.variant]);
            float scale = (snapshot.presentation.widgetLargeText ? 1.2f : 1f)
                * (snapshot.valid && snapshot.numericLocale != null
                    && java.text.NumberFormat.getIntegerInstance(snapshot.numericLocale).format(0).charAt(0) > '9' ? 1.12f : 1f);
            assertEquals("Final effective PX size: " + tag,
                context.getResources().getDimension(normalDimension) * scale,
                clock.getTextSize(), .05f);
            assertCountdownReservation(rendered);
            verifyTextGeometry(rendered.root, clock);
            return rendered;
        } catch (AssertionError | RuntimeException error) {
            surface.removeView(rendered.host);
            throw error;
        }
    }

    private static Profile compactProfile(Rendered rendered, float height) {
        Chronometer clock =
            rendered.root.findViewById(COUNTDOWNS[rendered.profile.variant]);
        View primary = rendered.root.findViewById(PRIMARY_GROUPS[rendered.profile.variant]);
        float density =
            rendered.context.getResources().getDisplayMetrics().density;
        float width = (clock.getMinWidth()
            + primary.getPaddingLeft()
            + primary.getPaddingRight()) / density - 2f;
        return new Profile(rendered.profile.variant, width, height);
    }

    private static void assertCountdownReservation(Rendered rendered) {
        Chronometer clock =
            rendered.root.findViewById(COUNTDOWNS[rendered.profile.variant]);
        PrayerWidgetHelper.WidgetTimelineState snapshot = rendered.state;
        assertTrue("Reservation oracle requires a valid native countdown", snapshot.valid);
        long seconds = Math.max(0L,
            snapshot.targetTimestamp - snapshot.now) / 1000L;
        String[] samples = {
            DateUtils.formatElapsedTime(seconds),
            DateUtils.formatElapsedTime(seconds - seconds % 3600L + 3599L),
            DateUtils.formatElapsedTime(3599L)
        };
        TextPaint paint = new TextPaint(clock.getPaint());
        float width = 0;
        int height = 0;
        for (String sample : samples) {
            float desired = Layout.getDesiredWidth(sample, paint);
            width = Math.max(width, desired);
            StaticLayout.Builder builder = StaticLayout.Builder.obtain(
                    sample, 0, sample.length(), paint,
                    Math.max(1, (int)Math.ceil(desired) + 1))
                .setTextDirection(TextDirectionHeuristics.LTR)
                .setIncludePad(clock.getIncludeFontPadding());
            if (Build.VERSION.SDK_INT >= 28) {
                builder.setUseLineSpacingFromFallbacks(clock.isFallbackLineSpacing());
            }
            StaticLayout lines = builder.build();
            assertEquals("Reference countdown must remain one native line", 1,
                lines.getLineCount());
            height = Math.max(height, lines.getHeight());
        }
        float density =
            rendered.context.getResources().getDisplayMetrics().density;
        String tag = rendered.profile.name() + "/size=" + clock.getTextSize();
        assertEquals("Countdown width reservation at final PX size: " + tag,
            Math.round(width + 2f * density), clock.getMinWidth(), 1f);
        assertEquals("Countdown height reservation at final PX size: " + tag,
            height, clock.getMinHeight(), 1f);
    }

    @Test public void launcherHostBoxesKeepEveryWidgetComplete() throws Exception {
        Locale originalLocale = Locale.getDefault();
        Locale originalDisplay = Locale.getDefault(Locale.Category.DISPLAY);
        Locale originalFormat = Locale.getDefault(Locale.Category.FORMAT);
        try {
            openHost();
            instrumentation.runOnMainSync(() -> {
                try {
                    for (String language : new String[]{"en", "ar"}) {
                        for (float scale : new float[]{1f, 1.3f, 2f}) {
                            Context context = configured(language, scale);
                            PrayerWidgetHelper.WidgetTimelineState snapshot =
                                state(context, language, "midday");
                            for (Profile box : NORMAL) {
                                for (float padding : new float[]{0f, 8f, 16f}) {
                                    // Large system fonts keep the two representative insets.
                                    if (scale > 1f && padding == 8f) continue;
                                    sweepHostBox(box, padding, context, snapshot, language, scale);
                                }
                            }
                            if (scale == 1f) {
                                for (Profile box : HOST_MINIMUMS) {
                                    sweepHostBox(box, 0f, context, snapshot, language, scale);
                                }
                            }
                        }
                    }
                } catch (Throwable error) {
                    record("launcher-host-boxes", error);
                }
            });
        } finally {
            closeHost();
            Locale.setDefault(originalLocale);
            Locale.setDefault(Locale.Category.DISPLAY, originalDisplay);
            Locale.setDefault(Locale.Category.FORMAT, originalFormat);
        }
        assertTrue("Launcher host box defects:\n" + joinFailures(), failures.isEmpty());
    }

    private void sweepHostBox(Profile box, float padding, Context context,
            PrayerWidgetHelper.WidgetTimelineState snapshot, String language, float scale) {
        float width = Math.max(1, box.width - 2 * padding);
        float height = Math.max(1, box.height - 2 * padding);
        String tag = VARIANTS[box.variant] + "-" + Math.round(width) + "x" + Math.round(height)
            + "-" + language + "-font" + scale + "-pad" + (int)padding;
        try {
            WidgetLayout model = new WidgetLayout(context, snapshot, box.variant, width, height);
            if (!model.fitsWithinBounds()) {
                audit("launcher-box-overflow " + tag);
                // A host box this tall cannot be below any provider minimum; Normal
                // text must fit it. Shorter boxes and enlarged system fonts only audit.
                if (scale == 1f && height >= 88f) {
                    record("launcher-box-overflow-" + tag, new AssertionError(
                        "Normal-font host box must keep the widget complete: " + tag));
                }
                return;
            }
            Profile profile = new Profile(box.variant, width, height);
            Rendered rendered = render(profile, context, snapshot);
            try {
                verify(rendered, language, scale, model.summaryOnly);
                verifyTextGeometry(rendered.root, rendered.root);
                assertCountdownReservation(rendered);
                if (capture) capture(rendered, "host-" + tag);
                audit("launcher-box " + tag);
            } finally {
                surface.removeView(rendered.host);
            }
        } catch (Throwable error) {
            record("launcher-box-" + tag, error);
        }
    }

    /** The 2x1 hero follows the reading edge: left in English, right in Arabic. */
    @Test public void stripHeroFollowsTheReadingEdgeInBothDirections() throws Exception {
        target = instrumentation.getTargetContext();
        assertTrue(target.getPackageName().endsWith(".debug"));
        prepareSchedule(Calendar.OCTOBER, 13);
        activity = instrumentation.startActivitySync(new Intent(target, WidgetTestActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            instrumentation.runOnMainSync(() -> {
                surface = new FrameLayout(activity);
                activity.setContentView(surface);
                try {
                    for (String language : new String[]{"en", "ar"}) {
                        Context context = configured(language, 1f);
                        boolean rtl = "ar".equals(language);
                        for (String fixture : new String[]{"midday", "warm"}) {
                            for (boolean large : new boolean[]{false, true}) {
                                PrayerWidgetHelper.WidgetTimelineState state = state(context, language, fixture, large);
                                // A host tall enough to keep the label at both text sizes.
                                Rendered rendered = render(new Profile(0, 190, 110), context, state);
                                try {
                                    TextView label = rendered.root.findViewById(R.id.tv_strip_label);
                                    View headerRow = rendered.root.findViewById(R.id.widget_header_row);
                                    View primary = rendered.root.findViewById(R.id.widget_primary_group);
                                    TextView countdown = rendered.root.findViewById(R.id.tv_strip_countdown);
                                    assertEquals("Strip direction must follow the app language",
                                        rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR,
                                        rendered.root.getLayoutDirection());
                                    Layout layout = label.getLayout();
                                    float startEdge = label.getCompoundPaddingLeft()
                                        + (rtl ? layout.getLineRight(0) : layout.getLineLeft(0));
                                    float expected = rtl ? label.getWidth() - label.getCompoundPaddingRight()
                                        : label.getCompoundPaddingLeft();
                                    assertEquals("Strip label sits on the reading edge: " + language + "/" + fixture,
                                        expected, startEdge, 1.5f);
                                    Rect card = bounds(rendered.root, rendered.root);
                                    Rect headerRect = bounds(rendered.root, headerRow);
                                    Rect clock = bounds(rendered.root, countdown);
                                    int inset = rtl ? primary.getPaddingRight() : primary.getPaddingLeft();
                                    assertEquals("Strip header row sits on the reading edge: "
                                        + language + "/" + fixture,
                                        rtl ? card.right - inset : card.left + inset,
                                        rtl ? headerRect.right : headerRect.left, 2f);
                                    assertEquals("Strip countdown shares the header reading edge: "
                                        + language + "/" + fixture,
                                        rtl ? card.right - inset : card.left + inset,
                                        rtl ? clock.right : clock.left, 2f);
                                } finally {
                                    surface.removeView(rendered.host);
                                }
                            }
                        }
                    }
                } catch (Exception error) {
                    throw new AssertionError("Strip edge-alignment fixture failed", error);
                }
            });
        } finally {
            instrumentation.runOnMainSync(() -> {
                surface.removeAllViews();
                activity.finish();
            });
        }
    }

    private PrayerWidgetHelper.WidgetTimelineState state(Context context, String language, String fixture, boolean large) throws Exception {
        PrayerWidgetHelper.WidgetTimelineState base = state(context, language, fixture);
        if (!large) return base;
        JSONObject json = base.presentation.json();
        json.put("widgetLargeText", true);
        long[] localEvents = base.timeline == null ? new long[6]
            : schedule.localEvents(base.now, zone, base.timeline.day);
        return new PrayerWidgetHelper.WidgetTimelineState(context, NativePresentation.parse(json),
            base.timeline, base.now, localEvents, base.numericLocale);
    }

    private static List<TextView> textViews(View view) {
        List<TextView> found = new ArrayList<>();
        if (view instanceof TextView) found.add((TextView)view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i = 0; i < group.getChildCount(); i++) found.addAll(textViews(group.getChildAt(i)));
        }
        return found;
    }

    private static List<String> texts(View view) {
        List<String> found = new ArrayList<>();
        for (TextView text : textViews(view)) if (text.getText().length() > 0) found.add(text.getText().toString());
        return found;
    }

    /** A short 2x1 host keeps Mizan Meridian Flood and unclipped text at both text sizes. */
    @Test public void stripKeepsItsMeridianFloodWhenTheHostIsShort() throws Exception {
        target = instrumentation.getTargetContext();
        assertTrue(target.getPackageName().endsWith(".debug"));
        prepareSchedule(Calendar.OCTOBER, 13);
        activity = instrumentation.startActivitySync(new Intent(target, WidgetTestActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            instrumentation.runOnMainSync(() -> {
                surface = new FrameLayout(activity);
                activity.setContentView(surface);
                try {
                    for (String language : new String[]{"en", "ar"}) {
                        Context context = configured(language, 1f);
                        for (boolean large : new boolean[]{false, true}) {
                            PrayerWidgetHelper.WidgetTimelineState state = state(context, language, "midday", large);
                            for (float height : new float[]{96, 72}) {
                                for (float width : new float[]{190, 160}) {
                                    Profile profile = new Profile(0, width, height);
                                    Rendered rendered = render(profile, context, state);
                                    try {
                                        ImageView backdrop = rendered.root.findViewById(R.id.iv_mizan_backdrop);
                                        assertNotNull(backdrop);
                                        String tag = language + (large ? "-larger" : "-normal")
                                            + "-" + Math.round(width) + "x" + Math.round(height);
                                        assertEquals("Backdrop must be visible: " + tag,
                                            View.VISIBLE, backdrop.getVisibility());
                                        assertEquals("Backdrop width fills card: " + tag,
                                            rendered.root.getWidth(), backdrop.getWidth());
                                        assertEquals("Backdrop height fills card: " + tag,
                                            rendered.root.getHeight(), backdrop.getHeight());
                                        verifyMizanBackdropPixels(rendered, "dark".equals(theme(context)));
                                        verifyTextGeometry(rendered.root, rendered.root);
                                    } finally {
                                        surface.removeView(rendered.host);
                                    }
                                }
                            }
                        }
                    }
                } catch (Exception error) {
                    throw new AssertionError("Short-host Mizan flood fixture failed", error);
                }
            });
        } finally {
            instrumentation.runOnMainSync(() -> {
                surface.removeAllViews();
                activity.finish();
            });
        }
    }

    /** One UI tall 2x1 cells center Mizan content vertically. */
    @Test public void oneUiAndDenseGridSizesPreserveVariantsAndCenterStrip() throws Exception {
        openHost();
        try {
            instrumentation.runOnMainSync(() -> {
                try {
                    Context context = configured("en", 1f);
                    PrayerWidgetHelper.WidgetTimelineState s = state(context, "en", "midday");
                    Rendered tallStrip = render(new Profile(0, 180, 150), context, s);
                    try {
                        View primary = tallStrip.root.findViewById(R.id.widget_primary_group);
                        Rect header = bounds(tallStrip.root, tallStrip.root.findViewById(R.id.widget_header_row));
                        Rect clock = bounds(tallStrip.root, tallStrip.root.findViewById(R.id.tv_strip_countdown));
                        int topSurplus = header.top - primary.getPaddingTop();
                        int bottomSurplus = tallStrip.root.getHeight() - primary.getPaddingBottom() - clock.bottom;
                        assertTrue("Tall Mizan strip must center content vertically: top="
                            + topSurplus + " bottom=" + bottomSurplus, Math.abs(topSurplus - bottomSurplus) <= px(context, 4));
                        assertTrue("Header and countdown must preserve breathing room: " + (clock.top - header.bottom),
                            clock.top >= header.bottom && clock.top - header.bottom <= px(context, 16));
                    } finally {
                        surface.removeView(tallStrip.host);
                    }
                } catch (Throwable error) {
                    record("oneui-dense-grid", error);
                }
            });
        } finally {
            closeHost();
        }
        assertTrue("One UI / dense grid widget defects:\n" + joinFailures(), failures.isEmpty());
    }

    /** All 4 combinations of phone numeric locale (en/ar) x app language (en/ar). */
    @Test public void allFourPhoneAndAppLanguageCombinationsAlignAndUseBoldTypeface() throws Exception {
        openHost();
        try {
            instrumentation.runOnMainSync(() -> {
                try {
                    for (String phoneTag : new String[]{"en-US", "ar-EG"}) {
                        Locale phoneLocale = Locale.forLanguageTag(phoneTag);
                        for (String appLang : new String[]{"en", "ar"}) {
                            Configuration cfg = new Configuration(target.getResources().getConfiguration());
                            cfg.setLocale(phoneLocale);
                            cfg.fontScale = 1f;
                            Context context = target.createConfigurationContext(cfg);
                            JSONObject json = presentation(appLang, "midday").json();
                            json.put("locationName", "Riyadh");
                            NativePresentation display = NativePresentation.parse(json);
                            long now = day.dhuhr + 600000L;
                            PrayerTimeline timeline = PrayerTimeline.at(schedule, now, zone);
                            long[] events = schedule.localEvents(now, zone, timeline.day);
                            PrayerWidgetHelper.WidgetTimelineState snapshot =
                                new PrayerWidgetHelper.WidgetTimelineState(context, display, timeline, now, events, phoneLocale);
                            boolean rtl = "ar".equals(appLang);
                            for (Profile profile : new Profile[]{NORMAL[0]}) {
                                Rendered rendered = render(profile, context, snapshot);
                                try {
                                    assertEquals("Direction must follow app language: " + phoneTag + "/" + appLang,
                                        rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR,
                                        rendered.root.getLayoutDirection());
                                    Chronometer clock = rendered.root.findViewById(COUNTDOWNS[profile.variant]);
                                    assertTrue("Countdown must stay bold: " + phoneTag + "/" + appLang,
                                        clock.getTypeface() != null && clock.getTypeface().isBold());
                                    if (Build.VERSION.SDK_INT >= 26)
                                        assertNotSame("Countdown fell back to platform typeface: " + phoneTag + "/" + appLang,
                                            Typeface.DEFAULT, clock.getTypeface());
                                    verifyTextGeometry(rendered.root, rendered.root);
                                } finally {
                                    surface.removeView(rendered.host);
                                }
                            }
                        }
                    }
                } catch (Throwable error) {
                    record("four-language-matrix", error);
                }
            });
        } finally {
            closeHost();
        }
        assertTrue("4-way language/numeral matrix defects:\n" + joinFailures(), failures.isEmpty());
    }

    /** Larger widget text fits 83dp Strip across all 4 language combinations. */
    @Test public void largerWidgetTextFitsAllFourLanguageCombinationsWithoutClipping() throws Exception {
        openHost();
        try {
            instrumentation.runOnMainSync(() -> {
                try {
                    Profile[] compactBounds = {
                        new Profile(0, 160, 83)
                    };
                    for (String phoneTag : new String[]{"en-US", "ar-EG"}) {
                        Locale phoneLocale = Locale.forLanguageTag(phoneTag);
                        for (String appLang : new String[]{"en", "ar"}) {
                            Configuration cfg = new Configuration(target.getResources().getConfiguration());
                            cfg.setLocale(phoneLocale);
                            cfg.fontScale = 1f;
                            Context context = target.createConfigurationContext(cfg);
                            JSONObject json = presentation(appLang, "midday").json();
                            json.put("widgetLargeText", true);
                            NativePresentation display = NativePresentation.parse(json);
                            long now = day.dhuhr + 600000L;
                            PrayerTimeline timeline = PrayerTimeline.at(schedule, now, zone);
                            long[] events = schedule.localEvents(now, zone, timeline.day);
                            PrayerWidgetHelper.WidgetTimelineState snapshot =
                                new PrayerWidgetHelper.WidgetTimelineState(context, display, timeline, now, events, phoneLocale);
                            for (Profile profile : compactBounds) {
                                Rendered rendered = render(profile, context, snapshot);
                                try {
                                    ImageView backdrop = rendered.root.findViewById(R.id.iv_mizan_backdrop);
                                    assertNotNull("Missing Mizan backdrop", backdrop);
                                    assertTrue("Backdrop clipped on Larger text " + phoneTag + "/" + appLang + " " + profile.name(),
                                        backdrop.getHeight() <= rendered.root.getHeight() + 1);
                                    verifyTextGeometry(rendered.root, rendered.root);
                                } finally {
                                    surface.removeView(rendered.host);
                                }
                            }
                        }
                    }
                } catch (Throwable error) {
                    record("four-language-larger", error);
                }
            });
        } finally {
            closeHost();
        }
        assertTrue("4-way Larger text defects:\n" + joinFailures(), failures.isEmpty());
    }
    private void prepareSchedule(int month,int dayOfMonth) {
        zone = TimeZone.getDefault();
        Calendar date = Calendar.getInstance(zone);
        date.clear(); date.set(2026,month,dayOfMonth,12,0,0);
        // Align the synthetic location's solar day with the device's civil timezone.
        // This uses the actual calculator without changing the process timezone/clock.
        double longitude = Math.max(-180, Math.min(180, zone.getOffset(date.getTimeInMillis()) / 240000d));
        schedule = PrayerSchedule.renew(date.getTimeInMillis(), zone,
            new PrayerSchedule.Calculation(21.3891, longitude, 4, 0));
        String key = PrayerSchedule.dateKey(date);
        day = null;
        for (PrayerSchedule.Day candidate : schedule.days()) if (candidate.date.equals(key)) day = candidate;
        assertNotNull("Synthetic calculator day missing", day);
    }

    private Context configured(String language, float scale) {
        Configuration config = new Configuration(target.getResources().getConfiguration());
        Locale locale = Locale.forLanguageTag(language);
        // Serialized fixture process only. A Context alone cannot change Chronometer's
        // host-process formatter; real device policy is covered in WidgetNumeralInstrumentedTest.
        Locale.setDefault(locale);
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        config.fontScale = scale;
        return target.createConfigurationContext(config);
    }

    private NativePresentation presentation(String language,String fixture) throws Exception {
        String location=fixture.equals("midday-long-location") ? "Riyadh governorate — sample district"
            : language.equals("ar") ? "نموذج" : language.equals("bn") ? "নমুনা" : "Sample";
        JSONObject json = NativePresentation.defaults(location).json();
        json.put("language", language);
        json.put("direction", language.equals("ar") ? "rtl" : "ltr");
        json.put("timeFormat", "12h");
        JSONObject labels = json.getJSONObject("labels");
        if (language.equals("ar")) {
            String[] names = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
            for (int i = 0; i < PRAYERS.length; i++) labels.put(PRAYERS[i], names[i]);
            labels.put("now", "الآن"); labels.put("current", "الصلاة الحالية");
            labels.put("next", "الصلاة القادمة"); labels.put("in", "بعد"); labels.put("at", "عند");
            labels.put("startsIn", "يبدأ بعد");
            labels.put("iqama", "إقامة");
            labels.put("am", "ص"); labels.put("pm", "م");
            labels.put("remainingHours", "{{hours}} س {{minutes}} د");
            labels.put("remainingMinutes", "{{minutes}} د");
            labels.put("recovery", "افتح مؤذّن لاستعادة إعدادات الصلاة");
            String[] arabicMonths = {"محرم", "صفر", "ربيع الأول", "ربيع الثاني",
                "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال",
                "ذو القعدة", "ذو الحجة"};
            JSONArray months = json.getJSONArray("months");
            for (int i = 0; i < arabicMonths.length; i++) months.put(i, arabicMonths[i]);
        } else if (language.equals("bn")) {
            String[] names = {"ফজর", "সূর্যোদয়", "যোহর", "আসর", "মাগরিব", "ইশা"};
            for (int i = 0; i < PRAYERS.length; i++) labels.put(PRAYERS[i], names[i]);
            labels.put("now", "এখন"); labels.put("current", "বর্তমান সালাত");
            labels.put("in", "বাকি"); labels.put("at", "সময়");
            labels.put("iqama", "ইকামত");
            labels.put("am", "পূর্বাহ্ণ"); labels.put("pm", "অপরাহ্ণ");
            labels.put("recovery", "নামাজের সেটিংস ফেরাতে মুয়াজ্জিন খুলুন");
        }
        return NativePresentation.parse(json);
    }

    private PrayerWidgetHelper.WidgetTimelineState state(Context context, String language, String fixture) throws Exception {
        long now;
        switch (fixture) {
            case "midday":
            case "midday-long-location":
            case "midday-24h": now = day.dhuhr + (day.asr - day.dhuhr) / 3; break;
            case "asr": now = day.asr + (day.maghrib - day.asr) / 3; break;
            case "fajr": now = day.fajr + (day.sunrise - day.fajr) / 3; break;
            case "maghrib": now = day.maghrib + (day.isha - day.maghrib) / 3; break;
            case "isha": now = day.isha + Math.min(30 * 60000L, (day.nextFajr - day.isha) / 3); break;
            case "night-start": now = day.isha + 1000; break;
            case "gold": now = day.asr - 20 * 60000L; break;
            case "amber": now = day.asr - 10 * 60000L; break;
            case "soft-red": now = day.asr - 2 * 60000L; break;
            case "warm": now = day.asr - 5 * 60000L; break;
            case "no-current": now = day.sunrise + (day.dhuhr - day.sunrise) / 2; break;
            case "overnight": now = day.fajr - 3600000L; break;
            case "invalid": now = schedule.validUntil; break;
            default: throw new IllegalArgumentException(fixture);
        }
        PrayerTimeline timeline = PrayerTimeline.at(schedule, now, zone);
        if (fixture.equals("invalid")) assertNull(timeline); else assertNotNull(timeline);
        long[] localEvents = timeline == null ? new long[6] : schedule.localEvents(now, zone, timeline.day);
        NativePresentation display = presentation(language,fixture);
        if (fixture.endsWith("-24h")) {
            JSONObject json = display.json(); json.put("timeFormat", "24h");
            display = NativePresentation.parse(json);
        }
        PrayerWidgetHelper.WidgetTimelineState result = new PrayerWidgetHelper.WidgetTimelineState(
            context, display, timeline, now, localEvents,
            context.getResources().getConfiguration().getLocales().get(0));
        if (fixture.startsWith("midday")) {
            assertEquals("dhuhr", result.activePrayerId); assertEquals("asr", result.nextPrayerId);
            assertTrue("Fixture must exercise an hour-bearing countdown", result.targetTimestamp - now > 3600000L);
        } else if (fixture.equals("warm")) assertTrue(result.isWarm);
        else if(fixture.equals("night-start")) {
            assertEquals("isha",result.activePrayerId);
            assertTrue("Fixture must exercise a two-digit hour countdown",result.targetTimestamp-now>10*3600000L);
        }
        else if (fixture.equals("asr")) assertEquals("asr", result.activePrayerId);
        else if (fixture.equals("fajr") || fixture.equals("maghrib") || fixture.equals("isha"))
            assertEquals(fixture, result.activePrayerId);
        else if (fixture.equals("no-current")) assertEquals("", result.activePrayerId);
        else if (fixture.equals("overnight")) {
            assertEquals("isha", result.activePrayerId); assertEquals("fajr", result.nextPrayerId);
            assertNotEquals("Overnight Isha must not highlight this civil day's future Isha",
                result.startTimestamp, result.ishaTs);
        }
        return result;
    }

    private Rendered render(Profile profile, Context context, PrayerWidgetHelper.WidgetTimelineState state) {
        return render(profile, profile.variant, context, state);
    }

    private Rendered render(Profile request, int expectedVariant, Context context,
                            PrayerWidgetHelper.WidgetTimelineState state) {
        Profile profile = new Profile(expectedVariant, request.width, request.height);
        FrameLayout host = new FrameLayout(context);
        host.setBackgroundColor(theme(context).equals("dark") ? 0xff182030 : 0xffe0d6c2);
        RemoteViews remote = PrayerWidgetHelper.createWidgetViews(context, state, request.variant, profile.width, profile.height);
        View applied = remote.apply(context, host);
        assertNotNull("RemoteViews did not inflate", applied);
        host.addView(applied, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        surface.addView(host, new FrameLayout.LayoutParams(px(context, profile.width), px(context, profile.height)));
        layoutHost(host, context, profile);
        ViewGroup root = applied.findViewById(ROOTS[profile.variant]);
        assertNotNull("Wrong/information-reducing composition for " + profile.name(), root);
        return new Rendered(context, profile, host, root, state, remote.getLayoutId());
    }

    private void layoutHost(FrameLayout host, Context context, Profile profile) {
        int width = px(context, profile.width), height = px(context, profile.height);
        ViewGroup.LayoutParams params=host.getLayoutParams();
        if(params.width!=width || params.height!=height) {
            params.width=width; params.height=height; host.setLayoutParams(params);
        }
        host.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        host.layout(0, 0, width, height);
    }

    private Rendered runCase(Profile profile, String language, float scale, String fixture,
                         boolean saveCapture, Rendered previous) {
        return runCase(profile,language,scale,fixture,saveCapture,previous,false);
    }

    private Rendered runCase(Profile profile, String language, float scale, String fixture,
                         boolean saveCapture, Rendered previous,boolean summaryOnly) {
        String name = profile.name() + "-" + language + "-font" + scale + "-" + fixture
            + (previous == null ? "" : "-reapply");
        Rendered rendered = null;
        cases++;
        try {
            Context context = previous == null ? configured(language, scale) : previous.context;
            PrayerWidgetHelper.WidgetTimelineState state = state(context, language, fixture);
            if (previous == null) rendered = render(profile, context, state);
            else {
                RemoteViews remote = PrayerWidgetHelper.createWidgetViews(context, state, profile.variant, profile.width, profile.height);
                ViewGroup root;
                if (remote.getLayoutId() == previous.layoutId) {
                    remote.reapply(context, previous.root);
                    compatibleReapplies[profile.variant]++;
                    root = previous.root;
                } else {
                    // AppWidgetHostView also reinflates when a responsive resource changes.
                    View applied = remote.apply(context, previous.host);
                    previous.host.removeAllViews();
                    previous.host.addView(applied, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    root = applied.findViewById(ROOTS[profile.variant]);
                    assertNotNull("Composition change lost the variant root", root);
                }
                layoutHost(previous.host, context, profile);
                rendered = new Rendered(context, profile, previous.host, root, state, remote.getLayoutId());
            }
            verify(rendered, language, scale, summaryOnly);
        } catch (Throwable error) {
            record(name, error);
        } finally {
            // Capture after assertions too: failures must not make visual evidence unobtainable.
            if (rendered != null) {
                if (capture && (saveCapture || !failures.isEmpty() && failures.get(failures.size() - 1).startsWith(name + ":")))
                    capture(rendered, name);
                if (previous == null) surface.removeView(rendered.host);
            }
        }
        return rendered == null ? previous : rendered;
    }

    private void runReapplySequence(Profile profile) {
        String prefix = profile.name() + "-reapply";
        Rendered rendered = null;
        try {
            Context context = configured("en", 1f);
            rendered = render(profile, context, state(context, "en", "midday"));
            for (String fixture : new String[]{"gold","amber","soft-red","midday","warm","midday",
                    "asr","maghrib","isha","fajr","no-current","overnight","invalid","midday"}) {
                boolean stageCapture=fixture.equals("gold")||fixture.equals("amber")||fixture.equals("soft-red");
                rendered = runCase(profile, "en", 1f, fixture, stageCapture, rendered);
                // Compare visible presentation against a fresh application of the same state.
                PrayerWidgetHelper.WidgetTimelineState next = state(context, "en", fixture);
                Rendered fresh = null;
                try {
                    fresh = render(profile, context, next);
                    assertEquivalent(rendered.root, fresh.root);
                } finally {
                    if (fresh != null) surface.removeView(fresh.host);
                }
            }
            assertTrue("No compatible native reapply was exercised for " + profile.name(),
                compatibleReapplies[profile.variant] > 0);
            audit("reapply variant=" + VARIANTS[profile.variant] + " compatible=" + compatibleReapplies[profile.variant]);
        } catch (Throwable error) {
            record(prefix, error);
        } finally {
            if (rendered != null) surface.removeView(rendered.host);
        }
    }

    private static boolean effectiveNight(Rendered rendered) {
        String themeMode = rendered.state.presentation.theme;
        return "dark".equals(themeMode)
            || ("system".equals(themeMode) && "dark".equals(theme(rendered.context)));
    }

    private void verifyMizanBackdropPixels(Rendered rendered, boolean nightMode) {
        ImageView bg = rendered.root.findViewById(BACKDROPS[rendered.profile.variant]);
        assertNotNull("Missing Mizan backdrop ImageView", bg);
        assertEquals("Mizan backdrop must stay visible", View.VISIBLE, bg.getVisibility());
        Drawable d = bg.getDrawable();
        assertTrue("Mizan backdrop must hold a BitmapDrawable", d instanceof BitmapDrawable);
        Bitmap bmp = ((BitmapDrawable) d).getBitmap();
        assertNotNull("Mizan backdrop Bitmap missing", bmp);

        Context expectedCtx = themed(nightMode);
        PrayerWidgetHelper.WidgetTimelineState s = rendered.state;
        PrayerWidgetHelper.HeaderTone tone = PrayerWidgetHelper.headerTone(s);
        boolean compactRadius = rendered.profile.height > 0f && rendered.profile.height <= 68f;
        boolean rtl = "rtl".equals(s.presentation.direction);

        if (s.progressStage == WidgetProgress.UNAVAILABLE) {
            int expectedSurface = expectedCtx.getColor(R.color.w_mizan_surface);
            int y = bmp.getHeight() / 2;
            assertEquals("Recovery left interior keeps clean surface",
                expectedSurface, bmp.getPixel(bmp.getWidth() / 4, y));
            assertEquals("Recovery right interior keeps clean surface",
                expectedSurface, bmp.getPixel((bmp.getWidth() * 3) / 4, y));
            return;
        }

        int floodColorRes;
        int surfaceColorRes;
        switch (tone) {
            case URGENT:
                floodColorRes = R.color.w_mizan_flood_warm;
                surfaceColorRes = R.color.w_warm_surface;
                break;
            case APPROACHING_WARM:
                floodColorRes = R.color.w_mizan_flood_warm;
                surfaceColorRes = R.color.w_mizan_surface;
                break;
            case APPROACHING:
                floodColorRes = R.color.w_mizan_flood_gold;
                surfaceColorRes = R.color.w_mizan_surface;
                break;
            case CALM:
            default:
                floodColorRes = R.color.w_mizan_flood_calm;
                surfaceColorRes = R.color.w_mizan_surface;
                break;
        }

        int[] fx = WidgetMizanBackdrop.floodAndSurfaceSampleX(
            expectedCtx, rendered.profile.width, rendered.profile.height, compactRadius, s.progress, rtl);
        if (s.progress >= 200 && s.progress <= 820) {
            assertEquals("Mizan flood matches HeaderTone " + tone + " rtl=" + rtl,
                expectedCtx.getColor(floodColorRes), bmp.getPixel(fx[0], fx[2]));
            assertEquals("Mizan unfilled surface matches HeaderTone " + tone + " rtl=" + rtl,
                expectedCtx.getColor(surfaceColorRes), bmp.getPixel(fx[1], fx[2]));
        }

        float capEm = WidgetMizanBackdrop.capEmergence(
            expectedCtx, rendered.profile.width, rendered.profile.height, compactRadius, s.progress, rtl);
        int[] capPt = WidgetMizanBackdrop.capSamplePoint(
            expectedCtx, rendered.profile.width, rendered.profile.height, compactRadius, s.progress, rtl);
        int expectedCap = expectedFill(expectedCtx, s);
        if (capEm >= 0.99f) {
            assertChannelDelta("Mizan meridian cap matches OKLab sample at progress " + s.progress,
                expectedCap, bmp.getPixel(capPt[0], capPt[1]), 1);
        } else if (capEm <= 0.01f) {
            assertNotEquals("Corner-faded meridian hides harsh cap at progress " + s.progress,
                expectedCap, bmp.getPixel(capPt[0], capPt[1]));
        }
    }

    private static int expectedFill(Context context, PrayerWidgetHelper.WidgetTimelineState state) {
        WidgetProgressColor.Palette palette = "dark".equals(theme(context))
            ? WidgetProgressPalette.dark(context) : WidgetProgressPalette.light(context);
        return WidgetProgressColor.sample(palette, state.startTimestamp, state.targetTimestamp, state.now);
    }

    private void verify(Rendered rendered, String language, float scale) {
        verify(rendered,language,scale,false);
    }

    private void verify(Rendered rendered, String language, float scale,boolean summaryOnly) {
        Profile p = rendered.profile;
        ViewGroup root = rendered.root;
        PrayerWidgetHelper.WidgetTimelineState s = rendered.state;
        assertEquals("Configured theme was lost", theme(target), theme(root.getContext()));
        assertEquals("Imported layout direction", language.equals("ar") ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR,
            root.getLayoutDirection());
        assertTrue("Whole root lost its open-app click action", root.isClickable() && root.hasOnClickListeners());
        Chronometer clock = root.findViewById(COUNTDOWNS[p.variant]);
        assertNotNull(clock);
        assertEquals("Configuration font scale did not reach actual inflated native views", scale,
            clock.getResources().getConfiguration().fontScale, .001f);
        assertEquals("Configuration locale did not reach actual inflated native views", language,
            clock.getResources().getConfiguration().getLocales().get(0).getLanguage());
        assertTrue("Native countdown direction changed", clock.isCountDown());
        assertEquals("Native countdown base changed", s.chronometerBase, clock.getBase());
        if ("ar".equals(language) && s.valid) {
            assertTrue("Arabic countdown label lost its particle: " + s.label, s.label.contains("بعد"));
            assertTrue("Arabic current label lost its wording: " + s.footerText,
                s.footerText.startsWith("الآن") || s.footerText.contains("الصلاة الحالية"));
            assertTrue("Arabic context line lost its particle: " + s.contextLine2,
                s.contextLine2.contains("عند"));
            assertTrue("Arabic summary lost its separator: " + s.summaryText,
                s.summaryText.contains("·"));
            assertTrue("Arabic lock line lost its particle: " + s.lockTime,
                s.lockTime.startsWith("عند"));
            assertFalse("Arabic widget leaked English clock markers: " + s.nextTime,
                s.nextTime.contains("AM") || s.nextTime.contains("PM"));
            assertFalse("Arabic context leaked English clock markers: " + s.contextLine2,
                s.contextLine2.contains("AM") || s.contextLine2.contains("PM"));
            assertFalse("Arabic summary leaked English clock markers: " + s.summaryText,
                s.summaryText.contains("AM") || s.summaryText.contains("PM"));
            assertTrue("Arabic Hijri month did not reach the widget: " + s.hijriText,
                s.hijriText.matches(".*[\\u0600-\\u06FF].*"));
        }
        if (s.valid) {
            long displayedSeconds = parseCountdown(clock.getText().toString());
            long expectedSeconds = Math.max(0, (s.chronometerBase - SystemClock.elapsedRealtime() + 999) / 1000);
            assertTrue("Countdown is incomplete or stale: " + clock.getText(), Math.abs(displayedSeconds - expectedSeconds) <= 2);
            assertCountdownReservation(rendered);
        } else assertEquals("Stopped recovery countdown", "—", clock.getText().toString());

        if (p.variant < 5) {
            text(root, LABELS[p.variant], s.label);
            PrayerWidgetHelper.HeaderTone tone = PrayerWidgetHelper.headerTone(s);
            View dot = root.findViewById(R.id.iv_strip_dot);
            assertEquals("Mizan dot visible strictly for URGENT",
                tone == PrayerWidgetHelper.HeaderTone.URGENT ? View.VISIBLE : View.GONE,
                dot.getVisibility());
            boolean nightMode = effectiveNight(rendered);
            int expectedLabelColor;
            switch (tone) {
                case URGENT:
                case APPROACHING_WARM:
                    expectedLabelColor = rendered.context.getColor(
                        nightMode ? R.color.w_dark_warm_text : R.color.w_light_warm_text);
                    break;
                case APPROACHING:
                    expectedLabelColor = rendered.context.getColor(
                        nightMode ? R.color.w_dark_gold_text : R.color.w_light_gold_text);
                    break;
                case RECOVERY:
                    expectedLabelColor = rendered.context.getColor(
                        nightMode ? R.color.w_dark_text_primary : R.color.w_light_text_primary);
                    break;
                case CALM:
                default:
                    expectedLabelColor = rendered.context.getColor(
                        nightMode ? R.color.w_dark_accent : R.color.w_light_accent);
                    break;
            }
            assertEquals("Label tone color matches HeaderTone: " + tone,
                expectedLabelColor, ((TextView) root.findViewById(LABELS[p.variant])).getCurrentTextColor());
            CharSequence desc = root.getContentDescription();
            assertNotNull("Root contentDescription missing", desc);
            assertEquals("Root contentDescription matches summary",
                s.valid ? s.summaryText : s.label, desc.toString());

            verifyMizanBackdropPixels(rendered, nightMode);
        }
        verifyTextGeometry(root, root);
    }

    @Test public void bundledWidgetTypefaceIsAvailableOnSupportedApis() {
        assumeTrue("Bundled font resources require API 26+", Build.VERSION.SDK_INT >= 26);
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Typeface regular = WidgetTypeface.regular(context);
        Typeface bold = WidgetTypeface.bold(context);
        assertNotNull("Regular widget typeface missing", regular);
        assertNotNull("Bold widget typeface missing", bold);
        assertNotSame("Regular widget typeface fell back to the platform face",
            Typeface.DEFAULT, regular);
        assertNotSame("Bold widget typeface resolved to the regular face", regular, bold);
    }

    /** Native-host proof of Mizan OKLab meridian caps across every anchor and interior midpoint. */
    @Test public void approvedPaletteDrivesEveryAnchorAndInteriorOnTheNewPath() throws Exception {
        openHost();
        try {
            auditFillContrast();
            instrumentation.runOnMainSync(() -> {
                try {
                    for (boolean night : new boolean[]{false, true}) {
                        Context context = themed(night);
                        int[] anchors = night ? DARK_PALETTE : LIGHT_PALETTE;
                        int[] interior = night ? DARK_INTERIOR : LIGHT_INTERIOR;
                        for (int anchor = 0; anchor <= 11; anchor++) {
                            long now = anchor == 11 ? day.asr - 1
                                : day.dhuhr + Math.round((day.asr - day.dhuhr) * (anchor / 11.0));
                            Rendered rendered = render(NORMAL[0], context,
                                stateAt(context, now, "en"));
                            float capEm = WidgetMizanBackdrop.capEmergence(
                                context, NORMAL[0].width, NORMAL[0].height, false, rendered.state.progress, false);
                            if (capEm >= 0.99f) {
                                assertMizanCapFill(rendered, night, anchors[anchor], 1);
                            } else if (capEm <= 0.01f) {
                                Bitmap bmp = ((BitmapDrawable) ((ImageView) rendered.root.findViewById(BACKDROPS[0])).getDrawable()).getBitmap();
                                int[] pt = WidgetMizanBackdrop.capSamplePoint(
                                    context, NORMAL[0].width, NORMAL[0].height, false, rendered.state.progress, false);
                                assertNotEquals("Anchor " + anchor + " fades cap smoothly inside corner",
                                    anchors[anchor], bmp.getPixel(pt[0], pt[1]));
                            }
                            if (capture) capture(rendered,
                                "progress-" + (night ? "dark" : "light") + "-anchor" + anchor);
                            surface.removeView(rendered.host);
                        }
                        for (int segment = 1; segment <= 10; segment++) {
                            Rendered rendered = renderVariant(context, 0, (segment + 0.5) / 11.0, "en");
                            float capEm = WidgetMizanBackdrop.capEmergence(
                                context, NORMAL[0].width, NORMAL[0].height, false, rendered.state.progress, false);
                            if (capEm >= 0.99f) {
                                assertMizanCapFill(rendered, night, interior[segment], 1);
                            }
                            if (capture) capture(rendered,
                                "progress-" + (night ? "dark" : "light") + "-interior" + segment);
                            surface.removeView(rendered.host);
                        }
                        // Verify unified start-and-finish natural corner fade in both LTR and RTL
                        int surfaceColor = context.getColor(R.color.w_mizan_surface);
                        int calmFlood = context.getColor(R.color.w_mizan_flood_calm);
                        int warmFlood = context.getColor(R.color.w_mizan_flood_warm);
                        for (String lang : new String[]{"en", "ar"}) {
                            boolean rtl = "ar".equals(lang);
                            Rendered atStart = renderVariant(context, 0, 0.0, lang);
                            Bitmap startBmp = ((BitmapDrawable) ((ImageView) atStart.root.findViewById(BACKDROPS[0])).getDrawable()).getBitmap();
                            assertEquals("0% start has zero corner cap emergence (" + lang + ")", 0f,
                                WidgetMizanBackdrop.capEmergence(context, NORMAL[0].width, NORMAL[0].height, false, 0, rtl), 0.001f);
                            assertEquals("0% start stays pure unfilled surface (" + lang + ")", surfaceColor,
                                startBmp.getPixel(startBmp.getWidth() / 2, startBmp.getHeight() / 2));
                            if (capture) capture(atStart, "corner-start-0-" + lang + "-" + (night ? "dark" : "light"));
                            surface.removeView(atStart.host);

                            Rendered early = renderVariant(context, 0, 0.05, lang);
                            Bitmap earlyBmp = ((BitmapDrawable) ((ImageView) early.root.findViewById(BACKDROPS[0])).getDrawable()).getBitmap();
                            assertEquals("5% early start keeps caps hidden inside curve (" + lang + ")", 0f,
                                WidgetMizanBackdrop.capEmergence(context, NORMAL[0].width, NORMAL[0].height, false, early.state.progress, rtl), 0.001f);
                            int farX = rtl ? earlyBmp.getWidth() / 4 : (earlyBmp.getWidth() * 3) / 4;
                            assertEquals("5% far side stays pure surface (" + lang + ")", surfaceColor,
                                earlyBmp.getPixel(farX, earlyBmp.getHeight() / 2));
                            if (capture) capture(early, "corner-start-5-" + lang + "-" + (night ? "dark" : "light"));
                            surface.removeView(early.host);

                            Rendered emerging = renderVariant(context, 0, 0.14, lang);
                            if (capture) capture(emerging, "corner-emerge-14-" + lang + "-" + (night ? "dark" : "light"));
                            surface.removeView(emerging.host);

                            Rendered mid = renderVariant(context, 0, 0.50, lang);
                            assertMizanCapFill(mid, night, expectedFill(context, mid.state), 1);
                            Bitmap midBmp = ((BitmapDrawable) ((ImageView) mid.root.findViewById(BACKDROPS[0])).getDrawable()).getBitmap();
                            int midFloodX = rtl ? (midBmp.getWidth() * 3) / 4 : midBmp.getWidth() / 4;
                            assertEquals("50% flood stays crisp (" + lang + ")", calmFlood,
                                midBmp.getPixel(midFloodX, midBmp.getHeight() / 2));
                            surface.removeView(mid.host);

                            Rendered nearEnd = renderVariant(context, 0, 0.95, lang);
                            assertEquals("95% near-finish dissolves caps before corner (" + lang + ")", 0f,
                                WidgetMizanBackdrop.capEmergence(context, NORMAL[0].width, NORMAL[0].height, false, nearEnd.state.progress, rtl), 0.001f);
                            if (capture) capture(nearEnd, "corner-finish-95-" + lang + "-" + (night ? "dark" : "light"));
                            surface.removeView(nearEnd.host);

                            Rendered atFinish = renderVariant(context, 0, 0.995, lang);
                            Bitmap finishBmp = ((BitmapDrawable) ((ImageView) atFinish.root.findViewById(BACKDROPS[0])).getDrawable()).getBitmap();
                            assertEquals("99.5% finish keeps caps dissolved (" + lang + ")", 0f,
                                WidgetMizanBackdrop.capEmergence(context, NORMAL[0].width, NORMAL[0].height, false, atFinish.state.progress, rtl), 0.001f);
                            int endEdgeX = rtl ? Math.max(8, finishBmp.getWidth() / 16) : Math.min(finishBmp.getWidth() - 9, (finishBmp.getWidth() * 15) / 16);
                            assertChannelDelta("99.5% finish smoothly completes flood into end edge (" + lang + ")",
                                warmFlood, finishBmp.getPixel(endEdgeX, finishBmp.getHeight() / 2), 6);
                            if (capture) capture(atFinish, "corner-finish-99-" + lang + "-" + (night ? "dark" : "light"));
                            surface.removeView(atFinish.host);
                        }
                        for (String language : new String[]{"en", "ar"}) {
                            Rendered rendered = renderVariant(context, 0, 6.5 / 11.0, language);
                            assertMizanCapFill(rendered, night, expectedFill(context, rendered.state), 1);
                            surface.removeView(rendered.host);
                        }
                    }
                } catch (Throwable error) {
                    record("progress-palette", error);
                }
            });
        } finally {
            closeHost();
        }
        assertTrue("Sampled Mizan cap defects:\n" + joinFailures(), failures.isEmpty());
    }

    @Test public void hostConfigurationSelectsThePaletteWithoutAnotherDispatch() throws Exception {
        assumeTrue("Host configuration switching requires API 31+", Build.VERSION.SDK_INT >= 31);
        openHost();
        try {
            instrumentation.runOnMainSync(() -> {
                try {
                    Context light = themed(false), dark = themed(true);
                    PrayerWidgetHelper.WidgetTimelineState state = fractionState(light, 6.0 / 11.0, "en");
                    RemoteViews remote = PrayerWidgetHelper.createWidgetViews(light, state, 0, 160, 96);
                    Rendered lightRender = renderRemote(remote, light, state);
                    Rendered darkRender = renderRemote(remote, dark, state);
                    assertMizanCapFill(lightRender, false, LIGHT_PALETTE[6], 0);
                    assertMizanCapFill(darkRender, true, DARK_PALETTE[6], 0);
                    assertEquals("Host theme must not change elapsed fill",
                        lightRender.state.progress, darkRender.state.progress);
                    remote.reapply(dark, darkRender.root);
                    assertMizanCapFill(darkRender, true, DARK_PALETTE[6], 0);
                    if (capture) {
                        capture(lightRender, "progress-theme-light-host");
                        capture(darkRender, "progress-theme-dark-host");
                    }
                    surface.removeView(lightRender.host);
                    surface.removeView(darkRender.host);

                    // P0 regression guard: API 31+ system-theme Iqama gold accent must swap
                    // instantaneously on host Dark/Light switch without rebuilding RemoteViews.
                    NativePresentation.IqamaConfig iqamaCfg = NativePresentation.IqamaConfig.gaps(true, 25, 20, 20, 10, 20);
                    long iqamaNow = day.isha + 7 * 60000L;
                    PrayerTimeline iqamaTimeline = PrayerTimeline.at(schedule, iqamaNow, zone, iqamaCfg);
                    org.json.JSONObject sysPresJson = presentation("en", "midday").json();
                    sysPresJson.put("theme", "system");
                    sysPresJson.put("iqama", iqamaCfg.json());
                    NativePresentation sysIqamaPres = NativePresentation.parse(sysPresJson);
                    PrayerWidgetHelper.WidgetTimelineState iqamaState = new PrayerWidgetHelper.WidgetTimelineState(
                        light, sysIqamaPres, iqamaTimeline, iqamaNow,
                        schedule.localEvents(iqamaNow, zone, iqamaTimeline.day),
                        light.getResources().getConfiguration().getLocales().get(0));
                    RemoteViews iqamaRemote = PrayerWidgetHelper.createWidgetViews(light, iqamaState, 0, 160, 96);
                    Rendered iqamaLight = renderRemote(iqamaRemote, light, iqamaState);
                    Rendered iqamaDark = renderRemote(iqamaRemote, dark, iqamaState);
                    try {
                        TextView accentLight = iqamaLight.root.findViewById(R.id.tv_strip_label_accent);
                        TextView accentDark = iqamaDark.root.findViewById(R.id.tv_strip_label_accent);
                        assertEquals("System-theme Iqama word resolves light gold without re-dispatch",
                            light.getColor(R.color.w_light_iqama_text), accentLight.getCurrentTextColor());
                        assertEquals("System-theme Iqama word resolves dark gold without re-dispatch",
                            dark.getColor(R.color.w_dark_iqama_text), accentDark.getCurrentTextColor());
                        TextView prefixLight = iqamaLight.root.findViewById(R.id.tv_strip_label);
                        TextView prefixDark = iqamaDark.root.findViewById(R.id.tv_strip_label);
                        assertEquals(light.getColor(R.color.w_light_accent), prefixLight.getCurrentTextColor());
                        assertEquals(dark.getColor(R.color.w_dark_accent), prefixDark.getCurrentTextColor());
                    } finally {
                        surface.removeView(iqamaLight.host);
                        surface.removeView(iqamaDark.host);
                    }

                    // Also verify API 31+ system-theme IQAMA_NOW hero swaps Light <-> Dark gold without re-dispatch.
                    long iqamaNowHit = day.isha + 20 * 60000L + 15000L;
                    PrayerTimeline nowTl = PrayerTimeline.at(schedule, iqamaNowHit, zone, iqamaCfg);
                    PrayerWidgetHelper.WidgetTimelineState nowState = new PrayerWidgetHelper.WidgetTimelineState(
                        light, sysIqamaPres, nowTl, iqamaNowHit,
                        schedule.localEvents(iqamaNowHit, zone, nowTl.day),
                        light.getResources().getConfiguration().getLocales().get(0));
                    RemoteViews nowRemote = PrayerWidgetHelper.createWidgetViews(light, nowState, 0, 160, 96);
                    Rendered nowLight = renderRemote(nowRemote, light, nowState);
                    Rendered nowDark = renderRemote(nowRemote, dark, nowState);
                    try {
                        TextView heroLight = nowLight.root.findViewById(R.id.tv_strip_now_hero);
                        TextView heroDark = nowDark.root.findViewById(R.id.tv_strip_now_hero);
                        assertEquals(light.getColor(R.color.w_light_iqama_now_hero), heroLight.getCurrentTextColor());
                        assertEquals(dark.getColor(R.color.w_dark_iqama_now_hero), heroDark.getCurrentTextColor());
                    } finally {
                        surface.removeView(nowLight.host);
                        surface.removeView(nowDark.host);
                    }
                } catch (Throwable error) {
                    record("progress-theme", error);
                }
            });
        } finally {
            closeHost();
        }
        assertTrue("Theme-qualified fill defects:\n" + joinFailures(), failures.isEmpty());
    }

    @Test public void reapplyResetsUrgentToneAndHidesRecoveryFlood() throws Exception {
        openHost();
        try {
            instrumentation.runOnMainSync(() -> {
                try {
                    Context context = themed(false);
                    PrayerWidgetHelper.WidgetTimelineState urgent = fractionState(context, 0.995, "en");
                    int urgentColor = expectedFill(context, urgent);
                    assertChannelDelta("Near-target cap", LIGHT_PALETTE[11], urgentColor, 12);
                    Rendered rendered = render(NORMAL[0], context, urgent);
                    Bitmap urgentBmp = ((BitmapDrawable) ((ImageView) rendered.root.findViewById(BACKDROPS[0])).getDrawable()).getBitmap();
                    assertEquals("Urgent finish hides corner cap smoothly", 0f,
                        WidgetMizanBackdrop.capEmergence(context, NORMAL[0].width, NORMAL[0].height, false, urgent.progress, false), 0.001f);
                    assertEquals("Urgent finish fills card in warm flood",
                        context.getColor(R.color.w_mizan_flood_warm),
                        urgentBmp.getPixel(urgentBmp.getWidth() / 2, urgentBmp.getHeight() / 2));
                    assertEquals(View.VISIBLE, rendered.root.findViewById(R.id.iv_strip_dot).getVisibility());

                    PrayerWidgetHelper.WidgetTimelineState fresh = fractionState(context, 0.05, "en");
                    RemoteViews nextStart = PrayerWidgetHelper.createWidgetViews(context, fresh, 0, 160, 96);
                    assertEquals("Reapply needs the same composition", rendered.layoutId, nextStart.getLayoutId());
                    nextStart.reapply(context, rendered.root);
                    layoutHost(rendered.host, context, rendered.profile);
                    Bitmap freshBmp = ((BitmapDrawable) ((ImageView) rendered.root.findViewById(BACKDROPS[0])).getDrawable()).getBitmap();
                    assertEquals("Fresh 5% resets warm flood to clean surface on far side",
                        context.getColor(R.color.w_mizan_surface),
                        freshBmp.getPixel((freshBmp.getWidth() * 3) / 4, freshBmp.getHeight() / 2));
                    assertEquals(View.GONE, rendered.root.findViewById(R.id.iv_strip_dot).getVisibility());

                    PrayerWidgetHelper.WidgetTimelineState calmMid = fractionState(context, 0.25, "en");
                    int calmColor = expectedFill(context, calmMid);
                    Rendered other = render(NORMAL[0], context, calmMid);
                    assertMizanCapFill(other, false, calmColor, 0);

                    RemoteViews next = PrayerWidgetHelper.createWidgetViews(context, calmMid, 0, 160, 96);
                    assertEquals("Reapply needs the same composition", rendered.layoutId, next.getLayoutId());
                    next.reapply(context, rendered.root);
                    layoutHost(rendered.host, context, rendered.profile);
                    Rendered rebound = new Rendered(context, rendered.profile, rendered.host,
                        rendered.root, calmMid, next.getLayoutId());
                    assertMizanCapFill(rebound, false, calmColor, 0);
                    assertEquals(View.GONE, rendered.root.findViewById(R.id.iv_strip_dot).getVisibility());

                    PrayerWidgetHelper.WidgetTimelineState invalid = state(context, "en", "invalid");
                    RemoteViews none = PrayerWidgetHelper.createWidgetViews(context, invalid, 0, 160, 96);
                    none.reapply(context, rendered.root);
                    layoutHost(rendered.host, context, rendered.profile);
                    Rendered rec = new Rendered(context, rendered.profile, rendered.host,
                        rendered.root, invalid, none.getLayoutId());
                    verifyMizanBackdropPixels(rec, false);
                    assertEquals("Recovery hides dot", View.GONE,
                        rendered.root.findViewById(R.id.iv_strip_dot).getVisibility());
                    if (capture) capture(rebound, "progress-reset-after-urgent");
                    surface.removeView(rendered.host);
                    surface.removeView(other.host);
                } catch (Throwable error) {
                    record("progress-reset", error);
                }
            });
        } finally {
            closeHost();
        }
        assertTrue("Mizan reset defects:\n" + joinFailures(), failures.isEmpty());
    }

    @Test public void forcedAppThemesOverrideOppositeHostsAcrossEveryVariant() throws Exception {
        openHost();
        try {
            instrumentation.runOnMainSync(() -> {
                try {
                    for (boolean hostNight : new boolean[]{false, true}) {
                        Context host = themed(hostNight);
                        String forced = hostNight ? "light" : "dark";
                        for (Profile profile : NORMAL) {
                            Rendered rendered = render(profile, host, themeState(host, forced));
                            try {
                                assertThemeOutput(rendered, !hostNight);
                                if (capture) capture(rendered, "forced-" + forced + "-" + profile.name());
                            } finally {
                                surface.removeView(rendered.host);
                            }
                        }
                    }
                } catch (Exception error) {
                    throw new AssertionError("Forced widget theme fixture failed", error);
                }
            });
        } finally {
            closeHost();
        }
    }

    @Test public void themeReapplyClearsForcedColorsAndRestoresSystemAcrossEveryVariant() throws Exception {
        openHost();
        try {
            instrumentation.runOnMainSync(() -> {
                try {
                    for (boolean hostNight : new boolean[]{false, true}) {
                        Context host = themed(hostNight);
                        for (Profile profile : NORMAL) {
                            Rendered rendered = render(profile, host, themeState(host, "dark"));
                            try {
                                assertThemeOutput(rendered, true);
                                for (String mode : new String[]{"light", "system", "light", "dark", "system"}) {
                                    PrayerWidgetHelper.WidgetTimelineState next = themeState(host, mode);
                                    RemoteViews remote = PrayerWidgetHelper.createWidgetViews(host, next,
                                        profile.variant, profile.width, profile.height);
                                    remote.reapply(host, rendered.root);
                                    layoutHost(rendered.host, host, profile);
                                    rendered = new Rendered(host, profile, rendered.host, rendered.root,
                                        next, remote.getLayoutId());
                                    assertThemeOutput(rendered, "system".equals(mode)
                                        ? hostNight : "dark".equals(mode));
                                }
                            } finally {
                                surface.removeView(rendered.host);
                            }
                        }
                    }
                } catch (Exception error) {
                    throw new AssertionError("Widget theme reapply fixture failed", error);
                }
            });
        } finally {
            closeHost();
        }
    }

    @Test public void systemThemeRemoteViewsFollowEachHostAcrossEveryVariant() throws Exception {
        // Resource-valued RemoteViews icon/color actions were added in API 31.
        // Older devices resolve colors/bitmaps on the next native dispatch.
        assumeTrue(Build.VERSION.SDK_INT >= 31);
        openHost();
        try {
            instrumentation.runOnMainSync(() -> {
                try {
                    Context dispatchContext = themed(false);
                    PrayerWidgetHelper.WidgetTimelineState snapshot = themeState(dispatchContext, "system");
                    for (Profile profile : NORMAL) {
                        RemoteViews remote = PrayerWidgetHelper.createWidgetViews(dispatchContext, snapshot,
                            profile.variant, profile.width, profile.height);
                        for (boolean hostNight : new boolean[]{false, true}) {
                            Context host = themed(hostNight);
                            Rendered rendered = renderRemote(remote, host, snapshot, profile);
                            try {
                                assertThemeOutput(rendered, hostNight);
                                remote.reapply(host, rendered.root);
                                layoutHost(rendered.host, host, profile);
                                assertThemeOutput(rendered, hostNight);
                            } finally {
                                surface.removeView(rendered.host);
                            }
                        }
                    }
                } catch (Exception error) {
                    throw new AssertionError("System widget theme fixture failed", error);
                }
            });
        } finally {
            closeHost();
        }
    }

    private PrayerWidgetHelper.WidgetTimelineState themeState(Context context, String theme) throws Exception {
        PrayerWidgetHelper.WidgetTimelineState base = fractionState(context, 6.0 / 11.0, "en");
        JSONObject json = base.presentation.json();
        json.put("theme", theme);
        return new PrayerWidgetHelper.WidgetTimelineState(context, NativePresentation.parse(json),
            base.timeline, base.now, new long[]{base.fajrTs, base.sunriseTs, base.dhuhrTs,
                base.asrTs, base.maghribTs, base.ishaTs}, base.numericLocale);
    }

    private void assertThemeOutput(Rendered rendered, boolean night) throws Exception {
        String tag = rendered.profile.name() + " expected=" + (night ? "dark" : "light");
        int variant = rendered.profile.variant;
        TextView countdown = rendered.root.findViewById(COUNTDOWNS[variant]);
        assertEquals(tag + ": actual countdown text", night ? 0xFFEEF3F0 : 0xFF14201B,
            countdown.getCurrentTextColor());
        ImageView backdrop = rendered.root.findViewById(BACKDROPS[variant]);
        assertTrue(tag + ": missing backdrop bitmap", backdrop.getDrawable() instanceof BitmapDrawable);
        Bitmap bmp = ((BitmapDrawable) backdrop.getDrawable()).getBitmap();
        int y = bmp.getHeight() / 2;
        assertEquals(tag + ": actual Mizan flood color",
            night ? 0xFF1D3C31 : 0xFFCCF5E3, bmp.getPixel(bmp.getWidth() / 4, y));
        assertEquals(tag + ": actual Mizan surface color",
            night ? 0xFF141A17 : 0xFFFCFDFC, bmp.getPixel((bmp.getWidth() * 3) / 4, y));

        Context expectedContext = themed(night);
        TextView label = rendered.root.findViewById(LABELS[variant]);
        assertEquals(tag + ": actual prayer label",
            expectedContext.getColor(R.color.w_accent), label.getCurrentTextColor());
        assertMizanCapFill(rendered, night, night ? DARK_PALETTE[6] : LIGHT_PALETTE[6], 1);
        Rendered expected = render(rendered.profile, expectedContext, themeState(expectedContext, "system"));
        try {
            assertThemeDecorations(rendered.root, expected.root);
        } finally {
            surface.removeView(expected.host);
        }
    }

    private void assertThemeDecorations(View actual, View referenceRoot) {
        if (actual.getVisibility() != View.VISIBLE) return;
        if (actual.getId() != View.NO_ID) {
            View reference = referenceRoot.findViewById(actual.getId());
            assertNotNull("Missing visible presentation element " + actual.getId(), reference);
            assertArrayEquals("Theme reapply retained a stale background at " + actual.getId(),
                drawablePixels(reference.getBackground()), drawablePixels(actual.getBackground()));
            if (actual instanceof ImageView && reference instanceof ImageView) {
                assertArrayEquals("Theme reapply retained a stale image drawable at " + actual.getId(),
                    drawablePixels(((ImageView) reference).getDrawable()),
                    drawablePixels(((ImageView) actual).getDrawable()));
            }
            if (actual instanceof TextView) {
                assertTrue("Text presentation changed kind", reference instanceof TextView);
                assertEquals("Theme reapply retained stale text color at " + actual.getId(),
                    ((TextView) reference).getCurrentTextColor(), ((TextView) actual).getCurrentTextColor());
            }
        }
        if (actual instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) actual;
            for (int i = 0; i < group.getChildCount(); i++)
                assertThemeDecorations(group.getChildAt(i), referenceRoot);
        }
    }

    @Test public void legacyBitmapFallbackRendersForcedAndSystemMizanPalettes() throws Exception {
        openHost();
        try {
            instrumentation.runOnMainSync(() -> {
                try {
                    for (boolean night : new boolean[]{false, true}) {
                        Context ctx = themed(night);
                        PrayerWidgetHelper.WidgetTimelineState calm = state(ctx, "en", "midday");
                        Bitmap calmBmp = WidgetMizanBackdrop.render(
                            ctx, night, calm, PrayerWidgetHelper.HeaderTone.CALM, 160f, 96f, false, false);
                        assertEquals("Legacy calm flood", ctx.getColor(R.color.w_mizan_flood_calm),
                            calmBmp.getPixel(calmBmp.getWidth() / 6, calmBmp.getHeight() / 2));
                        assertEquals("Legacy calm surface", ctx.getColor(R.color.w_mizan_surface),
                            calmBmp.getPixel((calmBmp.getWidth() * 5) / 6, calmBmp.getHeight() / 2));
                        calmBmp.recycle();

                        PrayerWidgetHelper.WidgetTimelineState urgent = state(ctx, "en", "warm");
                        Bitmap urgentBmp = WidgetMizanBackdrop.render(
                            ctx, night, urgent, PrayerWidgetHelper.HeaderTone.URGENT, 160f, 96f, false, false);
                        assertEquals("Legacy urgent warm flood", ctx.getColor(R.color.w_mizan_flood_warm),
                            urgentBmp.getPixel(urgentBmp.getWidth() / 2, urgentBmp.getHeight() / 2));
                        urgentBmp.recycle();
                    }
                } catch (Exception error) {
                    throw new AssertionError("Legacy Mizan bitmap fallback failed", error);
                }
            });
        } finally {
            closeHost();
        }
    }

    private void openHost() {
        target = instrumentation.getTargetContext();
        assertTrue("Only the disposable debug application may host synthetic widgets",
            target.getPackageName().endsWith(".debug"));
        capture = Boolean.parseBoolean(
            InstrumentationRegistry.getArguments().getString("captureWidgetDesign", "false"));
        prepareSchedule(Calendar.OCTOBER, 13);
        activity = instrumentation.startActivitySync(new Intent(target, WidgetTestActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        instrumentation.runOnMainSync(() -> {
            surface = new FrameLayout(activity);
            activity.setContentView(surface);
        });
    }

    private void closeHost() {
        if (activity != null) instrumentation.runOnMainSync(() -> {
            if (surface != null) surface.removeAllViews();
            activity.finish();
        });
        activity = null;
        surface = null;
    }

    /** Host-like configuration for fill selection; only the night bit differs. */
    private Context themed(boolean night) {
        Configuration configuration = new Configuration(target.getResources().getConfiguration());
        configuration.uiMode = (configuration.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
            | (night ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        return target.createConfigurationContext(configuration);
    }

    private PrayerWidgetHelper.WidgetTimelineState fractionState(Context context, double fraction,
                                                                String language) throws Exception {
        long start = day.dhuhr, targetMs = day.asr;
        return stateAt(context, start + Math.round((targetMs - start) * fraction), language);
    }

    private PrayerWidgetHelper.WidgetTimelineState stateAt(Context context, long now, String language)
            throws Exception {
        long start = day.dhuhr, targetMs = day.asr;
        PrayerTimeline timeline = PrayerTimeline.at(schedule, now, zone);
        assertNotNull("Fraction left the Dhuhr interval", timeline);
        assertEquals("Fixture must keep the same interval", start, timeline.start);
        assertEquals("Fixture must keep the same target", targetMs, timeline.target);
        long[] localEvents = schedule.localEvents(now, zone, timeline.day);
        return new PrayerWidgetHelper.WidgetTimelineState(context, presentation(language, "midday"),
            timeline, now, localEvents, context.getResources().getConfiguration().getLocales().get(0));
    }

    private Rendered renderVariant(Context context, int variant, double fraction, String language)
            throws Exception {
        return render(NORMAL[variant], context, fractionState(context, fraction, language));
    }

    private Rendered renderRemote(RemoteViews remote, Context context,
                                  PrayerWidgetHelper.WidgetTimelineState state) {
        return renderRemote(remote, context, state, NORMAL[0]);
    }

    private Rendered renderRemote(RemoteViews remote, Context context,
                                  PrayerWidgetHelper.WidgetTimelineState state, Profile profile) {
        FrameLayout host = new FrameLayout(context);
        host.setBackgroundColor("dark".equals(theme(context)) ? 0xff182030 : 0xffe0d6c2);
        View applied = remote.apply(context, host);
        assertNotNull("RemoteViews did not inflate", applied);
        host.addView(applied, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        surface.addView(host, new FrameLayout.LayoutParams(
            px(context, profile.width), px(context, profile.height)));
        layoutHost(host, context, profile);
        ViewGroup root = applied.findViewById(ROOTS[profile.variant]);
        assertNotNull("Theme host lost the variant root", root);
        return new Rendered(context, profile, host, root, state, remote.getLayoutId());
    }

    private void assertMizanCapFill(Rendered rendered, boolean night, int expected, int tolerance) {
        ImageView backdrop = rendered.root.findViewById(BACKDROPS[rendered.profile.variant]);
        assertNotNull("Missing Mizan backdrop", backdrop);
        assertEquals("Mizan backdrop must be visible", View.VISIBLE, backdrop.getVisibility());
        Drawable d = backdrop.getDrawable();
        assertTrue("Mizan backdrop must hold a BitmapDrawable", d instanceof BitmapDrawable);
        Bitmap bmp = ((BitmapDrawable) d).getBitmap();
        Context expectedCtx = themed(night);
        boolean compactRadius = rendered.profile.height > 0f && rendered.profile.height <= 68f;
        boolean rtl = "rtl".equals(rendered.state.presentation.direction);
        int[] capPt = WidgetMizanBackdrop.capSamplePoint(
            expectedCtx, rendered.profile.width, rendered.profile.height,
            compactRadius, rendered.state.progress, rtl);
        assertChannelDelta("Cap at progress " + rendered.state.progress,
            expected, bmp.getPixel(capPt[0], capPt[1]), tolerance);
    }

    private void auditFillContrast() {
        for (boolean night : new boolean[]{false, true}) {
            Context context = themed(night);
            int surfaceColor = context.getColor(R.color.w_mizan_surface);
            int floodColor = context.getColor(R.color.w_mizan_flood_calm);
            WidgetProgressColor.Palette palette = night
                ? WidgetProgressPalette.dark(context) : WidgetProgressPalette.light(context);
            double minimumSurface = Double.POSITIVE_INFINITY;
            double minimumFlood = Double.POSITIVE_INFINITY;
            for (int step = 0; step <= 11000; step++) {
                int fill = WidgetProgressColor.sample(palette, 0L, 11000L, step);
                minimumSurface = Math.min(minimumSurface, contrast(fill, surfaceColor));
                minimumFlood = Math.min(minimumFlood, contrast(fill, floodColor));
            }
            audit("mizan-cap-contrast theme=" + (night ? "dark" : "light")
                + " minSurface=" + String.format(Locale.US, "%.2f", minimumSurface)
                + " minFlood=" + String.format(Locale.US, "%.2f", minimumFlood));
            assertTrue("Mizan cap/surface contrast fell below 3:1: " + minimumSurface,
                minimumSurface >= 3.0);
            assertTrue("Mizan cap/flood contrast fell below 3:1: " + minimumFlood,
                minimumFlood >= 3.0);
        }
    }

    private static double contrast(int first, int second) {
        double a = luminance(first), b = luminance(second);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static double luminance(int color) {
        return 0.2126 * linearChannel(color >> 16) + 0.7152 * linearChannel(color >> 8)
            + 0.0722 * linearChannel(color);
    }

    private static double linearChannel(int raw) {
        double value = (raw & 0xFF) / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    private static void assertChannelDelta(String message, int expected, int actual, int tolerance) {
        for (int shift : new int[]{16, 8, 0}) {
            int delta = Math.abs(((expected >> shift) & 0xFF) - ((actual >> shift) & 0xFF));
            assertTrue(message + " expected " + Integer.toHexString(expected) + " but was "
                + Integer.toHexString(actual), delta <= tolerance);
        }
    }

    private void verifyTextGeometry(ViewGroup root, View view) {
        if (view.getVisibility() != View.VISIBLE) return;
        if (view instanceof TextView) {
            TextView text = (TextView)view;
            if (text.getText().length() > 0) {
                String label = resourceName(text) + " '" + text.getText() + "'";
                if (Build.VERSION.SDK_INT >= 26) {
                    assertNotSame("Widget text fell back to the platform typeface: " + label,
                        Typeface.DEFAULT, text.getTypeface());
                }
                Layout layout = text.getLayout();
                assertNotNull("No native text layout: " + label, layout);
                assertTrue("Zero-size text: " + label, text.getWidth() > 0 && text.getHeight() > 0);
                int width = text.getWidth() - text.getCompoundPaddingLeft() - text.getCompoundPaddingRight();
                int height = text.getHeight() - text.getCompoundPaddingTop() - text.getCompoundPaddingBottom();
                assertTrue("Clipped linebox: " + label + " required=" + layout.getHeight() + " available=" + height,
                    layout.getHeight() <= height + 1);
                assertEquals("Native layout lost trailing text: " + label, text.getText().length(),
                    layout.getLineEnd(layout.getLineCount() - 1));
                for (int line = 0; line < layout.getLineCount(); line++) {
                    assertEquals("Ellipsized critical content: " + label, 0, layout.getEllipsisCount(line));
                    assertTrue("Horizontal text clipping: " + label + " lineWidth=" + layout.getLineWidth(line) + " available=" + width,
                        layout.getLineLeft(line) >= -1 && layout.getLineRight(line) <= width + 1);
                    Rect glyphs = new Rect();
                    String content = text.getText().subSequence(layout.getLineStart(line), layout.getLineEnd(line)).toString();
                    text.getPaint().getTextBounds(content, 0, content.length(), glyphs);
                    int baseline = layout.getLineBaseline(line);
                    assertTrue("Glyph ascenders/descenders clipped: " + label,
                        baseline + glyphs.top >= -1 && baseline + glyphs.bottom <= height + 1);
                }
                View child = text;
                while (child != root) {
                    ViewGroup parent = (ViewGroup)child.getParent();
                    assertTrue("Text ancestor clips content: " + label,
                        child.getLeft() >= -1 && child.getTop() >= -1
                            && child.getRight() <= parent.getWidth() + 1 && child.getBottom() <= parent.getHeight() + 1);
                    child = parent;
                }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i = 0; i < group.getChildCount(); i++) verifyTextGeometry(root, group.getChildAt(i));
        }
    }

    private void assertEquivalent(View previous, View fresh) {
        assertEquals("Reapply visibility differs from fresh render", fresh.getVisibility(), previous.getVisibility());
        if (fresh.getVisibility() != View.VISIBLE) return;
        assertArrayEquals("Reapply retained a stale background", drawablePixels(fresh.getBackground()), drawablePixels(previous.getBackground()));
        assertEquals(fresh.getPaddingLeft(), previous.getPaddingLeft());
        assertEquals(fresh.getPaddingTop(), previous.getPaddingTop());
        assertEquals(fresh.getPaddingRight(), previous.getPaddingRight());
        assertEquals(fresh.getPaddingBottom(), previous.getPaddingBottom());
        if (fresh instanceof TextView) {
            TextView a = (TextView)previous, b = (TextView)fresh;
            // Native running countdowns can legitimately differ by a second across applications.
            if (!(fresh instanceof Chronometer)) assertEquals("Reapply retained stale text", b.getText().toString(), a.getText().toString());
            assertEquals(b.getCurrentTextColor(), a.getCurrentTextColor());
            assertEquals(b.getTextSize(), a.getTextSize(), .01f);
            assertEquals(style(b), style(a));
        }
        if (fresh instanceof ImageView && previous instanceof ImageView) {
            assertArrayEquals("Reapply retained a stale backdrop bitmap",
                drawablePixels(((ImageView) fresh).getDrawable()),
                drawablePixels(((ImageView) previous).getDrawable()));
        }
        if (fresh instanceof ViewGroup) {
            ViewGroup a = (ViewGroup)previous, b = (ViewGroup)fresh;
            assertEquals("State unexpectedly changed hierarchy", b.getChildCount(), a.getChildCount());
            for (int i = 0; i < b.getChildCount(); i++) assertEquivalent(a.getChildAt(i), b.getChildAt(i));
        }
    }

    private void capturePickerPreviews() {
        Context context = configured("en",1f);
        PrayerWidgetHelper.WidgetTimelineState snapshot;
        try { snapshot = state(context,"en","midday"); }
        catch(Exception error) { record("picker-preview-fixture",error); return; }
        for(Profile profile : NORMAL) {
            Rendered rendered = null;
            Bitmap image = null;
            String file = "widget-preview-"+VARIANTS[profile.variant]+"-"+theme(context)+".png";
            try {
                rendered = render(profile,context,snapshot);
                // Static picker artwork only; live widgets retain native text and Chronometers.
                View preview = rendered.root;
                image = Bitmap.createBitmap(preview.getWidth(),preview.getHeight(),Bitmap.Config.ARGB_8888);
                preview.draw(new Canvas(image));
                try(FileOutputStream output = new FileOutputStream(new File(target.getCacheDir(),file))) {
                    assertTrue("Picker preview PNG encoding failed",image.compress(Bitmap.CompressFormat.PNG,100,output));
                }
                audit("picker-preview variant="+VARIANTS[profile.variant]+" theme="+theme(context)
                    +" file="+file+" source=native-views");
            } catch(Throwable error) { record("picker-preview-"+profile.variant,error); }
            finally {
                if(image!=null) image.recycle();
                if(rendered!=null) surface.removeView(rendered.host);
            }
        }
    }

    private void captureOverview() {
        Rendered strip = null;
        Bitmap image = null;
        try {
            Context context = configured("en",1f);
            PrayerWidgetHelper.WidgetTimelineState snapshot = state(context,"en","midday");
            strip = render(NORMAL[0],context,snapshot);
            image = Bitmap.createBitmap(px(context,184),px(context,120),Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(image);
            canvas.drawColor(theme(context).equals("dark") ? 0xff182030 : 0xffe0d6c2);
            canvas.save(); canvas.translate(px(context,12),px(context,12)); strip.host.draw(canvas); canvas.restore();
            String file = "widget-design-overview-"+theme(context)+".png";
            try(FileOutputStream output = new FileOutputStream(new File(target.getCacheDir(),file))) {
                assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,output));
            }
            audit("capture overview theme="+theme(context)+" file="+file+" source=native-view-composite");
        } catch(Throwable error) { record("overview-capture",error); }
        finally {
            if(image!=null) image.recycle();
            if(strip!=null) surface.removeView(strip.host);
        }
    }

    private void capture(Rendered rendered, String name) {
        Bitmap bitmap = null;
        String filename = "widget-design-" + name.replace('.', '_') + "-" + theme(rendered.context) + ".png";
        try {
            bitmap = Bitmap.createBitmap(rendered.host.getWidth(), rendered.host.getHeight(), Bitmap.Config.ARGB_8888);
            rendered.host.draw(new Canvas(bitmap));
            File file = new File(target.getCacheDir(), filename);
            try (FileOutputStream output = new FileOutputStream(file)) {
                assertTrue("Native PNG encoding failed", bitmap.compress(Bitmap.CompressFormat.PNG, 100, output));
            }
            audit("capture variant=" + VARIANTS[rendered.profile.variant] + " size="
                + rendered.profile.width + "x" + rendered.profile.height + "dp pixels=" + bitmap.getWidth() + "x" + bitmap.getHeight()
                + " scale=" + rendered.context.getResources().getConfiguration().fontScale
                + " theme=" + theme(rendered.context) + " file=" + filename);
        } catch (Throwable error) {
            record("capture-" + name, error);
        } finally {
            if (bitmap != null) bitmap.recycle();
        }
    }

    private void record(String name, Throwable error) {
        String detail = error.getClass().getSimpleName() + ": " + String.valueOf(error.getMessage());
        if (error.getStackTrace().length > 0) detail += " at " + error.getStackTrace()[0];
        if (detail.length() > 700) detail = detail.substring(0, 700);
        failures.add(name + ": " + detail);
        if (failures.size() <= 24) audit("failure " + name + " " + detail);
    }
    private String joinFailures() {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < Math.min(24, failures.size()); i++) result.append(failures.get(i)).append('\n');
        return result.toString();
    }
    private void audit(String line) {
        Bundle status = new Bundle();
        status.putString(Instrumentation.REPORT_KEY_STREAMRESULT, "\nWIDGET_DESIGN " + line + "\n");
        instrumentation.sendStatus(0, status);
    }
    private static String theme(Context context) {
        return (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
            == Configuration.UI_MODE_NIGHT_YES ? "dark" : "light";
    }
    private static int px(Context context, float dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
    private static void text(View root, int id, String expected) {
        TextView text = root.findViewById(id);
        assertNotNull("Missing field " + id, text);
        assertEquals("Wrong bound critical text: " + resourceName(text), expected, text.getText().toString());
        if (!expected.isEmpty()) assertEquals("Required field hidden: " + resourceName(text), View.VISIBLE, text.getVisibility());
    }
    private static String resourceName(View view) {
        return view.getId() == View.NO_ID ? view.getClass().getSimpleName() : view.getResources().getResourceEntryName(view.getId());
    }
    private static int style(TextView view) {
        return view.getTypeface() == null ? 0 : view.getTypeface().getStyle();
    }
    private static Rect bounds(ViewGroup root, View view) {
        assertNotNull("Missing geometry subject", view);
        Rect result = new Rect(); view.getDrawingRect(result);
        root.offsetDescendantRectToMyCoords(view, result); return result;
    }
    private static int baseline(ViewGroup root, TextView text) {
        return bounds(root, text).top + text.getBaseline();
    }
    private static void assertGap(ViewGroup root, View before, View after, float maxDp, Context context) {
        Rect a = bounds(root, before), b = bounds(root, after);
        assertTrue("Incoherent group gap: " + (b.top - a.bottom),
            b.top >= a.bottom - 1 && b.top - a.bottom <= px(context, maxDp) + 1);
    }
    private static long parseCountdown(String value) {
        String[] fields = value.trim().split(":");
        assertTrue("Native countdown lost digits/colon groups: " + value, fields.length == 2 || fields.length == 3);
        long seconds = 0;
        for (String field : fields) {
            assertFalse("Empty countdown field", field.isEmpty());
            int number = 0;
            for (int i = 0; i < field.length(); i++) {
                int digit = Character.digit(field.charAt(i), 10);
                assertTrue("Non-digit in live countdown: " + value, digit >= 0);
                number = number * 10 + digit;
            }
            seconds = seconds * 60 + number;
        }
        return seconds;
    }
    private static int[] drawablePixels(Drawable drawable) {
        Bitmap image = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        if (drawable != null) {
            Rect old = new Rect(drawable.getBounds());
            drawable.setBounds(0, 0, 64, 64); drawable.draw(new Canvas(image)); drawable.setBounds(old);
        }
        int[] pixels = new int[64 * 64]; image.getPixels(pixels, 0, 64, 0, 0, 64, 64); image.recycle();
        return pixels;
    }
    private static boolean isTransparent(int[] pixels) {
        for (int pixel : pixels) if (Color.alpha(pixel) != 0) return false;
        return true;
    }

    @Test public void mizanMeridianFloodTargetTimeAndHarmonizedTonesWorkCleanly() throws Exception {
        Locale originalLocale = Locale.getDefault();
        Locale originalDisplay = Locale.getDefault(Locale.Category.DISPLAY);
        Locale originalFormat = Locale.getDefault(Locale.Category.FORMAT);
        try {
            openHost();
            prepareSchedule(Calendar.JANUARY, 1);
            instrumentation.runOnMainSync(() -> {
                try {
                    boolean night = "dark".equals(theme(target));
                    for (String lang : new String[]{"en", "ar"}) {
                        Context ctx = configured(lang, 1f);
                        PrayerWidgetHelper.WidgetTimelineState calm = state(ctx, lang, "midday");
                        Rendered calmRender = render(NORMAL[0], ctx, calm);
                        try {
                            TextView labelView = calmRender.root.findViewById(R.id.tv_strip_label);
                            CharSequence renderedLabel = labelView.getText();
                            assertEquals("Header text matches raw label: " + lang,
                                calm.label, renderedLabel.toString());
                            int spanCount = renderedLabel instanceof Spanned
                                ? ((Spanned) renderedLabel).getSpans(0, renderedLabel.length(), ScaleXSpan.class).length
                                : 0;
                            assertEquals("Header uses natural word spacing without ScaleXSpan: " + lang,
                                0, spanCount);
                            TextView targetTime = calmRender.root.findViewById(R.id.tv_strip_target_time);
                            assertEquals("Calm 160x96 shows target clock: " + lang,
                                View.VISIBLE, targetTime.getVisibility());
                            assertEquals(calm.nextTime, targetTime.getText().toString());
                            assertEquals("Unified root TalkBack description",
                                calm.summaryText, calmRender.root.getContentDescription().toString());
                            verifyMizanBackdropPixels(calmRender, night);
                            verifyTextGeometry(calmRender.root, calmRender.root);
                        } finally {
                            surface.removeView(calmRender.host);
                        }

                        Rendered wideRender = render(new Profile(0, 264, 104), ctx, calm);
                        try {
                            TextView targetTime = wideRender.root.findViewById(R.id.tv_strip_target_time);
                            assertEquals("Wide 264x104 shows target clock: " + lang,
                                View.VISIBLE, targetTime.getVisibility());
                            verifyMizanBackdropPixels(wideRender, night);
                            verifyTextGeometry(wideRender.root, wideRender.root);
                            if (capture) capture(wideRender, "wide-264x104-" + lang);
                        } finally {
                            surface.removeView(wideRender.host);
                        }
                    }

                    Context enCtx = configured("en", 1f);
                    PrayerWidgetHelper.WidgetTimelineState nightStart = state(enCtx, "en", "night-start");
                    Rendered narrowRender = render(HOST_MINIMUMS[0], enCtx, nightStart);
                    try {
                        TextView targetTime = narrowRender.root.findViewById(R.id.tv_strip_target_time);
                        assertEquals("Tight 120x88 hides target clock to protect countdown",
                            View.GONE, targetTime.getVisibility());
                        verifyTextGeometry(narrowRender.root, narrowRender.root);
                        if (capture) capture(narrowRender, "narrow-night-120x88");
                    } finally {
                        surface.removeView(narrowRender.host);
                    }

                    PrayerWidgetHelper.WidgetTimelineState invalid = state(enCtx, "en", "invalid");
                    Rendered recRender = render(NORMAL[0], enCtx, invalid);
                    try {
                        assertEquals(View.GONE, recRender.root.findViewById(R.id.tv_strip_target_time).getVisibility());
                        assertEquals(View.GONE, recRender.root.findViewById(R.id.iv_strip_dot).getVisibility());
                        assertEquals(View.GONE, recRender.root.findViewById(R.id.tv_strip_countdown).getVisibility());
                        assertEquals(invalid.label, recRender.root.getContentDescription().toString());
                        verifyMizanBackdropPixels(recRender, night);
                        if (capture) capture(recRender, "recovery-160x96");
                    } finally {
                        surface.removeView(recRender.host);
                    }

                    PrayerWidgetHelper.WidgetTimelineState approachingGold = fractionState(enCtx, 7.5 / 11.0, "en");
                    Rendered goldRender = render(NORMAL[0], enCtx, approachingGold);
                    try {
                        assertEquals(PrayerWidgetHelper.HeaderTone.APPROACHING,
                            PrayerWidgetHelper.headerTone(approachingGold));
                        TextView label = goldRender.root.findViewById(R.id.tv_strip_label);
                        assertEquals("Gold segment label harmonizes to gold tone",
                            enCtx.getColor(night ? R.color.w_dark_gold_text : R.color.w_light_gold_text),
                            label.getCurrentTextColor());
                        assertEquals(View.GONE, goldRender.root.findViewById(R.id.iv_strip_dot).getVisibility());
                        verifyMizanBackdropPixels(goldRender, night);
                        if (capture) capture(goldRender, "approaching-gold-160x96");
                    } finally {
                        surface.removeView(goldRender.host);
                    }

                    PrayerWidgetHelper.WidgetTimelineState approaching20m = stateAt(enCtx, day.asr - 20 * 60000L, "en");
                    Rendered warm20mRender = render(NORMAL[0], enCtx, approaching20m);
                    try {
                        assertFalse(approaching20m.isWarm);
                        assertEquals(PrayerWidgetHelper.HeaderTone.APPROACHING_WARM,
                            PrayerWidgetHelper.headerTone(approaching20m));
                        TextView label = warm20mRender.root.findViewById(R.id.tv_strip_label);
                        assertEquals("20m orange segment harmonizes label without urgent dot",
                            enCtx.getColor(night ? R.color.w_dark_warm_text : R.color.w_light_warm_text),
                            label.getCurrentTextColor());
                        assertEquals(View.GONE, warm20mRender.root.findViewById(R.id.iv_strip_dot).getVisibility());
                        verifyMizanBackdropPixels(warm20mRender, night);
                        if (capture) capture(warm20mRender, "approaching-20m-160x96");
                    } finally {
                        surface.removeView(warm20mRender.host);
                    }

                    PrayerWidgetHelper.WidgetTimelineState urgent5m = stateAt(enCtx, day.asr - 5 * 60000L, "en");
                    Rendered urgentRender = render(NORMAL[0], enCtx, urgent5m);
                    try {
                        assertTrue(urgent5m.isWarm);
                        assertEquals(PrayerWidgetHelper.HeaderTone.URGENT,
                            PrayerWidgetHelper.headerTone(urgent5m));
                        assertEquals(View.VISIBLE, urgentRender.root.findViewById(R.id.iv_strip_dot).getVisibility());
                        verifyMizanBackdropPixels(urgentRender, night);
                        if (capture) capture(urgentRender, "urgent-5m-160x96");
                    } finally {
                        surface.removeView(urgentRender.host);
                    }

                    long dhuhrLateNow = day.dhuhr - 10 * 60000L;
                    PrayerTimeline dhuhrTimeline = PrayerTimeline.at(schedule, dhuhrLateNow, zone);
                    assertNotNull("Late Dhuhr instant stays inside sunrise->dhuhr interval", dhuhrTimeline);
                    assertEquals("dhuhr", dhuhrTimeline.nextId);
                    PrayerWidgetHelper.WidgetTimelineState dhuhrLate = new PrayerWidgetHelper.WidgetTimelineState(
                        enCtx, presentation("en", "midday"), dhuhrTimeline, dhuhrLateNow,
                        schedule.localEvents(dhuhrLateNow, zone, dhuhrTimeline.day),
                        enCtx.getResources().getConfiguration().getLocales().get(0));
                    Rendered dhuhrLateRender = render(NORMAL[0], enCtx, dhuhrLate);
                    try {
                        assertFalse(dhuhrLate.isWarm);
                        assertEquals(PrayerWidgetHelper.HeaderTone.APPROACHING_WARM,
                            PrayerWidgetHelper.headerTone(dhuhrLate));
                        TextView label = dhuhrLateRender.root.findViewById(R.id.tv_strip_label);
                        assertEquals("Late Dhuhr harmonizes label without urgent dot or warm surface",
                            enCtx.getColor(night ? R.color.w_dark_warm_text : R.color.w_light_warm_text),
                            label.getCurrentTextColor());
                        assertEquals(View.GONE, dhuhrLateRender.root.findViewById(R.id.iv_strip_dot).getVisibility());
                        verifyMizanBackdropPixels(dhuhrLateRender, night);
                        if (capture) capture(dhuhrLateRender, "dhuhr-late-160x96");
                    } finally {
                        surface.removeView(dhuhrLateRender.host);
                    }

                    NativePresentation.IqamaConfig iqamaCfg = NativePresentation.IqamaConfig.gaps(true, 25, 20, 20, 10, 20);
                    long iqamaNow = day.isha + 7 * 60000L;
                    PrayerTimeline iqamaTimeline = PrayerTimeline.at(schedule, iqamaNow, zone, iqamaCfg);
                    assertNotNull("Iqama phase resolves inside Isha -> Iqama gap", iqamaTimeline);
                    assertTrue(iqamaTimeline.iqamaPhase);
                    assertFalse(iqamaTimeline.warm);
                    for (String lang : new String[]{"en", "ar", "bn"}) {
                        Context ctx = configured(lang, 1f);
                        NativePresentation basePres = presentation(lang, "midday");
                        org.json.JSONObject presJson = basePres.json();
                        presJson.put("iqama", iqamaCfg.json());
                        NativePresentation iqamaPres = NativePresentation.parse(presJson);
                        assertNotNull("Parsed presentation keeps IqamaConfig: " + lang, iqamaPres.iqama);
                        org.json.JSONObject corruptJson = basePres.json();
                        corruptJson.put("iqama", "broken");
                        NativePresentation recoveredPres = NativePresentation.parse(corruptJson);
                        assertNull("Corrupt iqama field falls back locally: " + lang, recoveredPres.iqama);
                        PrayerWidgetHelper.WidgetTimelineState iqamaState = new PrayerWidgetHelper.WidgetTimelineState(
                            ctx, iqamaPres, iqamaTimeline, iqamaNow,
                            schedule.localEvents(iqamaNow, zone, iqamaTimeline.day),
                            ctx.getResources().getConfiguration().getLocales().get(0));
                        String expectedFull = "ar".equals(lang) ? "إقامة العشاء بعد"
                            : "bn".equals(lang) ? "ইশা ইকামত বাকি" : "Isha Iqama in";
                        assertEquals("Dot-free Iqama header phrasing: " + lang, expectedFull, iqamaState.label);
                        for (Profile box : new Profile[]{NORMAL[0], new Profile(0, 144, 74)}) {
                            Rendered iqamaRender = render(box, ctx, iqamaState);
                            try {
                                assertTrue(iqamaState.isIqamaPhase);
                                assertFalse(iqamaState.isWarm);
                                assertEquals(PrayerWidgetHelper.HeaderTone.IQAMA, PrayerWidgetHelper.headerTone(iqamaState));
                                assertEquals("Iqama header has zero status dots: " + lang,
                                    View.GONE, iqamaRender.root.findViewById(R.id.iv_strip_dot).getVisibility());
                                TextView prefix = iqamaRender.root.findViewById(R.id.tv_strip_label);
                                TextView accent = iqamaRender.root.findViewById(R.id.tv_strip_label_accent);
                                TextView suffix = iqamaRender.root.findViewById(R.id.tv_strip_label_suffix);
                                assertEquals(View.VISIBLE, accent.getVisibility());
                                assertEquals(View.VISIBLE, suffix.getVisibility());
                                assertEquals("Iqama accent uses exact gold token: " + lang,
                                    ctx.getColor(night ? R.color.w_dark_iqama_text : R.color.w_light_iqama_text),
                                    accent.getCurrentTextColor());
                                String combined = ("ar".equals(lang) ? "" : prefix.getText().toString())
                                    + accent.getText().toString() + suffix.getText().toString();
                                assertEquals("Combined split header matches expected phrase: " + lang,
                                    expectedFull, combined);
                                TextView targetClock = iqamaRender.root.findViewById(R.id.tv_strip_target_time);
                                if (!"bn".equals(lang) || box.width >= 160f) {
                                    assertEquals("2x1 Iqama header keeps Iqama clock visible (" + box.name() + "): " + lang,
                                        View.VISIBLE, targetClock.getVisibility());
                                }
                                verifyTextGeometry(iqamaRender.root, iqamaRender.root);
                                if (capture) {
                                    String tag = box.width < 150f ? "iqama-144x74-" + lang : "iqama-160x96-" + lang;
                                    capture(iqamaRender, tag);
                                }
                            } finally {
                                surface.removeView(iqamaRender.host);
                            }
                        }
                    }
                } catch (Throwable error) {
                    record("mizan-behaviors", error);
                }
            });
        } finally {
            closeHost();
            Locale.setDefault(originalLocale);
            Locale.setDefault(Locale.Category.DISPLAY, originalDisplay);
            Locale.setDefault(Locale.Category.FORMAT, originalFormat);
        }
        assertTrue("Mizan checks failed:\n" + joinFailures(), failures.isEmpty());
    }

    @Test public void iqamaBreakUiStressMatrixHoldsAcrossBoundsScriptsScalesAndReapply() throws Exception {
        target = instrumentation.getTargetContext();
        assertTrue("Only the disposable debug application may host synthetic widgets",
            target.getPackageName().endsWith(".debug"));
        capture = Boolean.parseBoolean(
            InstrumentationRegistry.getArguments().getString("captureWidgetDesign", "false"));
        prepareSchedule(Calendar.OCTOBER, 13);
        Locale originalLocale = Locale.getDefault();
        Locale originalDisplay = Locale.getDefault(Locale.Category.DISPLAY);
        Locale originalFormat = Locale.getDefault(Locale.Category.FORMAT);
        openHost();
        try {
            instrumentation.runOnMainSync(() -> {
                try {
                    boolean night = (target.getResources().getConfiguration().uiMode
                        & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
                    NativePresentation.IqamaConfig iqamaCfg = NativePresentation.IqamaConfig.gaps(true, 25, 20, 20, 10, 20);

                    // 1. Longest prayer name (Maghrib) across realistic OEM, tight, and wide bounds in EN/AR/BN.
                    long maghribMid = day.maghrib + 5 * 60000L;
                    PrayerTimeline maghribTimeline = PrayerTimeline.at(schedule, maghribMid, zone, iqamaCfg);
                    Profile[] bounds = {
                        new Profile(0, 160, 96),
                        new Profile(0, 144, 74),
                        new Profile(0, 264, 104),
                        new Profile(0, 120, 88),
                        new Profile(0, 128, 64)
                    };
                    for (String lang : new String[]{"en", "ar", "bn"}) {
                        Context ctx = configured(lang, 1f);
                        org.json.JSONObject pj = presentation(lang, "midday").json();
                        pj.put("iqama", iqamaCfg.json());
                        NativePresentation pres = NativePresentation.parse(pj);
                        PrayerWidgetHelper.WidgetTimelineState st = new PrayerWidgetHelper.WidgetTimelineState(
                            ctx, pres, maghribTimeline, maghribMid,
                            schedule.localEvents(maghribMid, zone, maghribTimeline.day),
                            ctx.getResources().getConfiguration().getLocales().get(0));
                        for (Profile box : bounds) {
                            Rendered r = render(box, ctx, st);
                            try {
                                assertEquals(View.GONE, r.root.findViewById(R.id.iv_strip_dot).getVisibility());
                                if (box.width >= 220f || (!"bn".equals(lang) && box.width >= 140f)) {
                                    assertEquals("Maghrib Iqama clock stays visible on " + box.name() + " " + lang,
                                        View.VISIBLE, r.root.findViewById(R.id.tv_strip_target_time).getVisibility());
                                } else if (box.width < 136f) {
                                    assertEquals("Tight host hides target clock to protect countdown: " + box.name(),
                                        View.GONE, r.root.findViewById(R.id.tv_strip_target_time).getVisibility());
                                }
                                verifyTextGeometry(r.root, r.root);
                                if (capture && box.width == 144f && "en".equals(lang)) {
                                    capture(r, "iqama-maghrib-144x74-en");
                                }
                            } finally {
                                surface.removeView(r.host);
                            }
                        }
                    }

                    // 2. Accessibility scales: fontScale=1.3x and widgetLargeText=true (1.2x) without clipping.
                    long ishaMid = day.isha + 10 * 60000L;
                    PrayerTimeline ishaMidTl = PrayerTimeline.at(schedule, ishaMid, zone, iqamaCfg);
                    for (String lang : new String[]{"en", "ar"}) {
                        Context scaledCtx = configured(lang, 1.3f);
                        org.json.JSONObject pj = presentation(lang, "midday").json();
                        pj.put("iqama", iqamaCfg.json());
                        NativePresentation pres = NativePresentation.parse(pj);
                        PrayerWidgetHelper.WidgetTimelineState scaledState = new PrayerWidgetHelper.WidgetTimelineState(
                            scaledCtx, pres, ishaMidTl, ishaMid,
                            schedule.localEvents(ishaMid, zone, ishaMidTl.day),
                            scaledCtx.getResources().getConfiguration().getLocales().get(0));
                        Rendered rScaled = render(NORMAL[0], scaledCtx, scaledState);
                        try {
                            verifyTextGeometry(rScaled.root, rScaled.root);
                        } finally {
                            surface.removeView(rScaled.host);
                        }

                        Context normalCtx = configured(lang, 1f);
                        pj.put("widgetLargeText", true);
                        NativePresentation largePres = NativePresentation.parse(pj);
                        PrayerWidgetHelper.WidgetTimelineState largeState = new PrayerWidgetHelper.WidgetTimelineState(
                            normalCtx, largePres, ishaMidTl, ishaMid,
                            schedule.localEvents(ishaMid, zone, ishaMidTl.day),
                            normalCtx.getResources().getConfiguration().getLocales().get(0));
                        Rendered rLarge = render(NORMAL[0], normalCtx, largeState);
                        try {
                            verifyTextGeometry(rLarge.root, rLarge.root);
                        } finally {
                            surface.removeView(rLarge.host);
                        }
                    }

                    // 3. Early (0% / 10%), Gold (68%), Orange (88%), and 1-minute IQAMA_NOW renders cleanly.
                    Context enCtx = configured("en", 1f);
                    org.json.JSONObject enPj = presentation("en", "midday").json();
                    enPj.put("iqama", iqamaCfg.json());
                    NativePresentation enPres = NativePresentation.parse(enPj);
                    for (int min : new int[]{0, 2, 14, 18}) {
                        long t = day.isha + min * 60000L;
                        PrayerTimeline tl = PrayerTimeline.at(schedule, t, zone, iqamaCfg);
                        PrayerWidgetHelper.WidgetTimelineState st = new PrayerWidgetHelper.WidgetTimelineState(
                            enCtx, enPres, tl, t, schedule.localEvents(t, zone, tl.day),
                            enCtx.getResources().getConfiguration().getLocales().get(0));
                        Rendered r = render(NORMAL[0], enCtx, st);
                        try {
                            verifyTextGeometry(r.root, r.root);
                            TextView accent = r.root.findViewById(R.id.tv_strip_label_accent);
                            if (min == 18) {
                                assertEquals("Late orange Iqama uses warm high-contrast Iqama accent",
                                    enCtx.getColor(night ? R.color.w_dark_iqama_text_warm : R.color.w_light_iqama_text_warm),
                                    accent.getCurrentTextColor());
                            }
                            if (capture) {
                                if (min == 2) capture(r, "iqama-early-160x96-en");
                                if (min == 14) capture(r, "iqama-gold-160x96-en");
                                if (min == 18) capture(r, "iqama-orange-160x96-en");
                            }
                        } finally {
                            surface.removeView(r.host);
                        }
                    }

                    // 3b. 1-minute IQAMA_NOW state replaces countdown with localized NOW across EN/AR/BN.
                    long iqamaNowTs = day.isha + 20 * 60000L + 15000L;
                    PrayerTimeline iqamaNowTl = PrayerTimeline.at(schedule, iqamaNowTs, zone, iqamaCfg);
                    assertTrue("Inside 1-minute Iqama NOW beat", iqamaNowTl.iqamaNowPhase);
                    for (String lang : new String[]{"en", "ar", "bn"}) {
                        Context ctx = configured(lang, 1f);
                        org.json.JSONObject pj = presentation(lang, "midday").json();
                        pj.put("iqama", iqamaCfg.json());
                        NativePresentation pres = NativePresentation.parse(pj);
                        PrayerWidgetHelper.WidgetTimelineState nowSt = new PrayerWidgetHelper.WidgetTimelineState(
                            ctx, pres, iqamaNowTl, iqamaNowTs,
                            schedule.localEvents(iqamaNowTs, zone, iqamaNowTl.day),
                            ctx.getResources().getConfiguration().getLocales().get(0));
                        Rendered rNow = render(NORMAL[0], ctx, nowSt);
                        try {
                            assertEquals(PrayerWidgetHelper.HeaderTone.IQAMA_NOW, PrayerWidgetHelper.headerTone(nowSt));
                            assertEquals(View.GONE, rNow.root.findViewById(R.id.tv_strip_countdown).getVisibility());
                            assertEquals(View.GONE, rNow.root.findViewById(R.id.iv_strip_dot).getVisibility());
                            TextView nowHero = rNow.root.findViewById(R.id.tv_strip_now_hero);
                            assertEquals(View.VISIBLE, nowHero.getVisibility());
                            String expectedNow = "ar".equals(lang) ? "الآن" : "bn".equals(lang) ? "এখন" : "NOW";
                            assertEquals("Iqama NOW hero text matches locale: " + lang, expectedNow, nowHero.getText().toString());
                            assertEquals(View.VISIBLE, rNow.root.findViewById(R.id.tv_strip_target_time).getVisibility());
                            verifyTextGeometry(rNow.root, rNow.root);
                            if (capture && !"bn".equals(lang)) capture(rNow, "iqama-now-160x96-" + lang);
                        } finally {
                            surface.removeView(rNow.host);
                        }
                    }

                    // 4. Reapply full journey on the SAME attached view: IQAMA -> IQAMA_NOW -> CALM -> URGENT -> IQAMA.
                    PrayerWidgetHelper.WidgetTimelineState iqamaSt = new PrayerWidgetHelper.WidgetTimelineState(
                        enCtx, enPres, ishaMidTl, ishaMid,
                        schedule.localEvents(ishaMid, zone, ishaMidTl.day),
                        enCtx.getResources().getConfiguration().getLocales().get(0));
                    PrayerWidgetHelper.WidgetTimelineState iqamaNowEn = new PrayerWidgetHelper.WidgetTimelineState(
                        enCtx, enPres, iqamaNowTl, iqamaNowTs,
                        schedule.localEvents(iqamaNowTs, zone, iqamaNowTl.day),
                        enCtx.getResources().getConfiguration().getLocales().get(0));
                    PrayerWidgetHelper.WidgetTimelineState calmSt = state(enCtx, "en", "midday");
                    PrayerWidgetHelper.WidgetTimelineState urgentSt = state(enCtx, "en", "warm");
                    Rendered attached = render(NORMAL[0], enCtx, iqamaSt);
                    try {
                        assertEquals(View.VISIBLE, attached.root.findViewById(R.id.tv_strip_label_accent).getVisibility());
                        assertEquals(View.GONE, attached.root.findViewById(R.id.iv_strip_dot).getVisibility());
                        assertEquals(View.GONE, attached.root.findViewById(R.id.tv_strip_now_hero).getVisibility());

                        PrayerWidgetHelper.createWidgetViews(enCtx, iqamaNowEn, 0, 160, 96).reapply(enCtx, attached.root);
                        assertEquals("Reapply IQAMA->IQAMA_NOW shows NOW hero",
                            View.VISIBLE, attached.root.findViewById(R.id.tv_strip_now_hero).getVisibility());
                        assertEquals("Reapply IQAMA->IQAMA_NOW hides ticking Chronometer",
                            View.GONE, attached.root.findViewById(R.id.tv_strip_countdown).getVisibility());

                        PrayerWidgetHelper.createWidgetViews(enCtx, calmSt, 0, 160, 96).reapply(enCtx, attached.root);
                        assertEquals("Reapply IQAMA_NOW->CALM hides NOW hero",
                            View.GONE, attached.root.findViewById(R.id.tv_strip_now_hero).getVisibility());
                        assertEquals("Reapply IQAMA_NOW->CALM restores ticking Chronometer",
                            View.VISIBLE, attached.root.findViewById(R.id.tv_strip_countdown).getVisibility());
                        assertEquals("Reapply IQAMA_NOW->CALM hides accent span view",
                            View.GONE, attached.root.findViewById(R.id.tv_strip_label_accent).getVisibility());
                        assertEquals("Reapply IQAMA_NOW->CALM hides suffix view",
                            View.GONE, attached.root.findViewById(R.id.tv_strip_label_suffix).getVisibility());
                        assertEquals(View.GONE, attached.root.findViewById(R.id.iv_strip_dot).getVisibility());
                        assertEquals(calmSt.label, ((TextView) attached.root.findViewById(R.id.tv_strip_label)).getText().toString());

                        PrayerWidgetHelper.createWidgetViews(enCtx, urgentSt, 0, 160, 96).reapply(enCtx, attached.root);
                        assertEquals(View.VISIBLE, attached.root.findViewById(R.id.iv_strip_dot).getVisibility());
                        assertEquals(View.GONE, attached.root.findViewById(R.id.tv_strip_label_accent).getVisibility());
                        assertEquals(View.GONE, attached.root.findViewById(R.id.tv_strip_now_hero).getVisibility());

                        PrayerWidgetHelper.createWidgetViews(enCtx, iqamaSt, 0, 160, 96).reapply(enCtx, attached.root);
                        assertEquals("Reapply URGENT->IQAMA hides urgent dot again",
                            View.GONE, attached.root.findViewById(R.id.iv_strip_dot).getVisibility());
                        assertEquals("Reapply URGENT->IQAMA restores gold accent",
                            View.VISIBLE, attached.root.findViewById(R.id.tv_strip_label_accent).getVisibility());
                        assertEquals(enCtx.getColor(night ? R.color.w_dark_iqama_text : R.color.w_light_iqama_text),
                            ((TextView) attached.root.findViewById(R.id.tv_strip_label_accent)).getCurrentTextColor());
                        assertEquals(View.VISIBLE, attached.root.findViewById(R.id.tv_strip_target_time).getVisibility());
                    } finally {
                        surface.removeView(attached.host);
                    }
                } catch (Throwable error) {
                    record("iqama-break-ui", error);
                }
            });
        } finally {
            closeHost();
            Locale.setDefault(originalLocale);
            Locale.setDefault(Locale.Category.DISPLAY, originalDisplay);
            Locale.setDefault(Locale.Category.FORMAT, originalFormat);
        }
        assertTrue("Iqama break-ui stress checks failed:\n" + joinFailures(), failures.isEmpty());
    }
}
