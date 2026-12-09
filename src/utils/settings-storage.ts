import { z } from 'zod';
import { DEFAULT_CONTAINER_ORDER, DEFAULT_IQAMA_SETTINGS, DEFAULT_PRAYER_ADJUSTMENTS, DEFAULT_SETTINGS } from '../constants/default-settings';
import type { IqamaRule, IqamaSettings, PrayerAdjustments, UserSettings } from '../types';
import { IQAMA_LEGACY_KEY, IQAMA_MAX_GAP_MINUTES, IQAMA_MIN_GAP_MINUTES, IQAMA_PRAYER_IDS, extractLegacyJamaahTimes } from './iqama-utils';
import { COUNTER_KEYS, INITIAL_COUNTS } from '../features/qaza-tracker/constants';
import type { QazaCounts } from '../features/qaza-tracker/types';

export interface HomeSection { id: string; name: string; visible: boolean; order: number }
export interface AppSettings extends UserSettings { onboardingComplete: boolean; homeSections?: HomeSection[] }
export const defaultAppSettings: AppSettings = {
  ...DEFAULT_SETTINGS,
  onboardingComplete: false,
  homeSections: [
    { id: 'dateTime', name: 'Date & Time Header', visible: true, order: 0 },
    { id: 'currentSalat', name: 'Current Salat', visible: true, order: 1 },
    { id: 'nextSalat', name: 'Next Salat', visible: true, order: 2 },
    { id: 'salatTimes', name: 'Salat Times', visible: true, order: 3 },
    { id: 'prohibitedTimes', name: 'Prohibited Times', visible: true, order: 4 },
    { id: 'saumTimes', name: 'Saum Times', visible: true, order: 5 },
  ],
};

const record = (value: unknown): Record<string, unknown> =>
  value !== null && typeof value === 'object' && !Array.isArray(value) ? value as Record<string, unknown> : {};
const finiteInteger = z.number().finite().int().safe();
function adjustmentSchema(millisecondsPerUnit: number) {
  const exactUnit = BigInt(millisecondsPerUnit);
  return finiteInteger.refine((value) => {
    if (!Number.isSafeInteger(value)) return false;
    const delta = value * millisecondsPerUnit;
    // A large exact duration can cancel a distant reference date. Do not cap
    // it by a guessed Date headroom or by safe millisecond magnitude alone.
    return Number.isSafeInteger(delta) ||
      BigInt(delta) === BigInt(value) * exactUnit;
  }, { message: 'Adjustment loses precision when converted to milliseconds' });
}
const fastingAdjustmentSchema = adjustmentSchema(60_000);
const hijriAdjustmentSchema = adjustmentSchema(86_400_000);
const prayerAdjustmentItemSchema = finiteInteger.min(-60).max(60);
const methodSchema = z.union(
  [1, 2, 3, 4, 5, 7, 8, 9, 10, 11, 12, 13, 14, 15, 17, 18, 19, 20, 21, 23, 24].map((id) => z.literal(id)) as [z.ZodLiteral<number>, z.ZodLiteral<number>, ...z.ZodLiteral<number>[]],
);
const countryCodeSchema = z.string().regex(/^[A-Za-z]{0,2}$/).transform((value) => value.toUpperCase());
const clockSchema = z.string().regex(/^([01]\d|2[0-3]):[0-5]\d$/);
const iqamaGapSchema = finiteInteger.min(IQAMA_MIN_GAP_MINUTES).max(IQAMA_MAX_GAP_MINUTES);
const textSchema = z.string().max(256);

function parseIqamaRule(raw: unknown): IqamaRule | null {
  const obj = record(raw);
  if (obj.mode === 'off') return { mode: 'off' };
  if (obj.mode === 'gap') {
    const minutes = iqamaGapSchema.safeParse(obj.minutes);
    return minutes.success ? { mode: 'gap', minutes: minutes.data } : null;
  }
  if (obj.mode === 'fixed') {
    const clock = clockSchema.safeParse(obj.clock);
    return clock.success ? { mode: 'fixed', clock: clock.data } : null;
  }
  return null;
}
function validOr<T>(schema: z.ZodType<T>, value: unknown, fallback: T): T {
  const parsed = schema.safeParse(value);
  return parsed.success ? parsed.data : fallback;
}

export function normalizeAppSettings(value: unknown, legacyOnboardingComplete = false): AppSettings {
  const source = record(value);
  const onboardingComplete = validOr(z.boolean(), source.onboardingComplete, false) || legacyOnboardingComplete;
  const savedJamaah = record(source.jamaahTimes);
  const savedIqama = record(source.iqama);
  const savedIqamaRules = record(savedIqama.rules);
  const hasExplicitIqama = source.iqama !== undefined && source.iqama !== null && typeof source.iqama === 'object' && !Array.isArray(source.iqama);
  const rules: IqamaSettings['rules'] = { ...DEFAULT_IQAMA_SETTINGS.rules };
  if (hasExplicitIqama) {
    for (const id of IQAMA_PRAYER_IDS) {
      const parsedRule = parseIqamaRule(savedIqamaRules[id]);
      if (parsedRule) rules[id] = parsedRule;
    }
  }
  const skipFridayDhuhr = validOr(z.boolean(), savedIqama.skipFridayDhuhr, DEFAULT_IQAMA_SETTINGS.skipFridayDhuhr);
  const normalizedIqama: IqamaSettings = { rules, skipFridayDhuhr };
  const hasActiveIqama = IQAMA_PRAYER_IDS.some((id) => rules[id].mode !== 'off') || !skipFridayDhuhr;
  let jamaah: UserSettings['jamaahTimes'];
  if (hasExplicitIqama) {
    jamaah = extractLegacyJamaahTimes(normalizedIqama);
  } else {
    jamaah = {};
    for (const id of IQAMA_PRAYER_IDS) {
      const key = IQAMA_LEGACY_KEY[id];
      const parsed = clockSchema.safeParse(savedJamaah[key]);
      if (parsed.success) jamaah[key] = parsed.data;
    }
  }
  const savedAdj = record(source.prayerAdjustments);
  const prayerAdjustments: PrayerAdjustments = {
    fajr: validOr(prayerAdjustmentItemSchema, savedAdj.fajr, DEFAULT_PRAYER_ADJUSTMENTS.fajr),
    sunrise: validOr(prayerAdjustmentItemSchema, savedAdj.sunrise, DEFAULT_PRAYER_ADJUSTMENTS.sunrise),
    dhuhr: validOr(prayerAdjustmentItemSchema, savedAdj.dhuhr, DEFAULT_PRAYER_ADJUSTMENTS.dhuhr),
    asr: validOr(prayerAdjustmentItemSchema, savedAdj.asr, DEFAULT_PRAYER_ADJUSTMENTS.asr),
    maghrib: validOr(prayerAdjustmentItemSchema, savedAdj.maghrib, DEFAULT_PRAYER_ADJUSTMENTS.maghrib),
    isha: validOr(prayerAdjustmentItemSchema, savedAdj.isha, DEFAULT_PRAYER_ADJUSTMENTS.isha),
  };
  const sections = Array.isArray(source.homeSections) ? source.homeSections.map(record) : [];
  const homeSections = defaultAppSettings.homeSections!.map((fallback) => {
    const saved = sections.find((section) => section.id === fallback.id) ?? {};
    return {
      id: fallback.id,
      name: validOr(textSchema, saved.name, fallback.name),
      visible: validOr(z.boolean(), saved.visible, fallback.visible),
      order: validOr(finiteInteger.min(0).max(100), saved.order, fallback.order),
    };
  });
  return {
    method: validOr(methodSchema, source.method, DEFAULT_SETTINGS.method),
    madhab: source.madhab === null && !onboardingComplete ? null
      : validOr(z.union([z.literal(0), z.literal(1)]), source.madhab === 2 ? 0 : source.madhab, DEFAULT_SETTINGS.madhab),
    autoMethod: validOr(z.boolean(), source.autoMethod, DEFAULT_SETTINGS.autoMethod),
    jamaahTimes: jamaah,
    ...(hasExplicitIqama && hasActiveIqama ? { iqama: normalizedIqama } : {}),
    prayerAdjustments,
    suhoorAdjustment: validOr(fastingAdjustmentSchema, source.suhoorAdjustment ?? source.sehriAdjustment, DEFAULT_SETTINGS.suhoorAdjustment),
    iftarAdjustment: validOr(fastingAdjustmentSchema, source.iftarAdjustment, DEFAULT_SETTINGS.iftarAdjustment),
    hijriAdjustment: validOr(hijriAdjustmentSchema, source.hijriAdjustment, DEFAULT_SETTINGS.hijriAdjustment),
    hijriDateChangeAtMaghrib: validOr(z.boolean(), source.hijriDateChangeAtMaghrib, DEFAULT_SETTINGS.hijriDateChangeAtMaghrib),
    // Only a genuinely absent value gets initial coordinates. In a saved
    // object, missing/damaged coordinates require repair, not another city.
    latitude: validOr(z.number().finite().min(-90).max(90), source.latitude, value === undefined ? DEFAULT_SETTINGS.latitude! : null),
    longitude: validOr(z.number().finite().min(-180).max(180), source.longitude, value === undefined ? DEFAULT_SETTINGS.longitude! : null),
    city: validOr(textSchema, source.city, DEFAULT_SETTINGS.city!),
    country: validOr(textSchema, source.country, DEFAULT_SETTINGS.country!),
    countryCode: validOr(countryCodeSchema, source.countryCode, DEFAULT_SETTINGS.countryCode ?? ''),
    manualLocation: validOr(z.boolean(), source.manualLocation, DEFAULT_SETTINGS.manualLocation),
    timeFormat: validOr(z.enum(['system', '12h', '24h']), source.timeFormat, DEFAULT_SETTINGS.timeFormat),
    // A malformed value resets only this preference; all valid siblings survive.
    widgetLargeText: validOr(z.boolean(), source.widgetLargeText, DEFAULT_SETTINGS.widgetLargeText),
    onboardingComplete,
    homeSections,
  };
}

export function normalizeQazaCounts(value: unknown): QazaCounts {
  const source = record(value);
  const counts = { ...INITIAL_COUNTS };
  for (const key of COUNTER_KEYS) counts[key] = validOr(finiteInteger.min(0), source[key], 0);
  return counts;
}
export function normalizeContainerOrder(value: unknown): string[] {
  const order = Array.isArray(value) ? value.filter((id): id is string => typeof id === 'string' && DEFAULT_CONTAINER_ORDER.includes(id)) : [];
  return [...new Set([...order, ...DEFAULT_CONTAINER_ORDER])];
}
export function normalizeVisibility(value: unknown): Record<string, boolean> {
  const source = record(value);
  return Object.fromEntries(DEFAULT_CONTAINER_ORDER.map((id) => [id, validOr(z.boolean(), source[id], true)]));
}

export function normalizeStorageValue<T>(key: string, value: unknown, fallback: T, legacyOnboardingComplete = false): T {
  switch (key) {
    case 'muajjin-settings': return normalizeAppSettings(value, legacyOnboardingComplete) as T;
    case 'muajjin-qaza-tracker': return normalizeQazaCounts(value) as T;
    case 'muajjin-container-order': return normalizeContainerOrder(value) as T;
    case 'muajjin-visible-containers': return normalizeVisibility(value) as T;
    default:
      // The remaining hook consumer persists a nullable release-version string.
      return (value === null || typeof value === 'string') && (fallback === null || typeof fallback === 'string') ? value as T : fallback;
  }
}
