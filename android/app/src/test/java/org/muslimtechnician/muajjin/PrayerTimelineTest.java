package org.muslimtechnician.muajjin;

import org.junit.Test;
import java.util.Calendar;
import java.util.TimeZone;
import static org.junit.Assert.*;

public class PrayerTimelineTest {
    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");
    private Calendar date(int day) {
        Calendar c = Calendar.getInstance(UTC); c.clear(); c.set(2026, Calendar.OCTOBER, day); return c;
    }
    private PrayerSchedule schedule() {
        PrayerSchedule.Day[] days = new PrayerSchedule.Day[30];
        for (int i = 0; i < days.length; i++) {
            Calendar c = date(13); c.add(Calendar.DATE, i); long midnight = c.getTimeInMillis();
            days[i] = new PrayerSchedule.Day(PrayerSchedule.dateKey(c), midnight - 4*3600000L,
                midnight+5*3600000L,midnight+6*3600000L,midnight+12*3600000L,
                midnight+15*3600000L,midnight+18*3600000L,midnight+20*3600000L,midnight+29*3600000L);
        }
        Calendar end = date(13); end.add(Calendar.DATE,30);
        return new PrayerSchedule("UTC", date(13).getTimeInMillis(), end.getTimeInMillis(), days);
    }
    @Test public void beforeFajrUsesPreviousIshaNotTodaysIsha() {
        PrayerTimeline t = PrayerTimeline.at(schedule(),date(13).getTimeInMillis()+3600000L,UTC);
        assertEquals("isha", t.currentId); assertEquals("fajr",t.nextId);
        assertEquals(date(13).getTimeInMillis()-4*3600000L,t.start);
        assertTrue(t.progress > 0 && t.progress < 1000);
    }
    @Test public void exactBoundaryStartsNewPeriod() {
        PrayerTimeline t = PrayerTimeline.at(schedule(),date(13).getTimeInMillis()+5*3600000L,UTC);
        assertEquals("fajr",t.currentId); assertEquals("sunrise",t.nextId); assertEquals(0,t.progress);
    }
    @Test public void everyExactBoundaryMovesForwardWithoutANegativeInterval() {
        PrayerSchedule s=schedule();long midnight=date(13).getTimeInMillis();
        long[] hours={5,6,12,15,18,20};
        String[] next={"sunrise","dhuhr","asr","maghrib","isha","fajr"};
        for(int i=0;i<hours.length;i++) {
            PrayerTimeline t=PrayerTimeline.at(s,midnight+hours[i]*3600000L,UTC);
            assertEquals("boundary " + hours[i],next[i],t.nextId);
            assertTrue("target must remain in the future",t.target>t.now);
            assertTrue("progress must stay bounded",t.progress>=0&&t.progress<=1000);
        }
    }
    @Test public void afterSunriseHasNoOpenPrayerAndNeverWarmDhuhr() {
        PrayerTimeline t = PrayerTimeline.at(schedule(),date(13).getTimeInMillis()+12*3600000L-60000L,UTC);
        assertEquals("",t.currentId); assertEquals("dhuhr",t.nextId); assertFalse(t.warm);
    }
    @Test public void translatedLabelsCannotChangeWarmPeriod() {
        PrayerTimeline t = PrayerTimeline.at(schedule(),date(13).getTimeInMillis()+15*3600000L-60000L,UTC);
        assertTrue(t.warm); assertEquals("asr",t.nextId);
    }
    @Test public void midnightSelectsTodaysRowsWhileIshaWindowCrossesDate() {
        PrayerTimeline t = PrayerTimeline.at(schedule(),date(14).getTimeInMillis(),UTC);
        assertEquals("2026-10-14",t.day.date); assertEquals("isha",t.currentId);
    }
    @Test public void expiredAndWrongTimezoneNeverReusePreviousRows() {
        assertNull(PrayerTimeline.at(schedule(),date(13).getTimeInMillis()-1,UTC));
        assertNull(PrayerTimeline.at(schedule(),schedule().validUntil,UTC));
        assertNull(PrayerTimeline.at(schedule(),date(13).getTimeInMillis(),TimeZone.getTimeZone("Asia/Dhaka")));
    }
    @Test public void renewalThresholdIsTwoCalendarDaysAndIdempotentAfterRenewal() {
        PrayerSchedule s = schedule(); Calendar threshold=date(13); threshold.add(Calendar.DATE,28);
        assertFalse(s.needsRenewal(threshold.getTimeInMillis()-1,UTC));
        assertTrue(s.needsRenewal(threshold.getTimeInMillis(),UTC));
        assertTrue(s.needsRenewal(s.validUntil+40*86400000L,UTC));
        assertTrue(s.needsRenewal(s.validFrom,TimeZone.getTimeZone("Europe/London")));
        assertFalse(s.needsRenewal(s.validFrom,UTC));
    }
    @Test public void missingLastNextFajrAndDiscontinuousEdgesAreRejected() {
        PrayerSchedule s=schedule(); PrayerSchedule.Day[] days=s.days(); PrayerSchedule.Day d=days[29];
        try {
            days[29]=new PrayerSchedule.Day(d.date,d.previousIsha,d.fajr,d.sunrise,d.dhuhr,d.asr,d.maghrib,d.isha,0);
            new PrayerSchedule(s.timezone,s.validFrom,s.validUntil,days); fail("missing boundary accepted");
        }
        catch (IllegalArgumentException expected) { assertTrue(expected.getMessage().contains("chronological")); }
    }
    @Test public void discontinuousEdgesAndShortHorizonAreRejected() {
        PrayerSchedule s=schedule();PrayerSchedule.Day[] days=s.days();PrayerSchedule.Day d=days[1];
        days[1]=new PrayerSchedule.Day(d.date,d.previousIsha-60000L,d.fajr,d.sunrise,d.dhuhr,d.asr,d.maghrib,d.isha,d.nextFajr);
        try {new PrayerSchedule(s.timezone,s.validFrom,s.validUntil,days);fail("discontinuous edge accepted");}
        catch(IllegalArgumentException expected){assertTrue(expected.getMessage().contains("discontinuous"));}
        try {new PrayerSchedule(s.timezone,s.validFrom,s.validUntil,new PrayerSchedule.Day[29]);fail("short horizon accepted");}
        catch(IllegalArgumentException expected){assertTrue(expected.getMessage().contains("30"));}
    }
    @Test public void lastNightUsesActualNextFajrAndCosmeticCadenceStaysNonSecond() {
        PrayerSchedule s=schedule();long now=s.validUntil-60000L;PrayerTimeline t=PrayerTimeline.at(s,now,UTC);
        assertEquals(s.days()[29].nextFajr,t.target);assertEquals("fajr",t.nextId);
        long next=t.cosmeticTrigger();
        if (next != 0L) {
            assertTrue(next - now >= PrayerTimeline.COSMETIC_MIN_INTERVAL_MS
                && next - now <= PrayerTimeline.COSMETIC_MAX_INTERVAL_MS);
        }
        PrayerTimeline earlyNight = PrayerTimeline.at(s, s.days()[29].isha + 60_000L, UTC);
        long earlyNext = earlyNight.cosmeticTrigger();
        assertTrue(earlyNext - earlyNight.now >= PrayerTimeline.COSMETIC_MIN_INTERVAL_MS
            && earlyNext - earlyNight.now <= PrayerTimeline.COSMETIC_MAX_INTERVAL_MS);
    }

    @Test public void cosmeticTriggerStaysWithinQuotaAndHitsExactWarmBoundary() {
        PrayerSchedule s = schedule();
        long midnight = date(13).getTimeInMillis();
        PrayerTimeline midAsr = PrayerTimeline.at(s, midnight + 12 * 3600000L + 60_000L, UTC);
        long midNext = midAsr.cosmeticTrigger();
        assertTrue(midNext - midAsr.now >= PrayerTimeline.COSMETIC_MIN_INTERVAL_MS);
        assertFalse(midAsr.isWarmBoundaryTrigger(midNext));

        // 18 minutes before Asr (15:00) -> next trigger snaps exactly to 15-minute warm boundary (14:45).
        PrayerTimeline beforeWarm = PrayerTimeline.at(s, midnight + 15 * 3600000L - 18 * 60_000L, UTC);
        long warmTrigger = beforeWarm.cosmeticTrigger();
        assertEquals(midnight + 15 * 3600000L - PrayerTimeline.WARM_LEAD_MS, warmTrigger);
        assertTrue(beforeWarm.isWarmBoundaryTrigger(warmTrigger));

        // Dhuhr never triggers warm urgency or a warm-boundary snap.
        PrayerTimeline beforeDhuhr = PrayerTimeline.at(s, midnight + 12 * 3600000L - 18 * 60_000L, UTC);
        long dhuhrNext = beforeDhuhr.cosmeticTrigger();
        assertFalse(beforeDhuhr.isWarmBoundaryTrigger(dhuhrNext));
    }
    @Test public void localRenewalBeyondOldHorizonProducesRealFollowingDay() {
        PrayerSchedule.Calculation config=new PrayerSchedule.Calculation(21.3891,39.8579,4,0);
        Calendar future=date(13);future.add(Calendar.DATE,65);
        PrayerSchedule renewed=PrayerSchedule.renew(future.getTimeInMillis(),UTC,config);
        assertFalse(renewed.needsRenewal(future.getTimeInMillis(),UTC));
        Calendar following=PrayerSchedule.midnight(renewed.validFrom,UTC);following.add(Calendar.DATE,30);
        long expected=NativePrayerCalculator.calculate(following,config.latitude,config.longitude,config.method,config.madhab)[0];
        assertEquals(expected,renewed.days()[29].nextFajr);
        PrayerTimeline current=PrayerTimeline.at(renewed,future.getTimeInMillis(),UTC);
        assertEquals("isha",current.currentId);
        assertEquals(NativePrayerCalculator.calculate(future,config.latitude,config.longitude,config.method,config.madhab)[0],current.target);
    }
    @Test public void invalidCalculationNeverTurnsIntoDefaultCity() {
        new PrayerSchedule.Calculation(0,0,4,0);
        try { new PrayerSchedule.Calculation(Double.NaN,0,4,0); fail(); } catch (IllegalArgumentException expected) { }
        try { new PrayerSchedule.Calculation(91,0,4,0); fail(); } catch (IllegalArgumentException expected) { }
        try { new PrayerSchedule.Calculation(1,1,6,0); fail(); } catch (IllegalArgumentException expected) { }
    }
    @Test public void horizonValidationUsesCalendarAcrossDst() {
        TimeZone zone=TimeZone.getTimeZone("America/New_York"); Calendar c=Calendar.getInstance(zone);
        c.clear(); c.set(2026,Calendar.OCTOBER,20); long from=c.getTimeInMillis();
        PrayerSchedule.Day[] days=new PrayerSchedule.Day[30];
        for(int i=0;i<30;i++) {
            Calendar prev=(Calendar)c.clone();prev.add(Calendar.DATE,-1);prev.set(Calendar.HOUR_OF_DAY,20);
            Calendar next=(Calendar)c.clone();next.add(Calendar.DATE,1);next.set(Calendar.HOUR_OF_DAY,5);
            long[] events=new long[6];int[] hours={5,6,12,15,18,20};
            for(int j=0;j<6;j++){Calendar e=(Calendar)c.clone();e.set(Calendar.HOUR_OF_DAY,hours[j]);events[j]=e.getTimeInMillis();}
            days[i]=new PrayerSchedule.Day(PrayerSchedule.dateKey(c),prev.getTimeInMillis(),events[0],events[1],events[2],events[3],events[4],events[5],next.getTimeInMillis());c.add(Calendar.DATE,1);
        }
        PrayerSchedule s=new PrayerSchedule(zone.getID(),from,c.getTimeInMillis(),days);
        assertEquals(30,s.days().length);assertEquals(30*86400000L+3600000L,s.validUntil-s.validFrom);
    }
    @Test public void remoteCoordinatesKeepDeviceCivilDatesAndDatedCurrentWindows() {
        for(String id:new String[]{"Pacific/Kiritimati","Etc/GMT+12","America/New_York"}) {
            TimeZone zone=TimeZone.getTimeZone(id);Calendar now=Calendar.getInstance(zone);
            now.clear();now.set(2026,Calendar.OCTOBER,13,12,0,0);
            PrayerSchedule.Calculation config=new PrayerSchedule.Calculation(0,-180,4,0);
            PrayerSchedule s=PrayerSchedule.renew(now.getTimeInMillis(),zone,config);
            long from=PrayerSchedule.midnight(now.getTimeInMillis(),zone).getTimeInMillis();
            Calendar next=PrayerSchedule.midnight(from,zone);next.add(Calendar.DATE,1);
            for(int hour=0;hour<24;hour++) {
                now.set(Calendar.HOUR_OF_DAY,hour);
                PrayerTimeline t=PrayerTimeline.at(s,now.getTimeInMillis(),zone);
                assertTrue(t.start<=now.getTimeInMillis());
                assertTrue(t.target>now.getTimeInMillis());
                long[] local=s.localEvents(now.getTimeInMillis(),zone,t.day);
                for(long event:local) assertTrue(event>=from && event<next.getTimeInMillis());
            }
        }
    }
    @Test(expected = IllegalArgumentException.class)
    public void shiftedEpochTimestampsAreRejectedByConstructor() {
        PrayerSchedule.Day[] days = schedule().days();
        Calendar shifted = date(14);
        shifted.add(Calendar.YEAR, 1);
        long shiftedMidnight = shifted.getTimeInMillis();
        days[0] = new PrayerSchedule.Day("2026-10-13", shiftedMidnight - 4*3600000L,
            shiftedMidnight+5*3600000L, shiftedMidnight+6*3600000L, shiftedMidnight+12*3600000L,
            shiftedMidnight+15*3600000L, shiftedMidnight+18*3600000L, shiftedMidnight+20*3600000L, shiftedMidnight+29*3600000L);
        Calendar end = date(13); end.add(Calendar.DATE, 30);
        new PrayerSchedule("UTC", date(13).getTimeInMillis(), end.getTimeInMillis(), days);
    }
    @Test
    public void unresolvableAstronomicalRenewalFailsExplicitlyWithoutFabricatingTimes() {
        Calendar now = Calendar.getInstance(UTC);
        now.clear();
        now.set(2026, Calendar.MAY, 22, 12, 0, 0);
        PrayerSchedule.Calculation config = new PrayerSchedule.Calculation(69, 18.96, 1, 0);
        assertThrows(IllegalStateException.class,
            () -> PrayerSchedule.renew(now.getTimeInMillis(), UTC, config));
    }
    @Test
    public void intermediateAstronomicalCollapseFailsRenewalWithoutFabrication() {
        Calendar now = Calendar.getInstance(UTC);
        now.clear();
        now.set(2026, Calendar.MAY, 20, 12, 0, 0);
        PrayerSchedule.Calculation config = new PrayerSchedule.Calculation(69, 18.96, 1, 0);
        // Real May 17-20 engine results supply complete May 18/19 renewal rows.
        long[][] prefix = new long[4][];
        for (int i = 0; i < prefix.length; i++) {
            Calendar day = (Calendar) now.clone();
            day.add(Calendar.DATE, i - 3);
            prefix[i] = NativePrayerCalculator.calculate(day, config.latitude, config.longitude, config.method, config.madhab);
            for (int prayer = 0; prayer < 6; prayer++) {
                assertTrue("Positive engine event on " + PrayerSchedule.dateKey(day), prefix[i][prayer] > 0);
                if (prayer > 0) assertTrue(prefix[i][prayer - 1] < prefix[i][prayer]);
            }
        }
        for (int row = 1; row <= 2; row++) {
            assertTrue(prefix[row - 1][5] < prefix[row][0]);
            assertTrue(prefix[row][5] < prefix[row + 1][0]);
        }
        Calendar firstUnresolved = (Calendar) now.clone();
        firstUnresolved.add(Calendar.DATE, 1);
        assertThrows(IllegalStateException.class,
            () -> NativePrayerCalculator.calculate(firstUnresolved, config.latitude, config.longitude, config.method, config.madhab));
        assertThrows(IllegalStateException.class,
            () -> PrayerSchedule.renew(now.getTimeInMillis(), UTC, config));
    }
    @Test(expected = IllegalArgumentException.class)
    public void corruptFirstPreviousIshaIsRejectedByConstructor() {
        PrayerSchedule.Day[] days = schedule().days();
        Calendar shifted = date(13);
        shifted.add(Calendar.YEAR, -1);
        long shiftedMidnight = shifted.getTimeInMillis();
        PrayerSchedule.Day d = days[0];
        days[0] = new PrayerSchedule.Day(d.date, shiftedMidnight, d.fajr, d.sunrise, d.dhuhr, d.asr, d.maghrib, d.isha, d.nextFajr);
        Calendar end = date(13); end.add(Calendar.DATE, 30);
        new PrayerSchedule("UTC", date(13).getTimeInMillis(), end.getTimeInMillis(), days);
    }
    @Test(expected = IllegalArgumentException.class)
    public void corruptLastNextFajrIsRejectedByConstructor() {
        PrayerSchedule.Day[] days = schedule().days();
        Calendar shifted = date(13);
        shifted.add(Calendar.YEAR, 1);
        long shiftedMidnight = shifted.getTimeInMillis();
        PrayerSchedule.Day d = days[29];
        days[29] = new PrayerSchedule.Day(d.date, d.previousIsha, d.fajr, d.sunrise, d.dhuhr, d.asr, d.maghrib, d.isha, shiftedMidnight);
        Calendar end = date(13); end.add(Calendar.DATE, 30);
        new PrayerSchedule("UTC", date(13).getTimeInMillis(), end.getTimeInMillis(), days);
    }
    @Test
    public void validEngineDerivedSchedulePassesOuterBoundaryValidation() {
        PrayerSchedule.Calculation config = new PrayerSchedule.Calculation(21.3891, 39.8579, 4, 0);
        PrayerSchedule valid = PrayerSchedule.renew(date(15).getTimeInMillis(), UTC, config);
        valid.validateOuterBoundaries(config);
        PrayerSchedule.Day today = valid.dayAt(date(15).getTimeInMillis(), UTC);
        PrayerTimeline timeline = PrayerTimeline.at(valid, today.fajr, UTC);
        assertEquals("fajr", timeline.currentId);
        assertEquals("sunrise", timeline.nextId);
        assertEquals(today.sunrise, timeline.target);
    }
    @Test
    public void slightlyShiftedFirstPreviousIshaFailsOuterBoundaryValidation() {
        PrayerSchedule.Calculation config = new PrayerSchedule.Calculation(21.3891, 39.8579, 4, 0);
        PrayerSchedule valid = PrayerSchedule.renew(date(15).getTimeInMillis(), UTC, config);
        valid.validateOuterBoundaries(config);
        for (long shift : new long[] {-60000L, 60000L, -3600000L, 3600000L}) {
            PrayerSchedule.Day[] days = valid.days();
            PrayerSchedule.Day d = days[0];
            days[0] = new PrayerSchedule.Day(d.date, d.previousIsha + shift, d.fajr, d.sunrise, d.dhuhr, d.asr, d.maghrib, d.isha, d.nextFajr);
            // Construction must succeed; only astronomical validation may reject.
            PrayerSchedule candidate = new PrayerSchedule(valid.timezone, valid.validFrom, valid.validUntil, days);
            assertThrows(IllegalArgumentException.class, () -> candidate.validateOuterBoundaries(config));
        }
    }
    @Test
    public void slightlyShiftedLastNextFajrFailsOuterBoundaryValidation() {
        PrayerSchedule.Calculation config = new PrayerSchedule.Calculation(21.3891, 39.8579, 4, 0);
        PrayerSchedule valid = PrayerSchedule.renew(date(15).getTimeInMillis(), UTC, config);
        valid.validateOuterBoundaries(config);
        for (long shift : new long[] {-60000L, 60000L, -3600000L, 3600000L}) {
            PrayerSchedule.Day[] days = valid.days();
            PrayerSchedule.Day d = days[29];
            days[29] = new PrayerSchedule.Day(d.date, d.previousIsha, d.fajr, d.sunrise, d.dhuhr, d.asr, d.maghrib, d.isha, d.nextFajr + shift);
            PrayerSchedule candidate = new PrayerSchedule(valid.timezone, valid.validFrom, valid.validUntil, days);
            assertThrows(IllegalArgumentException.class, () -> candidate.validateOuterBoundaries(config));
        }
    }
    @Test
    public void upcomingEventsRollForwardIntoFollowingDayAtNight() {
        PrayerSchedule sched = schedule();
        PrayerSchedule.Day today = sched.days()[10];
        PrayerSchedule.Day tomorrow = sched.days()[11];
        long afterMaghrib = today.maghrib + 60000L;
        PrayerSchedule.Upcoming up = sched.upcomingEvents(afterMaghrib);
        assertArrayEquals(new String[]{"isha", "fajr", "sunrise", "dhuhr"}, up.ids);
        assertArrayEquals(new long[]{today.isha, tomorrow.fajr, tomorrow.sunrise, tomorrow.dhuhr}, up.timestamps);
    }
    @Test
    public void iqamaGapPhaseRunsBetweenAdhanAndIqamaWithoutWarmUrgencyThenHandsOffCleanly() {
        PrayerSchedule sched = schedule();
        PrayerSchedule.Day day = sched.days()[5]; // 2026-10-18 (Sunday)
        NativePresentation.IqamaConfig iqama = NativePresentation.IqamaConfig.gaps(true, 25, 20, 20, 10, 20);

        // Before Maghrib Adhan: unchanged Adhan phase
        PrayerTimeline before = PrayerTimeline.at(sched, day.maghrib - 60_000L, UTC, iqama);
        assertFalse(before.iqamaPhase);
        assertEquals("maghrib", before.nextId);
        assertEquals(day.maghrib, before.target);

        // At Maghrib Adhan: enters 10-minute Iqama phase, calm (warm=false)
        PrayerTimeline atAdhan = PrayerTimeline.at(sched, day.maghrib, UTC, iqama);
        assertTrue(atAdhan.iqamaPhase);
        assertFalse(atAdhan.warm);
        assertEquals("maghrib", atAdhan.currentId);
        assertEquals("maghrib", atAdhan.nextId);
        assertEquals(day.maghrib, atAdhan.start);
        assertEquals(day.maghrib + 10 * 60_000L, atAdhan.target);
        long cosmetic = atAdhan.cosmeticTrigger();
        assertEquals("10-minute Iqama schedules 90s non-wakeup progress refresh",
                day.maghrib + PrayerTimeline.IQAMA_COSMETIC_MIN_INTERVAL_MS, cosmetic);
        assertFalse(atAdhan.isWarmBoundaryTrigger(cosmetic));

        // 20-minute Isha gap steps at 2.5 min (gap / 8, bounded between 90s and 3m)
        PrayerTimeline ishaAdhan = PrayerTimeline.at(sched, day.isha, UTC, iqama);
        assertEquals("20-minute Iqama schedules 2.5m non-wakeup progress refresh",
                day.isha + 150_000L, ishaAdhan.cosmeticTrigger());

        // Exactly at Iqama time: enters 1-minute "Iqama NOW" hold (no countdown/cosmetic alarms)
        long iqamaAt = day.maghrib + 10 * 60_000L;
        PrayerTimeline atIqamaNow = PrayerTimeline.at(sched, iqamaAt, UTC, iqama);
        assertFalse(atIqamaNow.iqamaPhase);
        assertTrue("Iqama time enters 1-minute NOW hold", atIqamaNow.iqamaNowPhase);
        assertFalse(atIqamaNow.warm);
        assertEquals("maghrib", atIqamaNow.currentId);
        assertEquals("maghrib", atIqamaNow.nextId);
        assertEquals(iqamaAt, atIqamaNow.start);
        assertEquals(iqamaAt + PrayerTimeline.IQAMA_NOW_DURATION_MS, atIqamaNow.target);
        assertEquals("1-minute NOW hold schedules zero cosmetic progress refreshes", 0L, atIqamaNow.cosmeticTrigger());

        // Still inside 1-minute NOW hold at +59s
        PrayerTimeline atIqamaNowEnd = PrayerTimeline.at(sched, iqamaAt + 59_000L, UTC, iqama);
        assertTrue(atIqamaNowEnd.iqamaNowPhase);

        // Exactly 1 minute after Iqama: hands off cleanly back to next prayer (Isha Adhan)
        PrayerTimeline afterIqamaNow = PrayerTimeline.at(sched, iqamaAt + PrayerTimeline.IQAMA_NOW_DURATION_MS, UTC, iqama);
        assertFalse(afterIqamaNow.iqamaPhase);
        assertFalse(afterIqamaNow.iqamaNowPhase);
        assertEquals("maghrib", afterIqamaNow.currentId);
        assertEquals("isha", afterIqamaNow.nextId);
        assertEquals(day.isha, afterIqamaNow.target);
    }
    @Test
    public void iqamaSkipsFridayDhuhrByDefaultAndSupportsPostMidnightIsha() {
        PrayerSchedule sched = schedule();
        PrayerSchedule.Day friday = sched.days()[3]; // 2026-10-16 (Friday)
        NativePresentation.IqamaConfig skipOn = NativePresentation.IqamaConfig.gaps(true, 25, 20, 20, 10, 20);
        PrayerTimeline fridayDhuhr = PrayerTimeline.at(sched, friday.dhuhr + 60_000L, UTC, skipOn);
        assertFalse("Friday Dhuhr skips Iqama when skipFridayDhuhr=true", fridayDhuhr.iqamaPhase);
        assertEquals("asr", fridayDhuhr.nextId);

        NativePresentation.IqamaConfig skipOff = NativePresentation.IqamaConfig.gaps(false, 25, 20, 20, 10, 20);
        PrayerTimeline fridayDhuhrIncluded = PrayerTimeline.at(sched, friday.dhuhr + 60_000L, UTC, skipOff);
        assertTrue("Friday Dhuhr enters Iqama when skipFridayDhuhr=false", fridayDhuhrIncluded.iqamaPhase);
        assertEquals(friday.dhuhr + 20 * 60_000L, fridayDhuhrIncluded.target);

        // Null/empty iqama matches 3-arg PrayerTimeline.at identically
        PrayerTimeline plain = PrayerTimeline.at(sched, friday.maghrib + 60_000L, UTC);
        PrayerTimeline withNull = PrayerTimeline.at(sched, friday.maghrib + 60_000L, UTC, null);
        assertEquals(plain.target, withNull.target);
        assertEquals(plain.iqamaPhase, withNull.iqamaPhase);
    }
    @Test
    public void iqamaFixedClockSupportsOvernightIshaAndRejectsOutOfWindowTimes() {
        PrayerSchedule sched = schedule();
        PrayerSchedule.Day day = sched.days()[5]; // 2026-10-18 (Sunday)
        // Fajr fixed 12:00 (after sunrise -> rejected); Asr fixed 15:30 (valid); Isha fixed 00:30 (crosses midnight -> valid)
        int[] modes = {
            NativePresentation.IqamaConfig.MODE_FIXED,
            NativePresentation.IqamaConfig.MODE_OFF,
            NativePresentation.IqamaConfig.MODE_FIXED,
            NativePresentation.IqamaConfig.MODE_OFF,
            NativePresentation.IqamaConfig.MODE_FIXED
        };
        int[] gaps = {0, 0, 0, 0, 0};
        int[] hours = {12, 0, 15, 0, 0};
        int[] mins = {0, 0, 30, 0, 30};
        NativePresentation.IqamaConfig cfg = new NativePresentation.IqamaConfig(true, modes, gaps, hours, mins);

        assertEquals("Fajr fixed clock after sunrise is ignored",
                0L, cfg.resolve(0, day.fajr, day.sunrise, UTC));

        PrayerTimeline asrIqama = PrayerTimeline.at(sched, day.asr + 5 * 60_000L, UTC, cfg);
        assertTrue(asrIqama.iqamaPhase);
        assertEquals(day.asr + 30 * 60_000L, asrIqama.target);

        // Post-midnight Isha (00:15 UTC on 2026-10-18, between previousIsha 20:00 and fajr 05:00)
        long afterMidnight = day.fajr - 4 * 3600_000L - 45 * 60_000L; // 00:15
        PrayerTimeline overnight = PrayerTimeline.at(sched, afterMidnight, UTC, cfg);
        assertTrue("Post-midnight Isha resolves overnight fixed Iqama at 00:30", overnight.iqamaPhase);
        assertEquals("isha", overnight.currentId);
        assertEquals(afterMidnight + 15 * 60_000L, overnight.target);
    }
}
