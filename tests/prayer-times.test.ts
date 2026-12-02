import { describe, expect, test } from 'bun:test';
import { calculatePrayerInstants, calculatePrayerTimesLocally, SUPPORTED_METHOD_IDS } from '../src/services/prayer-times-local';
import { DEFAULT_SETTINGS } from '../src/constants/default-settings';
import { recommendPrayerPreset } from '../src/utils/prayer-preset-recommender';

// A zero coordinate must not silently select a different location.
describe('local prayer coordinates', () => {
  const date = new Date(2026, 2, 20, 12);
  test('equator and prime meridian retain their requested location', () => {
    const atZero = calculatePrayerTimesLocally(date, {
      ...DEFAULT_SETTINGS, latitude: 0, longitude: 0,
    });
    const nearZero = calculatePrayerTimesLocally(date, {
      ...DEFAULT_SETTINGS, latitude: 0.000001, longitude: 0.000001,
    });
    expect(atZero).toEqual(nearZero);
  });
  test.each([
    { latitude: Number.NaN, longitude: 10 },
    { latitude: 91, longitude: 10 },
    { latitude: 10, longitude: 181 },
  ])('rejects invalid calculation coordinates %j', (coordinates) => {
    expect(() => calculatePrayerTimesLocally(date, {
      ...DEFAULT_SETTINGS, ...coordinates,
    })).toThrow();
  });
  test('Hanafi parameters do not leak into later Shafi calculations', () => {
    const shafi = calculatePrayerTimesLocally(date, {
      ...DEFAULT_SETTINGS, madhab: 0,
    });
    const hanafi = calculatePrayerTimesLocally(date, {
      ...DEFAULT_SETTINGS, madhab: 1,
    });
    expect(hanafi.Asr).not.toBe(shafi.Asr);
    expect(calculatePrayerTimesLocally(date, {
      ...DEFAULT_SETTINGS, madhab: 0,
    })).toEqual(shafi);
  });

  test('supports all expanded regional calculation methods and KEMENAG ihtiyat offsets', () => {
    for (const method of SUPPORTED_METHOD_IDS) {
      const instants = calculatePrayerInstants(date, {
        ...DEFAULT_SETTINGS,
        latitude: -6.2088,
        longitude: 106.8456,
        method,
        madhab: 0,
      });
      expect(instants.isha.getTime()).toBeGreaterThan(instants.fajr.getTime());
    }
    const jakim = calculatePrayerInstants(date, {
      ...DEFAULT_SETTINGS,
      latitude: -6.2088,
      longitude: 106.8456,
      method: 17,
      madhab: 0,
    });
    const kemenag = calculatePrayerInstants(date, {
      ...DEFAULT_SETTINGS,
      latitude: -6.2088,
      longitude: 106.8456,
      method: 20,
      madhab: 0,
    });
    expect(kemenag.fajr.getTime() - jakim.fajr.getTime()).toBe(2 * 60_000);
    expect(kemenag.isha.getTime() - jakim.isha.getTime()).toBe(2 * 60_000);
    expect(kemenag.sunrise.getTime() - jakim.sunrise.getTime()).toBe(-2 * 60_000);
  });

  test('applies per-prayer minute adjustments cleanly', () => {
    const base = calculatePrayerInstants(date, {
      ...DEFAULT_SETTINGS,
      method: 5,
      madhab: 0,
      latitude: 15.5007,
      longitude: 32.5599,
    });
    const adjusted = calculatePrayerInstants(date, {
      ...DEFAULT_SETTINGS,
      method: 5,
      madhab: 0,
      latitude: 15.5007,
      longitude: 32.5599,
      prayerAdjustments: { fajr: -2, sunrise: 1, dhuhr: 3, asr: 0, maghrib: 4, isha: -5 },
    });
    expect(adjusted.fajr.getTime() - base.fajr.getTime()).toBe(-2 * 60_000);
    expect(adjusted.sunrise.getTime() - base.sunrise.getTime()).toBe(60_000);
    expect(adjusted.dhuhr.getTime() - base.dhuhr.getTime()).toBe(3 * 60_000);
    expect(adjusted.asr.getTime()).toBe(base.asr.getTime());
    expect(adjusted.maghrib.getTime() - base.maghrib.getTime()).toBe(4 * 60_000);
    expect(adjusted.isha.getTime() - base.isha.getTime()).toBe(-5 * 60_000);
  });
});

describe('country-based prayer preset recommendations', () => {
  test.each([
    [{ countryCode: 'SD' }, { method: 5, madhab: 0, regionCode: 'SD' }],
    [{ timeZone: 'Africa/Khartoum' }, { method: 5, madhab: 0, regionCode: 'SD' }],
    [{ country: 'السودان' }, { method: 5, madhab: 0, regionCode: 'SD' }],
    [{ countryCode: 'ID' }, { method: 20, madhab: 0, regionCode: 'ID' }],
    [{ timeZone: 'Asia/Jakarta' }, { method: 20, madhab: 0, regionCode: 'ID' }],
    [{ countryCode: 'MY' }, { method: 17, madhab: 0, regionCode: 'MY' }],
    [{ countryCode: 'SA' }, { method: 4, madhab: 0, regionCode: 'SA' }],
    [{ countryCode: 'BD' }, { method: 1, madhab: 1, regionCode: 'BD' }],
    [{ countryCode: 'PK' }, { method: 1, madhab: 1, regionCode: 'PK' }],
    [{ countryCode: 'TR' }, { method: 13, madhab: 1, regionCode: 'TR' }],
    [{ countryCode: 'US' }, { method: 2, madhab: 0, regionCode: 'US' }],
    [{ countryCode: 'GB' }, { method: 12, madhab: 0, regionCode: 'GB' }],
    [{ timeZone: 'Antarctica/Troll' }, { method: 3, madhab: 0, regionCode: null }],
  ])('recommends expected method and madhab for %j', (input, expected) => {
    expect(recommendPrayerPreset(input)).toEqual(expected);
  });
});
