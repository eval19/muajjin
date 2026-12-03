import {
  CALCULATION_METHOD_KEYS,
  getCalculationMethodParameters,
} from '@/services/prayer-times-local';

export interface PrayerMethodMetadata {
  slug: string;
  parameterBadge: string;
  originText: string;
  fajrAngle: number;
  ishaAngle: number;
  ishaInterval: number;
  isSeasonal: boolean;
}

type TranslatorFn = (key: string, params?: Record<string, string | number>) => string;

const DEFAULT_METHOD_SLUG = 'muslimWorldLeague';

function formatDegrees(value: number): string {
  const rounded = Math.round(value * 10) / 10;
  return `${Number.isInteger(rounded) ? rounded.toFixed(0) : rounded.toFixed(1)}°`;
}

function methodSlugForId(methodId: number): string {
  const key = CALCULATION_METHOD_KEYS[methodId];
  if (!key) return DEFAULT_METHOD_SLUG;
  const parts = key.split('.');
  return parts[1] || DEFAULT_METHOD_SLUG;
}

/**
 * Builds localized badge and institutional origin metadata for a calculation method ID.
 */
export function getPrayerMethodMetadata(
  methodId: number,
  t: TranslatorFn,
): PrayerMethodMetadata {
  const slug = methodSlugForId(methodId);
  const params = getCalculationMethodParameters(methodId);
  const fajrAngle = params?.fajrAngle ?? 18;
  const ishaAngle = params?.ishaAngle ?? 17;
  const ishaInterval = params?.ishaInterval ?? 0;
  const isSeasonal = params?.isSeasonal ?? false;

  const fajr = formatDegrees(fajrAngle);
  let parameterBadge: string;
  if (isSeasonal) {
    parameterBadge = t('onboarding.methodBadgeSeasonal', { fajr });
  } else if (ishaInterval > 0) {
    parameterBadge = t('onboarding.methodBadgeInterval', {
      fajr,
      minutes: ishaInterval,
    });
  } else {
    parameterBadge = t('onboarding.methodBadgeAngles', {
      fajr,
      isha: formatDegrees(ishaAngle),
    });
  }

  return {
    slug,
    parameterBadge,
    originText: t(`onboarding.methodOrigins.${slug}`),
    fajrAngle,
    ishaAngle,
    ishaInterval,
    isSeasonal,
  };
}
