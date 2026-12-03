package org.muslimtechnician.muajjin;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PrayerWidgetAlarmReceiverTest {
    @Test public void transitionsFallbacksAndReconciliationForceARearm() {
        assertTrue(PrayerWidgetAlarmReceiver.mustForceReschedule(true, false, false));
        assertTrue(PrayerWidgetAlarmReceiver.mustForceReschedule(false, true, false));
        assertTrue(PrayerWidgetAlarmReceiver.mustForceReschedule(false, false, true));
        assertFalse(PrayerWidgetAlarmReceiver.mustForceReschedule(false, false, false));
    }

    @Test public void subSecondEarlyTransitionWaitsPastBoundaryWithoutBlockingLongWindows() {
        long target = 1_800_000_000_000L;
        assertTrue(PrayerWidgetAlarmReceiver.earlyTransitionWaitMs(target, target - 20L) == 20L + PrayerWidgetHelper.TRANSITION_DELIVERY_LEEWAY_MS);
        assertTrue(PrayerWidgetAlarmReceiver.earlyTransitionWaitMs(target, target) == 0L);
        assertTrue(PrayerWidgetAlarmReceiver.earlyTransitionWaitMs(target, target + 50L) == 0L);
        assertTrue(PrayerWidgetAlarmReceiver.earlyTransitionWaitMs(target, target - 5000L) == 0L);
        assertTrue(PrayerWidgetAlarmReceiver.earlyTransitionWaitMs(0L, target) == 0L);
    }

    @Test public void earlyTransitionWaitCoversUpToTwoSecondsLead() {
        long target = 1_800_000_000_000L;
        assertEquals(
                1500L + PrayerWidgetHelper.TRANSITION_DELIVERY_LEEWAY_MS,
                PrayerWidgetAlarmReceiver.earlyTransitionWaitMs(target, target - 1500L));
    }

    @Test public void chronometerBaseCompensatesAospBiasAndPreventsImmediateNegativeFlip() {
        long elapsedAtRender = 10_000L;
        long now = 1_000_000L;
        long target = 1_060_000L;
        long base = PrayerWidgetHelper.computeChronometerBase(elapsedAtRender, now, target);

        // Mirrors AOSP android.widget.Chronometer#updateText:
        // Math.round((mBase - now - 499) / 1000f)
        assertEquals(60L, Math.round((base - 10_000L - 499L) / 1000f));
        assertEquals(1L, Math.round((base - 69_000L - 499L) / 1000f));
        assertEquals(0L, Math.round((base - 70_000L - 499L) / 1000f));
        assertEquals(0L, Math.round((base - 70_700L - 499L) / 1000f));
    }

    @Test public void screenSignalHealsOverdueTransitionsAndThrottlesIdleTicks() {
        long target = 2_000_000L;
        long lastRender = 1_900_000L;
        assertFalse(PrayerWidgetHelper.shouldDispatchOnScreenSignal(0L, lastRender, 2_100_000L, true));
        assertTrue(PrayerWidgetHelper.shouldDispatchOnScreenSignal(target, lastRender, target, false));
        assertTrue(PrayerWidgetHelper.shouldDispatchOnScreenSignal(target, lastRender, target + 500L, true));
        assertFalse(PrayerWidgetHelper.shouldDispatchOnScreenSignal(target, lastRender, lastRender + 15_000L, true));
        assertTrue(PrayerWidgetHelper.shouldDispatchOnScreenSignal(target, lastRender, lastRender + 60_000L, true));
        assertFalse(PrayerWidgetHelper.shouldDispatchOnScreenSignal(target, lastRender, lastRender + 60_000L, false));
        assertTrue(PrayerWidgetHelper.shouldDispatchOnScreenSignal(target, lastRender, lastRender + 180_000L, false));
    }
}
