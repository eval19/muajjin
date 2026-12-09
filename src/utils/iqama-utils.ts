import type { IqamaPrayerId, IqamaRule, IqamaSettings, UserSettings } from '@/types';

const MINUTE = 60_000;
const CLOCK_PATTERN = /^([01]\d|2[0-3]):([0-5]\d)$/;

export const IQAMA_PRAYER_IDS: readonly IqamaPrayerId[] = [
  'fajr',
  'dhuhr',
  'asr',
  'maghrib',
  'isha',
];

export const IQAMA_LEGACY_KEY: Record<IqamaPrayerId, keyof UserSettings['jamaahTimes']> = {
  fajr: 'Fajr',
  dhuhr: 'Dhuhr',
  asr: 'Asr',
  maghrib: 'Maghrib',
  isha: 'Isha',
};

export const IQAMA_MIN_GAP_MINUTES = 1;
export const IQAMA_MAX_GAP_MINUTES = 90;

export interface CountryIqamaPreset {
  countryCode: string;
  labelKey: string;
  gaps: Record<IqamaPrayerId, number>;
}

/**
 * Official standing ministry-wide Adhan-to-Iqama wait intervals, gated strictly
 * by ISO country code so presets never appear in countries without one.
 */
export const COUNTRY_IQAMA_PRESETS: Record<string, CountryIqamaPreset> = {
  SA: {
    countryCode: 'SA',
    labelKey: 'settings.iqamaPresetSaudi',
    gaps: {
      fajr: 25,
      dhuhr: 20,
      asr: 20,
      maghrib: 10,
      isha: 20,
    },
  },
};

export function createDefaultIqamaSettings(): IqamaSettings {
  return {
    rules: {
      fajr: { mode: 'off' },
      dhuhr: { mode: 'off' },
      asr: { mode: 'off' },
      maghrib: { mode: 'off' },
      isha: { mode: 'off' },
    },
    skipFridayDhuhr: true,
  };
}

export function getCountryIqamaPreset(countryCode?: string): CountryIqamaPreset | null {
  if (!countryCode) return null;
  const code = countryCode.trim().toUpperCase();
  return COUNTRY_IQAMA_PRESETS[code] ?? null;
}

export function buildPresetIqamaSettings(
  preset: CountryIqamaPreset,
  skipFridayDhuhr = true,
): IqamaSettings {
  return {
    rules: {
      fajr: { mode: 'gap', minutes: preset.gaps.fajr },
      dhuhr: { mode: 'gap', minutes: preset.gaps.dhuhr },
      asr: { mode: 'gap', minutes: preset.gaps.asr },
      maghrib: { mode: 'gap', minutes: preset.gaps.maghrib },
      isha: { mode: 'gap', minutes: preset.gaps.isha },
    },
    skipFridayDhuhr,
  };
}

export function hasAnyIqamaRule(iqama?: IqamaSettings | null): boolean {
  if (!iqama) return false;
  return IQAMA_PRAYER_IDS.some((id) => iqama.rules[id]?.mode !== 'off');
}

export function extractLegacyJamaahTimes(
  iqama: IqamaSettings,
): UserSettings['jamaahTimes'] {
  const legacy: UserSettings['jamaahTimes'] = {};
  for (const id of IQAMA_PRAYER_IDS) {
    const rule = iqama.rules[id];
    if (rule?.mode === 'fixed' && CLOCK_PATTERN.test(rule.clock)) {
      legacy[IQAMA_LEGACY_KEY[id]] = rule.clock;
    }
  }
  return legacy;
}

export function effectiveIqamaSettings(settings: Pick<UserSettings, 'iqama' | 'jamaahTimes'>): IqamaSettings {
  const base = settings.iqama
    ? {
        rules: { ...settings.iqama.rules },
        skipFridayDhuhr: settings.iqama.skipFridayDhuhr,
      }
    : createDefaultIqamaSettings();

  for (const id of IQAMA_PRAYER_IDS) {
    if (base.rules[id]?.mode === 'off') {
      const legacyClock = settings.jamaahTimes?.[IQAMA_LEGACY_KEY[id]];
      if (typeof legacyClock === 'string' && CLOCK_PATTERN.test(legacyClock)) {
        base.rules[id] = { mode: 'fixed', clock: legacyClock };
      }
    }
  }
  return base;
}

export interface ResolvedIqama {
  clock: string;
  timestamp: number;
}

function formatClock24(date: Date): string {
  return `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`;
}

function resolveFixedClockTimestamp(
  clock: string,
  start: Date,
  boundary: Date,
  id: IqamaPrayerId,
): number | undefined {
  const match = CLOCK_PATTERN.exec(clock);
  if (!match) return undefined;
  const result = new Date(start);
  result.setHours(Number(match[1]), Number(match[2]), 0, 0);
  const crossesMidnight = id === 'isha' || boundary.getDate() !== start.getDate();
  if (crossesMidnight && result.getTime() < start.getTime()) {
    result.setDate(result.getDate() + 1);
  }
  return result.getTime();
}

/**
 * Single choke point resolving a prayer's Iqama rule to a dated instant inside
 * (start, boundary). Ignores rules that fall outside the prayer window or
 * Friday Dhuhr when skipFridayDhuhr is enabled.
 */
export function resolveIqamaForPrayer(
  id: IqamaPrayerId,
  start: Date,
  boundary: Date,
  rule: IqamaRule | undefined,
  skipFridayDhuhr: boolean,
): ResolvedIqama | undefined {
  if (!rule || rule.mode === 'off') return undefined;
  if (skipFridayDhuhr && id === 'dhuhr' && start.getDay() === 5) return undefined;

  const startMs = start.getTime();
  const boundaryMs = boundary.getTime();
  if (!Number.isFinite(startMs) || !Number.isFinite(boundaryMs) || boundaryMs <= startMs) {
    return undefined;
  }

  let timestamp: number | undefined;
  let clock: string | undefined;

  if (rule.mode === 'gap') {
    if (
      !Number.isSafeInteger(rule.minutes) ||
      rule.minutes < IQAMA_MIN_GAP_MINUTES ||
      rule.minutes > IQAMA_MAX_GAP_MINUTES
    ) {
      return undefined;
    }
    timestamp = startMs + rule.minutes * MINUTE;
    clock = formatClock24(new Date(timestamp));
  } else if (rule.mode === 'fixed') {
    timestamp = resolveFixedClockTimestamp(rule.clock, start, boundary, id);
    clock = rule.clock;
  }

  if (timestamp === undefined || !clock) return undefined;
  if (timestamp <= startMs || timestamp >= boundaryMs) return undefined;

  return { clock, timestamp };
}
