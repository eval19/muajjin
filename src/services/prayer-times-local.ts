import {
  PrayerTimes,
  Coordinates,
  CalculationMethod,
  Madhab as AdhanMadhab,
} from 'adhan';
import type CalculationParameters from 'adhan/lib/esm/CalculationParameters';
import type { PrayerAdjustments, UserSettings } from '@/types';

export interface LocalPrayerTimes {
  Fajr: string;
  Shuruq: string;
  Dhuhr: string;
  Asr: string;
  Ghurub: string;
  Maghrib: string;
  Isha: string;
}

export interface PrayerInstants {
  fajr: Date;
  sunrise: Date;
  dhuhr: Date;
  asr: Date;
  maghrib: Date;
  isha: Date;
}

export const SUPPORTED_METHOD_IDS = [
  1, 2, 3, 4, 5, 7, 8, 9, 10, 11, 12, 13, 14, 15, 17, 18, 19, 20, 21, 23, 24,
] as const;

function customAngleMethod(
  fajrAngle: number,
  ishaAngle: number,
  methodAdjustments: Partial<PrayerAdjustments> = { dhuhr: 1 },
): CalculationParameters {
  const params = CalculationMethod.Other();
  params.fajrAngle = fajrAngle;
  params.ishaAngle = ishaAngle;
  params.methodAdjustments = { ...params.methodAdjustments, ...methodAdjustments };
  return params;
}

const METHOD_FACTORIES: Record<number, () => CalculationParameters> = {
  1: CalculationMethod.Karachi,
  2: CalculationMethod.NorthAmerica,
  3: CalculationMethod.MuslimWorldLeague,
  4: CalculationMethod.UmmAlQura,
  5: CalculationMethod.Egyptian,
  7: CalculationMethod.Tehran,
  8: CalculationMethod.Dubai,
  9: CalculationMethod.Kuwait,
  10: CalculationMethod.Qatar,
  11: CalculationMethod.Singapore,
  12: CalculationMethod.MoonsightingCommittee,
  13: CalculationMethod.Turkey,
  14: () => customAngleMethod(16, 15),
  15: CalculationMethod.MoonsightingCommittee,
  17: () => customAngleMethod(20, 18),
  18: () => customAngleMethod(18, 18),
  19: () => customAngleMethod(18, 17),
  20: () =>
    customAngleMethod(20, 18, {
      fajr: 2,
      sunrise: -2,
      dhuhr: 2,
      asr: 2,
      maghrib: 2,
      isha: 2,
    }),
  21: () => customAngleMethod(19, 17, { dhuhr: 5, maghrib: 5 }),
  23: () => customAngleMethod(18, 18, { dhuhr: 1, maghrib: 5 }),
  24: () => customAngleMethod(12, 12),
};

const ADJUSTMENT_KEYS: readonly (keyof PrayerAdjustments)[] = [
  'fajr',
  'sunrise',
  'dhuhr',
  'asr',
  'maghrib',
  'isha',
];

export interface CalculationMethodParametersInfo {
  fajrAngle: number;
  ishaAngle: number;
  ishaInterval: number;
  maghribAngle: number;
  isSeasonal: boolean;
}

/**
 * Exposes astronomical twilight angles and fixed intervals for a supported
 * calculation method without altering prayer calculation state.
 */
export function getCalculationMethodParameters(
  methodId: number,
): CalculationMethodParametersInfo | null {
  const factory = METHOD_FACTORIES[methodId];
  if (!factory) return null;
  const params = factory();
  return {
    fajrAngle: params.fajrAngle,
    ishaAngle: params.ishaAngle,
    ishaInterval: params.ishaInterval ?? 0,
    maghribAngle: params.maghribAngle ?? 0,
    isSeasonal: methodId === 12 || methodId === 15,
  };
}

/**
 * The supplied date selects a local Gregorian calendar day. Adhan returns
 * actual instants; display uses the device timezone, not a location timezone.
 * Only absent coordinates use the initial Makkah default.
 */
export function calculatePrayerInstants(
  date: Date,
  settings: UserSettings,
): PrayerInstants {
  if (!Number.isFinite(date.getTime())) {
    throw new RangeError('Invalid prayer calculation date');
  }
  const latitude = settings.latitude === undefined ? 21.3891 : settings.latitude;
  const longitude = settings.longitude === undefined ? 39.8579 : settings.longitude;
  if (
    typeof latitude !== 'number' || !Number.isFinite(latitude) || Math.abs(latitude) > 90 ||
    typeof longitude !== 'number' || !Number.isFinite(longitude) || Math.abs(longitude) > 180
  ) {
    throw new RangeError('Invalid prayer calculation coordinates');
  }
  const factory = METHOD_FACTORIES[settings.method];
  if (!factory) throw new RangeError('Unsupported prayer calculation method');
  if (settings.madhab !== 0 && settings.madhab !== 1) {
    throw new RangeError('Unsupported prayer calculation madhab');
  }
  const parameters = factory();
  parameters.madhab = settings.madhab === 1 ? AdhanMadhab.Hanafi : AdhanMadhab.Shafi;
  if (settings.prayerAdjustments) {
    for (const key of ADJUSTMENT_KEYS) {
      const offset = settings.prayerAdjustments[key];
      if (!Number.isInteger(offset) || offset < -60 || offset > 60) {
        throw new RangeError(`Invalid prayer adjustment for ${key}`);
      }
      parameters.adjustments[key] = offset;
    }
  }
  const times = new PrayerTimes(new Coordinates(latitude, longitude), date, parameters);
  const instants: PrayerInstants = {
    fajr: times.fajr,
    sunrise: times.sunrise,
    dhuhr: times.dhuhr,
    asr: times.asr,
    maghrib: times.maghrib,
    isha: times.isha,
  };
  let previous = -Infinity;
  for (const instant of Object.values(instants)) {
    const timestamp = instant.getTime();
    if (!Number.isFinite(timestamp) || timestamp <= previous) {
      throw new RangeError('Prayer times are unavailable for this date and location');
    }
    previous = timestamp;
  }
  return instants;
}

/**
 * Calculate salat times locally using adhan library (no API call needed)
 * @param date - The Gregorian date to calculate salat times for
 * @param settings - User settings including location and calculation method
 * @returns Salat times in 24-hour format ("HH:MM")
 */
export function calculatePrayerTimesLocally(
  date: Date,
  settings: UserSettings,
): LocalPrayerTimes {
  const instants = calculatePrayerInstants(date, settings);
  return {
    Fajr: formatPrayerClock(instants.fajr),
    Shuruq: formatPrayerClock(instants.sunrise),
    Dhuhr: formatPrayerClock(instants.dhuhr),
    Asr: formatPrayerClock(instants.asr),
    Ghurub: formatPrayerClock(instants.maghrib),
    Maghrib: formatPrayerClock(instants.maghrib),
    Isha: formatPrayerClock(instants.isha),
  };
}


/**
 * Format Date object to "HH:MM" string (24-hour format)
 */
export function formatPrayerClock(date: Date): string {
  if (!Number.isFinite(date.getTime())) throw new RangeError('Invalid prayer display instant');
  const hours = String(date.getHours()).padStart(2, '0');
  const minutes = String(date.getMinutes()).padStart(2, '0');
  return `${hours}:${minutes}`;
}

/**
 * Calculation methods supported by adhan library and national standards
 * Maps to the IDs used in the app (never colliding with existing IDs)
 */
export const CALCULATION_METHODS = [
  { id: 1, name: 'University of Islamic Sciences, Karachi' },
  { id: 2, name: 'Islamic Society of North America (ISNA)' },
  { id: 3, name: 'Muslim World League' },
  { id: 4, name: 'Umm al-Qura, Makkah' },
  { id: 5, name: 'Egyptian General Authority of Survey' },
  { id: 7, name: 'Institute of Geophysics, University of Tehran' },
  { id: 8, name: 'Dubai' },
  { id: 9, name: 'Kuwait' },
  { id: 10, name: 'Qatar' },
  { id: 11, name: 'Majlis Ugama Islam Singapura, Singapore' },
  { id: 12, name: 'Moonsighting Committee Worldwide' },
  { id: 13, name: 'Diyanet, Turkey' },
  { id: 14, name: 'Spiritual Administration of Muslims of Russia' },
  { id: 17, name: 'Malaysia (JAKIM)' },
  { id: 18, name: 'Ministry of Religious Affairs, Tunisia' },
  { id: 19, name: 'Ministry of Religious Affairs, Algeria' },
  { id: 20, name: 'Indonesia (KEMENAG)' },
  { id: 21, name: 'Morocco (Ministry of Habous)' },
  { id: 23, name: 'Jordan (Ministry of Awqaf)' },
  { id: 24, name: 'France (UOIF)' },
];

// Map calculation method IDs to translation keys
export const CALCULATION_METHOD_KEYS: Record<number, string> = {
  1: 'calculationMethods.karachi',
  2: 'calculationMethods.northAmerica',
  3: 'calculationMethods.muslimWorldLeague',
  4: 'calculationMethods.ummAlQura',
  5: 'calculationMethods.egyptian',
  7: 'calculationMethods.tehran',
  8: 'calculationMethods.dubai',
  9: 'calculationMethods.kuwait',
  10: 'calculationMethods.qatar',
  11: 'calculationMethods.singapore',
  12: 'calculationMethods.moonsightingCommittee',
  13: 'calculationMethods.turkey',
  14: 'calculationMethods.russia',
  15: 'calculationMethods.moonsightingCommittee',
  17: 'calculationMethods.jakim',
  18: 'calculationMethods.tunisia',
  19: 'calculationMethods.algeria',
  20: 'calculationMethods.kemenag',
  21: 'calculationMethods.morocco',
  23: 'calculationMethods.jordan',
  24: 'calculationMethods.france',
};

/**
 * Madhabs (schools of jurisprudence)
 */
export const MADHABS = [
  { id: 0, name: "Standard (Shafi'i, Maliki, Hanbali)" },
  { id: 1, name: 'Hanafi' },
];
