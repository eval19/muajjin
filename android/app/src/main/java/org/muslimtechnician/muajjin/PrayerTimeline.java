package org.muslimtechnician.muajjin;

import java.util.TimeZone;

/** One instant and stable prayer IDs, independent of Android and translated labels. */
public final class PrayerTimeline {
    public static final long COSMETIC_MIN_INTERVAL_MS = 600_000L; // 10 min (<= 6/hr, under Working Set 10/hr quota)
    public static final long COSMETIC_MAX_INTERVAL_MS = 900_000L; // 15 min
    public static final long IQAMA_COSMETIC_MIN_INTERVAL_MS = 90_000L;  // 90s (~5-8 non-wakeup steps across short gap)
    public static final long IQAMA_COSMETIC_MAX_INTERVAL_MS = 180_000L; // 3 min cap for longer gaps
    public static final long IQAMA_NOW_DURATION_MS = 60_000L;           // 1 min "Iqama NOW" arrival hold
    public static final long WARM_LEAD_MS = 900_000L;                   // 15 min urgent window

    public final PrayerSchedule.Day day;
    public final long now,start,target;
    public final String currentId,nextId;
    public final int progress;
    public final boolean warm;
    public final boolean iqamaPhase;
    public final boolean iqamaNowPhase;
    private PrayerTimeline(PrayerSchedule.Day day,long now,long start,long target,String currentId,String nextId,boolean iqamaPhase,boolean iqamaNowPhase) {
        this.day=day;this.now=now;this.start=start;this.target=target;this.currentId=currentId;this.nextId=nextId;
        this.iqamaPhase=iqamaPhase;
        this.iqamaNowPhase=iqamaNowPhase;
        this.progress=iqamaNowPhase ? 1000 : (int)Math.min(1000,Math.max(0,(now-start)*1000/(target-start)));
        this.warm=!iqamaPhase && !iqamaNowPhase && target>now && target-now<=WARM_LEAD_MS && !"dhuhr".equals(nextId);
    }
    public static PrayerTimeline at(PrayerSchedule schedule,long now,TimeZone zone) {
        return at(schedule,now,zone,null);
    }
    public static PrayerTimeline at(PrayerSchedule schedule,long now,TimeZone zone,NativePresentation.IqamaConfig iqama) {
        if(schedule==null) return null;
        PrayerSchedule.Day d=schedule.dayAt(now,zone);if(d==null) return null;
        if(now<d.fajr) return phaseOrIqama(d,now,d.previousIsha,d.fajr,"isha","fajr",4,zone,iqama);
        if(now<d.sunrise) return phaseOrIqama(d,now,d.fajr,d.sunrise,"fajr","sunrise",0,zone,iqama);
        if(now<d.dhuhr) return new PrayerTimeline(d,now,d.sunrise,d.dhuhr,"","dhuhr",false,false);
        if(now<d.asr) return phaseOrIqama(d,now,d.dhuhr,d.asr,"dhuhr","asr",1,zone,iqama);
        if(now<d.maghrib) return phaseOrIqama(d,now,d.asr,d.maghrib,"asr","maghrib",2,zone,iqama);
        if(now<d.isha) return phaseOrIqama(d,now,d.maghrib,d.isha,"maghrib","isha",3,zone,iqama);
        return phaseOrIqama(d,now,d.isha,d.nextFajr,"isha","fajr",4,zone,iqama);
    }
    private static PrayerTimeline phaseOrIqama(
            PrayerSchedule.Day d,long now,long start,long boundary,
            String currentId,String nextId,int prayerIndex,TimeZone zone,NativePresentation.IqamaConfig iqama) {
        if (iqama != null && now >= start) {
            long iqamaTs = iqama.resolve(prayerIndex, start, boundary, zone);
            if (iqamaTs > start && iqamaTs < boundary) {
                if (now < iqamaTs) {
                    return new PrayerTimeline(d, now, start, iqamaTs, currentId, currentId, true, false);
                }
                long nowEnd = Math.min(boundary, iqamaTs + IQAMA_NOW_DURATION_MS);
                if (now < nowEnd) {
                    return new PrayerTimeline(d, now, iqamaTs, nowEnd, currentId, currentId, false, true);
                }
            }
        }
        return new PrayerTimeline(d, now, start, boundary, currentId, nextId, false, false);
    }
    public long cosmeticTrigger() {
        if (iqamaNowPhase) {
            return 0L;
        }
        if (iqamaPhase) {
            long interval = Math.max(IQAMA_COSMETIC_MIN_INTERVAL_MS,
                    Math.min(IQAMA_COSMETIC_MAX_INTERVAL_MS, (target - start) / 8));
            long trigger = now + interval;
            return trigger < target ? trigger : 0L;
        }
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
        return !iqamaPhase && trigger > 0L && !"dhuhr".equals(nextId) && trigger == target - WARM_LEAD_MS;
    }
}
