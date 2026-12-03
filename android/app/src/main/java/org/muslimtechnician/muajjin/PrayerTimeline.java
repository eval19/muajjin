package org.muslimtechnician.muajjin;

import java.util.TimeZone;

/** One instant and stable prayer IDs, independent of Android and translated labels. */
public final class PrayerTimeline {
    public static final long COSMETIC_MIN_INTERVAL_MS = 600_000L; // 10 min (<= 6/hr, under Working Set 10/hr quota)
    public static final long COSMETIC_MAX_INTERVAL_MS = 900_000L; // 15 min
    public static final long WARM_LEAD_MS = 900_000L;             // 15 min urgent window

    public final PrayerSchedule.Day day;
    public final long now,start,target;
    public final String currentId,nextId;
    public final int progress;
    public final boolean warm;
    private PrayerTimeline(PrayerSchedule.Day day,long now,long start,long target,String currentId,String nextId) {
        this.day=day;this.now=now;this.start=start;this.target=target;this.currentId=currentId;this.nextId=nextId;
        this.progress=(int)Math.min(1000,Math.max(0,(now-start)*1000/(target-start)));
        this.warm=target>now && target-now<=WARM_LEAD_MS && !"dhuhr".equals(nextId);
    }
    public static PrayerTimeline at(PrayerSchedule schedule,long now,TimeZone zone) {
        if(schedule==null) return null;
        PrayerSchedule.Day d=schedule.dayAt(now,zone);if(d==null) return null;
        if(now<d.fajr) return new PrayerTimeline(d,now,d.previousIsha,d.fajr,"isha","fajr");
        if(now<d.sunrise) return new PrayerTimeline(d,now,d.fajr,d.sunrise,"fajr","sunrise");
        if(now<d.dhuhr) return new PrayerTimeline(d,now,d.sunrise,d.dhuhr,"","dhuhr");
        if(now<d.asr) return new PrayerTimeline(d,now,d.dhuhr,d.asr,"dhuhr","asr");
        if(now<d.maghrib) return new PrayerTimeline(d,now,d.asr,d.maghrib,"asr","maghrib");
        if(now<d.isha) return new PrayerTimeline(d,now,d.maghrib,d.isha,"maghrib","isha");
        return new PrayerTimeline(d,now,d.isha,d.nextFajr,"isha","fajr");
    }
    public long cosmeticTrigger() {
        long interval = Math.max(COSMETIC_MIN_INTERVAL_MS,
                Math.min(COSMETIC_MAX_INTERVAL_MS, (target - start) / 24));
        long trigger = now + interval;
        long warmAt = target - WARM_LEAD_MS;
        if (!"dhuhr".equals(nextId) && warmAt > now && warmAt < trigger) {
            trigger = warmAt;
        }
        return trigger < target ? trigger : 0L;
    }

    public boolean isWarmBoundaryTrigger(long trigger) {
        return trigger > 0L && !"dhuhr".equals(nextId) && trigger == target - WARM_LEAD_MS;
    }
}
