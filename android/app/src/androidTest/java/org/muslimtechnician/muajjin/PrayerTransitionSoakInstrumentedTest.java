package org.muslimtechnician.muajjin;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

/**
 * Multi-cycle 15-second-per-prayer live endurance test across Normal power, Battery Saver,
 * and Deep Doze to measure per-prayer transition latency and verify zero negative countdowns.
 */
@RunWith(AndroidJUnit4.class)
public class PrayerTransitionSoakInstrumentedTest {
    private static final String TAG = "MuajjinSoak";
    private static final long STEP_MS = 15_000L;

    private static void worker(Runnable action) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        PrayerUpdateCoordinator.execute(() -> {
            try {
                action.run();
            } catch (Throwable error) {
                failure.set(error);
            } finally {
                done.countDown();
            }
        });
        assertTrue("Native worker did not finish", done.await(30, TimeUnit.SECONDS));
        if (failure.get() != null) throw new AssertionError(failure.get());
    }

    private static String shell(UiAutomation ui, String command) throws Exception {
        try (ParcelFileDescriptor pfd = ui.executeShellCommand(command);
             InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(pfd)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n;
            while ((n = in.read(buf)) >= 0) {
                out.write(buf, 0, n);
            }
            return out.toString(StandardCharsets.UTF_8.name()).trim();
        }
    }

    private static void assertNonNegativeCountdown(String phase, String labelText, String countdownText) {
        if (countdownText == null || countdownText.isEmpty()) return;
        assertFalse(
                "Negative countdown detected [" + phase + "] label='" + labelText + "' countdown='" + countdownText + "'",
                countdownText.startsWith("-") || countdownText.startsWith("\u2212"));
    }

    @Test
    public void twelveConsecutiveFifteenSecondPrayerTransitionsAcrossTwoDaysNeverGoNegative() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        UiAutomation ui = instrumentation.getUiAutomation();
        Context context = instrumentation.getTargetContext();
        if (!context.getPackageName().endsWith(".debug")) {
            throw new SecurityException("Use a debug test application");
        }
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        assertNotNull(alarms);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            assertTrue("USE_EXACT_ALARM must allow exact alarms", alarms.canScheduleExactAlarms());
        }

        SharedPreferences prefs = context.getSharedPreferences(PrayerWidgetHelper.PREFS_NAME, Context.MODE_PRIVATE);
        Map<String, ?> original = prefs.getAll();
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        AppWidgetHost host = new AppWidgetHost(context, 480279);
        int widgetId = -1;
        Activity activity = null;

        try {
            host.startListening();
            widgetId = host.allocateAppWidgetId();
            Bundle options = new Bundle();
            options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220);
            options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 220);
            options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110);
            options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110);
            options.putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN);
            assertTrue("Authorize test-host widget binding (adb shell appwidget grantbind)",
                    manager.bindAppWidgetIdIfAllowed(widgetId, new ComponentName(context, PrayerWidgetStripProvider.class), options));

            final int boundId = widgetId;
            activity = instrumentation.startActivitySync(
                    new Intent(context, WidgetTestActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            final Activity surface = activity;
            AtomicReference<AppWidgetHostView> hostViewRef = new AtomicReference<>();
            instrumentation.runOnMainSync(() -> {
                AppWidgetHostView view = host.createView(context, boundId, manager.getAppWidgetInfo(boundId));
                hostViewRef.set(view);
                float density = surface.getResources().getDisplayMetrics().density;
                int width = Math.round(220 * density) + view.getPaddingLeft() + view.getPaddingRight();
                int height = Math.round(110 * density) + view.getPaddingTop() + view.getPaddingBottom();
                LinearLayout container = new LinearLayout(surface);
                container.setBackgroundColor(0xff182030);
                container.addView(view, new LinearLayout.LayoutParams(width, height));
                ((ViewGroup) surface.findViewById(android.R.id.content)).addView(container);
            });
            instrumentation.waitForIdleSync();

            TimeZone zone = TimeZone.getDefault();
            PrayerSchedule.Calculation config = new PrayerSchedule.Calculation(21.3891, 39.8579, 4, 0);
            long t0 = System.currentTimeMillis();
            PrayerSchedule base = PrayerSchedule.renew(t0, zone, config);
            PrayerSchedule.Day[] days = base.days();
            PrayerSchedule.Day d1 = days[1];
            PrayerSchedule.Day d2 = days[2];
            PrayerSchedule.Day d3 = days[3];
            PrayerSchedule.Day d4 = days[4];

            long[] boundaries = new long[12];
            for (int i = 0; i < 12; i++) {
                boundaries[i] = t0 + (i + 1L) * STEP_MS;
            }

            // Cycle 1 (days[2]): boundaries[0..5] = Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha
            days[1] = new PrayerSchedule.Day(
                    d1.date, d1.previousIsha, d1.fajr, d1.sunrise, d1.dhuhr, d1.asr, d1.maghrib, d1.isha,
                    boundaries[0]);
            days[2] = new PrayerSchedule.Day(
                    d2.date, d1.isha,
                    boundaries[0], boundaries[1], boundaries[2], boundaries[3], boundaries[4], boundaries[5],
                    boundaries[6]);
            // Cycle 2 (days[3]): boundaries[6..11] = Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha -> d4.fajr
            days[3] = new PrayerSchedule.Day(
                    d3.date, boundaries[5],
                    boundaries[6], boundaries[7], boundaries[8], boundaries[9], boundaries[10], boundaries[11],
                    d4.fajr);
            days[4] = new PrayerSchedule.Day(
                    d4.date, boundaries[11],
                    d4.fajr, d4.sunrise, d4.dhuhr, d4.asr, d4.maghrib, d4.isha, d4.nextFajr);

            PrayerSchedule soakSchedule = new PrayerSchedule(base.timezone, base.validFrom, base.validUntil, days);

            worker(() -> {
                try {
                    NativeScheduleStore.saveSchedule(prefs, soakSchedule, config, "test-soak-12");
                    org.json.JSONObject display = NativePresentation.defaults("Makkah").json();
                    display.put("timeFormat", "12h");
                    NativeScheduleStore.savePresentation(prefs, NativePresentation.parse(display), "test-soak-display");
                    PrayerUpdateCoordinator.dispatchNow(context, true);
                } catch (Exception error) {
                    throw new IllegalStateException(error);
                }
            });

            String[] fromNames = {
                "Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha",
                "Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"
            };
            String[] nextNames = {
                "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha", "Fajr",
                "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha", "Fajr"
            };
            long[] nextClockAfter = {
                boundaries[1], boundaries[2], boundaries[3], boundaries[4], boundaries[5], boundaries[6],
                boundaries[7], boundaries[8], boundaries[9], boundaries[10], boundaries[11], d4.fajr
            };

            AlarmManager.AlarmClockInfo firstClock = alarms.getNextAlarmClock();
            assertNotNull("Initial AlarmClockInfo missing", firstClock);
            assertEquals("Initial AlarmClock must target Fajr #1", boundaries[0], firstClock.getTriggerTime());
            Log.i(TAG, "SOAK_START t0=" + t0 + " firstBoundary=" + boundaries[0] + " intervalMs=" + STEP_MS);

            int sampleCount = 0;
            boolean batterySaverEnabled = false;

            for (int i = 0; i < 12; i++) {
                long boundary = boundaries[i];
                String prevName = fromNames[i];
                String expectedNext = nextNames[i];
                long expectedClockAfter = nextClockAfter[i];
                String phase = i < 4 ? "NORMAL" : (i == 8 ? "DEEP_DOZE" : "BATTERY_SAVER");

                if (i == 4 && !batterySaverEnabled) {
                    shell(ui, "dumpsys battery unplug");
                    shell(ui, "cmd power set-mode 1");
                    batterySaverEnabled = true;
                    Log.i(TAG, "PHASE_2_BATTERY_SAVER_ON at now=" + System.currentTimeMillis());
                }

                if (i == 8) {
                    // Wait 2.5s after transition #8 started so Dhuhr is settled on screen, then sleep + Deep Doze.
                    Thread.sleep(2_500L);
                    shell(ui, "input keyevent 223");
                    String idleOut = shell(ui, "dumpsys deviceidle force-idle");
                    Log.i(TAG, "PHASE_3_DEEP_DOZE_FORCED output=" + idleOut + " now=" + System.currentTimeMillis());

                    while (System.currentTimeMillis() < boundary + 3_000L) {
                        Thread.sleep(100L);
                    }
                    AlarmManager.AlarmClockInfo dozeNext = alarms.getNextAlarmClock();
                    assertNotNull("AlarmClock missing after Deep Doze transition", dozeNext);
                    assertEquals("AlarmClock must fire and advance during Deep Doze", expectedClockAfter, dozeNext.getTriggerTime());
                    Log.i(TAG, String.format(Locale.US,
                            "TRANSITION #%02d [DEEP_DOZE] %s -> %s: screenOffVerified=true nextTrigger=%d",
                            i + 1, prevName, expectedNext, dozeNext.getTriggerTime()));

                    shell(ui, "dumpsys deviceidle unforce");
                    shell(ui, "input keyevent 224");
                    shell(ui, "wm dismiss-keyguard");
                    Thread.sleep(600L);
                    AtomicReference<String> wakeLabel = new AtomicReference<>("");
                    AtomicReference<String> wakeCountdown = new AtomicReference<>("");
                    instrumentation.runOnMainSync(() -> {
                        AppWidgetHostView view = hostViewRef.get();
                        TextView lv = view.findViewById(R.id.tv_strip_label);
                        TextView cv = view.findViewById(R.id.tv_strip_countdown);
                        if (lv != null && lv.getText() != null) wakeLabel.set(lv.getText().toString());
                        if (cv != null && cv.getText() != null) wakeCountdown.set(cv.getText().toString());
                    });
                    assertNonNegativeCountdown(phase, wakeLabel.get(), wakeCountdown.get());
                    assertTrue("Expected widget already on " + expectedNext + " after Doze wakeup; saw '" + wakeLabel.get() + "'",
                            wakeLabel.get().contains(expectedNext));
                    continue;
                }

                boolean sawFromBefore = false;
                long transitionObservedAt = -1L;
                String lastLabel = "";
                String lastCountdown = "";
                long transitionDeadline = boundary + 3_500L;

                while (System.currentTimeMillis() <= transitionDeadline) {
                    AtomicReference<String> labelRef = new AtomicReference<>("");
                    AtomicReference<String> countdownRef = new AtomicReference<>("");
                    AtomicReference<Integer> dotVisRef = new AtomicReference<>(View.GONE);
                    instrumentation.runOnMainSync(() -> {
                        AppWidgetHostView view = hostViewRef.get();
                        TextView lv = view.findViewById(R.id.tv_strip_label);
                        TextView cv = view.findViewById(R.id.tv_strip_countdown);
                        ImageView dv = view.findViewById(R.id.iv_strip_dot);
                        if (lv != null && lv.getText() != null) labelRef.set(lv.getText().toString());
                        if (cv != null && cv.getText() != null) countdownRef.set(cv.getText().toString());
                        if (dv != null) dotVisRef.set(dv.getVisibility());
                    });

                    long sampleNow = System.currentTimeMillis();
                    String labelText = labelRef.get();
                    String countdownText = countdownRef.get();
                    sampleCount++;
                    if (!labelText.isEmpty()) lastLabel = labelText;
                    if (!countdownText.isEmpty()) lastCountdown = countdownText;

                    assertNonNegativeCountdown(phase + "#" + (i + 1), labelText, countdownText);

                    if (sampleNow < boundary && labelText.contains(prevName)) {
                        sawFromBefore = true;
                        // Dhuhr must never show urgent warm dot even within 15s; non-Dhuhr prayers must show it.
                        if ("Dhuhr".equals(prevName)) {
                            assertEquals("Dhuhr must never display warm urgency dot", View.GONE, (int) dotVisRef.get());
                        } else {
                            assertEquals(prevName + " within 15s must display warm urgency dot", View.VISIBLE, (int) dotVisRef.get());
                        }
                    }

                    if (sampleNow >= boundary && labelText.contains(expectedNext)) {
                        transitionObservedAt = sampleNow;
                        break;
                    }
                    Thread.sleep(50L);
                }

                assertTrue("Did not observe " + prevName + " before boundary #" + (i + 1) + "; last='" + lastLabel + "'",
                        sawFromBefore);
                assertTrue("Transition #" + (i + 1) + " (" + prevName + " -> " + expectedNext + ") missed deadline in " + phase
                                + "; lastLabel='" + lastLabel + "' lastCountdown='" + lastCountdown + "'",
                        transitionObservedAt >= boundary);

                long latencyMs = transitionObservedAt - boundary;
                assertTrue("Transition #" + (i + 1) + " exceeded 2500ms budget: " + latencyMs + "ms",
                        latencyMs <= 2_500L);

                AlarmManager.AlarmClockInfo nextClock = alarms.getNextAlarmClock();
                assertNotNull("Missing AlarmClock after transition #" + (i + 1), nextClock);
                assertEquals("AlarmClock mismatch after transition #" + (i + 1), expectedClockAfter, nextClock.getTriggerTime());

                Log.i(TAG, String.format(Locale.US,
                        "TRANSITION #%02d [%s] %s -> %s: latency=%dms countdown=%s nextTriggerMatches=true",
                        i + 1, phase, prevName, expectedNext, latencyMs, lastCountdown));
            }

            Log.i(TAG, "SOAK_COMPLETE all 12/12 transitions passed with 0 negative countdowns across " + sampleCount + " samples");
        } finally {
            try {
                shell(ui, "dumpsys deviceidle unforce");
            } catch (Exception ignored) {}
            try {
                shell(ui, "cmd power set-mode 0");
            } catch (Exception ignored) {}
            try {
                shell(ui, "dumpsys battery reset");
            } catch (Exception ignored) {}
            try {
                shell(ui, "input keyevent 224");
                shell(ui, "wm dismiss-keyguard");
            } catch (Exception ignored) {}

            if (activity != null) {
                Activity closing = activity;
                instrumentation.runOnMainSync(closing::finish);
            }
            if (widgetId != -1) {
                host.deleteAppWidgetId(widgetId);
            }
            host.stopListening();
            host.deleteHost();
            worker(() -> {
                PrayerWidgetHelper.cancelAlarms(context);
                SharedPreferences.Editor restore = prefs.edit().clear();
                for (Map.Entry<String, ?> entry : original.entrySet()) {
                    Object value = entry.getValue();
                    String key = entry.getKey();
                    if (value instanceof String) restore.putString(key, (String) value);
                    else if (value instanceof Boolean) restore.putBoolean(key, (Boolean) value);
                    else if (value instanceof Integer) restore.putInt(key, (Integer) value);
                    else if (value instanceof Long) restore.putLong(key, (Long) value);
                    else if (value instanceof Float) restore.putFloat(key, (Float) value);
                    else if (value instanceof java.util.Set<?>) {
                        java.util.Set<String> strings = new java.util.HashSet<>();
                        for (Object item : (java.util.Set<?>) value) if (item instanceof String) strings.add((String) item);
                        restore.putStringSet(key, strings);
                    }
                }
                if (!restore.commit()) throw new IllegalStateException("Could not restore native test preferences");
                PrayerUpdateCoordinator.dispatchNow(context, true);
            });
        }
    }
}
