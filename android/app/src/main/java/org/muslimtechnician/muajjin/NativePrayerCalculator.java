package org.muslimtechnician.muajjin;

import java.util.Calendar;

/*
 * Port of adhan-js 4.4.3 lib/esm/PrayerTimes.js, CalculationMethod.js,
 * CalculationParameters.js, DateUtils.js, TimeComponents.js and Madhab.js.
 * Copyright (c) 2016 Batoul Apps. MIT permission notice is packaged in
 * assets/native-engine-licenses.txt. Provenance: tests/native/PROVENANCE.txt.
 * https://github.com/batoulapps/adhan-js/tree/v4.4.3/src
 */
public final class NativePrayerCalculator {
    private NativePrayerCalculator() {}

    /**
     * Calculate actual epoch milliseconds [fajr, sunrise, dhuhr, asr, maghrib, isha].
     * The supplied Calendar's local year/month/day and timezone define the date;
     * coordinates do not silently select another timezone. Caller is not mutated.
     *
     * @throws IllegalArgumentException for invalid date/coordinates/method/madhab
     * @throws IllegalStateException for unresolved astronomical prayer outcomes
     */
    public static long[] calculate(Calendar date, double latitude, double longitude, int method, int madhab) {
        return calculate(date, latitude, longitude, method, madhab, null);
    }

    /**
     * Calculate actual epoch milliseconds with optional 6-element user minute adjustments
     * [fajr, sunrise, dhuhr, asr, maghrib, isha] constrained to [-60, 60].
     */
    public static long[] calculate(Calendar date, double latitude, double longitude, int method, int madhab, int[] userAdjustments) {
        NativeCalendarMath.requireDate(date);
        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90
                || !Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Prayer coordinates must be finite and within latitude/longitude ranges");
        }
        if (madhab != 0 && madhab != 1) {
            throw new IllegalArgumentException("Unsupported madhab; expected 0 (Shafi) or 1 (Hanafi)");
        }
        if (userAdjustments != null) {
            if (userAdjustments.length != 6) {
                throw new IllegalArgumentException("User prayer adjustments must contain 6 entries");
            }
            for (int adjustment : userAdjustments) {
                if (adjustment < -60 || adjustment > 60) {
                    throw new IllegalArgumentException("User prayer adjustments must be between -60 and 60 minutes");
                }
            }
        }
        Method parameters = Method.forId(method);
        int year = date.get(Calendar.YEAR);
        int month = date.get(Calendar.MONTH) + 1;
        int day = date.get(Calendar.DAY_OF_MONTH);
        long midnightUtc = NativeCalendarMath.ordinal(year, month, day) * 86400000L;
        NativeSolarMath.SolarTime solar = new NativeSolarMath.SolarTime(year, month, day, latitude, longitude);
        double dhuhr = instant(midnightUtc, solar.transit);
        double sunrise = instant(midnightUtc, solar.sunrise);
        double sunset = instant(midnightUtc, solar.sunset);
        // Calendar addition mirrors upstream dateByAddingDays, even across DST
        // or an entirely skipped local date (e.g. Pacific/Apia in December 2011).
        Calendar tomorrow = (Calendar) date.clone();
        tomorrow.add(Calendar.DAY_OF_MONTH, 1);
        NativeCalendarMath.requireDate(tomorrow);
        NativeSolarMath.SolarTime tomorrowSolar = new NativeSolarMath.SolarTime(
                tomorrow.get(Calendar.YEAR), tomorrow.get(Calendar.MONTH) + 1,
                tomorrow.get(Calendar.DAY_OF_MONTH), latitude, longitude);
        double tomorrowSunrise = instant(NativeCalendarMath.ordinal(tomorrow) * 86400000L, tomorrowSolar.sunrise);
        double night = (tomorrowSunrise - sunset) / 1000;
        double asr = instant(midnightUtc, solar.afternoon(madhab == 1 ? 2 : 1));
        double fajr = instant(midnightUtc, solar.hourAngle(-parameters.fajrAngle, false));
        boolean moonsighting = parameters == Method.MOONSIGHTING;
        if (moonsighting && latitude >= 55) fajr = addSeconds(sunrise, -night / 7);
        int dayOfYear = NativeCalendarMath.dayOfYear(year, month, day);
        double safeFajr = moonsighting
                ? NativeSolarMath.morningTwilight(latitude, dayOfYear, year, sunrise)
                : addSeconds(sunrise, -0.5 * night);
        if (Double.isNaN(fajr) || safeFajr > fajr) fajr = safeFajr;
        double isha;
        if (parameters.ishaInterval > 0) {
            isha = addSeconds(sunset, parameters.ishaInterval * 60);
        } else {
            isha = instant(midnightUtc, solar.hourAngle(-parameters.ishaAngle, true));
            if (moonsighting && latitude >= 55) isha = addSeconds(sunset, night / 7);
            double safeIsha = moonsighting
                    ? NativeSolarMath.eveningTwilight(latitude, dayOfYear, year, sunset)
                    : addSeconds(sunset, 0.5 * night);
            if (Double.isNaN(isha) || safeIsha < isha) isha = safeIsha;
        }
        double maghrib = sunset;
        if (parameters.maghribAngle != 0) {
            double angleBased = instant(midnightUtc, solar.hourAngle(-parameters.maghribAngle, true));
            if (sunset < angleBased && isha > angleBased) maghrib = angleBased;
        }
        int uFajr = userAdjustments == null ? 0 : userAdjustments[0];
        int uSunrise = userAdjustments == null ? 0 : userAdjustments[1];
        int uDhuhr = userAdjustments == null ? 0 : userAdjustments[2];
        int uAsr = userAdjustments == null ? 0 : userAdjustments[3];
        int uMaghrib = userAdjustments == null ? 0 : userAdjustments[4];
        int uIsha = userAdjustments == null ? 0 : userAdjustments[5];
        // Supported factories use MiddleOfTheNight, unresolved polar circles and
        // Shafaq.General, combining method and optional user minute adjustments cleanly.
        return new long[] {
            adjustedRounded(fajr, parameters.fajrAdjustment + uFajr, parameters.roundUp),
            adjustedRounded(sunrise, parameters.sunriseAdjustment + uSunrise, parameters.roundUp),
            adjustedRounded(dhuhr, parameters.dhuhrAdjustment + uDhuhr, parameters.roundUp),
            adjustedRounded(asr, parameters.asrAdjustment + uAsr, parameters.roundUp),
            adjustedRounded(maghrib, parameters.maghribAdjustment + uMaghrib, parameters.roundUp),
            adjustedRounded(isha, parameters.ishaAdjustment + uIsha, parameters.roundUp)
        };
    }

    private static long adjustedRounded(double epoch, int totalMinutes, boolean roundUp) {
        double shifted = totalMinutes == 0 ? epoch : addSeconds(epoch, totalMinutes * 60);
        return rounded(shifted, roundUp);
    }

    public static boolean isSupportedMethod(int id) {
        switch (id) {
            case 1: case 2: case 3: case 4: case 5: case 7: case 8: case 9:
            case 10: case 11: case 12: case 13: case 14: case 15:
            case 17: case 18: case 19: case 20: case 21: case 23: case 24:
                return true;
            default:
                return false;
        }
    }

    // TimeComponents floors hours, minutes and seconds separately. Rounding
    // decimal hours directly to milliseconds would disagree with adhan-js.
    private static double instant(long midnightUtc, double hoursValue) {
        if (!Double.isFinite(hoursValue)) return Double.NaN;
        double hours = Math.floor(hoursValue);
        double minutes = Math.floor((hoursValue - hours) * 60);
        double seconds = Math.floor((hoursValue - (hours + minutes / 60)) * 60 * 60);
        return midnightUtc + hours * 3600000 + minutes * 60000 + seconds * 1000;
    }

    static double addSeconds(double epoch, double seconds) {
        double value = epoch + seconds * 1000;
        // JavaScript Date TimeClip truncates fractional milliseconds toward zero.
        return Double.isFinite(value) ? (double) (long) value : Double.NaN;
    }

    private static long rounded(double epoch, boolean roundUp) {
        if (!Double.isFinite(epoch)) {
            throw new IllegalStateException("Unresolved astronomical prayer outcome for the requested date and coordinates");
        }
        long millis = (long) epoch;
        int seconds = (int) Math.floorMod(Math.floorDiv(millis, 1000), 60);
        // Upstream UP advances to the next minute even at exactly :00, and
        // preserves milliseconds from high-latitude fractional-night fallbacks.
        int offset = roundUp ? 60 - seconds : seconds >= 30 ? 60 - seconds : -seconds;
        return millis + offset * 1000L;
    }

    // Immutable factory parameters, so neither method nor madhab state leaks.
    private enum Method {
        KARACHI(18, 18, 0, 0, 0, 0, 1, 0, 0, 0, false),
        NORTH_AMERICA(15, 15, 0, 0, 0, 0, 1, 0, 0, 0, false),
        MUSLIM_WORLD_LEAGUE(18, 17, 0, 0, 0, 0, 1, 0, 0, 0, false),
        UMM_AL_QURA(18.5, 0, 90, 0, 0, 0, 0, 0, 0, 0, false),
        EGYPTIAN(19.5, 17.5, 0, 0, 0, 0, 1, 0, 0, 0, false),
        TEHRAN(17.7, 14, 0, 4.5, 0, 0, 0, 0, 0, 0, false),
        DUBAI(18.2, 18.2, 0, 0, 0, -3, 3, 3, 3, 0, false),
        KUWAIT(18, 17.5, 0, 0, 0, 0, 0, 0, 0, 0, false),
        QATAR(18, 0, 90, 0, 0, 0, 0, 0, 0, 0, false),
        SINGAPORE(20, 18, 0, 0, 0, 0, 1, 0, 0, 0, true),
        MOONSIGHTING(18, 18, 0, 0, 0, 0, 5, 0, 3, 0, false),
        TURKEY(18, 17, 0, 0, 0, -7, 5, 4, 7, 0, false),
        RUSSIA(16, 15, 0, 0, 0, 0, 1, 0, 0, 0, false),
        JAKIM(20, 18, 0, 0, 0, 0, 1, 0, 0, 0, false),
        TUNISIA(18, 18, 0, 0, 0, 0, 1, 0, 0, 0, false),
        ALGERIA(18, 17, 0, 0, 0, 0, 1, 0, 0, 0, false),
        KEMENAG(20, 18, 0, 0, 2, -2, 2, 2, 2, 2, false),
        MOROCCO(19, 17, 0, 0, 0, 0, 5, 0, 5, 0, false),
        JORDAN(18, 18, 0, 0, 0, 0, 1, 0, 5, 0, false),
        FRANCE(12, 12, 0, 0, 0, 0, 1, 0, 0, 0, false);

        final double fajrAngle;
        final double ishaAngle;
        final int ishaInterval;
        final double maghribAngle;
        final int fajrAdjustment;
        final int sunriseAdjustment;
        final int dhuhrAdjustment;
        final int asrAdjustment;
        final int maghribAdjustment;
        final int ishaAdjustment;
        final boolean roundUp;

        Method(double fajrAngle, double ishaAngle, int ishaInterval, double maghribAngle,
                int fajrAdjustment, int sunriseAdjustment, int dhuhrAdjustment, int asrAdjustment,
                int maghribAdjustment, int ishaAdjustment, boolean roundUp) {
            this.fajrAngle = fajrAngle;
            this.ishaAngle = ishaAngle;
            this.ishaInterval = ishaInterval;
            this.maghribAngle = maghribAngle;
            this.fajrAdjustment = fajrAdjustment;
            this.sunriseAdjustment = sunriseAdjustment;
            this.dhuhrAdjustment = dhuhrAdjustment;
            this.asrAdjustment = asrAdjustment;
            this.maghribAdjustment = maghribAdjustment;
            this.ishaAdjustment = ishaAdjustment;
            this.roundUp = roundUp;
        }

        static Method forId(int id) {
            switch (id) {
                case 1: return KARACHI;
                case 2: return NORTH_AMERICA;
                case 3: return MUSLIM_WORLD_LEAGUE;
                case 4: return UMM_AL_QURA;
                case 5: return EGYPTIAN;
                case 7: return TEHRAN;
                case 8: return DUBAI;
                case 9: return KUWAIT;
                case 10: return QATAR;
                case 11: return SINGAPORE;
                case 12:
                case 15: return MOONSIGHTING;
                case 13: return TURKEY;
                case 14: return RUSSIA;
                case 17: return JAKIM;
                case 18: return TUNISIA;
                case 19: return ALGERIA;
                case 20: return KEMENAG;
                case 21: return MOROCCO;
                case 23: return JORDAN;
                case 24: return FRANCE;
                default: throw new IllegalArgumentException("Unsupported prayer calculation method: " + id);
            }
        }
    }
}
