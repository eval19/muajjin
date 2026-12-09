import { CalculationMethodSelect } from '@/components/calculation-method-select';
import { MadhabSelector } from '@/components/madhab-selector';
import { IqamaSettingsSection } from '@/components/settings/iqama-settings-section';
import { NumberAdjustmentControl } from '@/components/settings/number-adjustment-control';
import { SettingsPageLayout } from '@/components/settings/settings-page-layout';
import { SettingsSaveButton } from '@/components/settings/settings-save-button';
import { SettingsSection } from '@/components/settings/settings-section';
import { Button } from '@/components/ui/button';
import { Label } from '@/components/ui/label';
import { Switch } from '@/components/ui/switch';
import { DEFAULT_PRAYER_ADJUSTMENTS } from '@/constants/default-settings';
import { useApp } from '@/contexts/app-context';
import { useTranslation } from '@/contexts/translation-context';
import { calculatePrayerInstants } from '@/services/prayer-times-local';
import type { IqamaPrayerId, IqamaSettings, PrayerAdjustments, UserSettings } from '@/types';
import { effectiveIqamaSettings, extractLegacyJamaahTimes } from '@/utils/iqama-utils';
import { recommendPrayerPreset } from '@/utils/prayer-preset-recommender';
import { addLocalDays } from '@/utils/time-utils';
import { useEffect, useMemo, useState } from 'react';
import type { FC } from 'react';
import { useNavigate } from 'react-router-dom';

const ADJUSTMENT_KEYS: readonly (keyof PrayerAdjustments)[] = [
  'fajr',
  'sunrise',
  'dhuhr',
  'asr',
  'maghrib',
  'isha',
];

const PrayerTimesSettings: FC = () => {
  const navigate = useNavigate();
  const { t, getSalatName } = useTranslation();
  const { settings, updateSettings } = useApp();
  const {
    method,
    madhab,
    autoMethod,
    jamaahTimes,
    iqama,
    prayerAdjustments,
    country,
    countryCode,
    timeFormat,
  } = settings;
  const resolvedInitialIqama = useMemo(
    () => effectiveIqamaSettings({ iqama, jamaahTimes }),
    [iqama, jamaahTimes],
  );
  const [localSettings, setLocalSettings] = useState<
    Pick<UserSettings, 'method' | 'madhab' | 'autoMethod' | 'prayerAdjustments'> & {
      iqama: IqamaSettings;
    }
  >({
    method,
    madhab,
    autoMethod,
    iqama: resolvedInitialIqama,
    prayerAdjustments: { ...prayerAdjustments },
  });
  const [saveError, setSaveError] = useState<string | null>(null);

  useEffect(() => {
    setLocalSettings({
      method,
      madhab,
      autoMethod,
      iqama: resolvedInitialIqama,
      prayerAdjustments: { ...prayerAdjustments },
    });
    setSaveError(null);
  }, [method, madhab, autoMethod, resolvedInitialIqama, prayerAdjustments]);

  const previewWindows = useMemo(() => {
    try {
      const merged: UserSettings = {
        ...settings,
        method: localSettings.method,
        madhab: localSettings.madhab,
        prayerAdjustments: localSettings.prayerAdjustments,
      };
      const today = new Date();
      today.setHours(0, 0, 0, 0);
      const todayInstants = calculatePrayerInstants(today, merged);
      const tomorrowInstants = calculatePrayerInstants(addLocalDays(today, 1), merged);
      const map: Record<IqamaPrayerId, { start: Date; boundary: Date }> = {
        fajr: { start: todayInstants.fajr, boundary: todayInstants.sunrise },
        dhuhr: { start: todayInstants.dhuhr, boundary: todayInstants.asr },
        asr: { start: todayInstants.asr, boundary: todayInstants.maghrib },
        maghrib: { start: todayInstants.maghrib, boundary: todayInstants.isha },
        isha: { start: todayInstants.isha, boundary: tomorrowInstants.fajr },
      };
      return map;
    } catch {
      return undefined;
    }
  }, [localSettings.madhab, localSettings.method, localSettings.prayerAdjustments, settings]);

  const handleSave = () => {
    const nextPayload = {
      ...localSettings,
      jamaahTimes: extractLegacyJamaahTimes(localSettings.iqama),
    };
    try {
      calculatePrayerInstants(new Date(), { ...settings, ...nextPayload });
      setSaveError(null);
    } catch {
      setSaveError(t('errors.prayerCalculationUnavailable'));
      return;
    }
    if (updateSettings(nextPayload)) navigate(-1);
  };

  const handleAutoMethodToggle = (enabled: boolean) => {
    setSaveError(null);
    if (enabled) {
      const preset = recommendPrayerPreset({ countryCode, country });
      setLocalSettings((prev) => ({
        ...prev,
        autoMethod: true,
        method: preset.method,
      }));
    } else {
      setLocalSettings((prev) => ({ ...prev, autoMethod: false }));
    }
  };

  const handleIqamaChange = (nextIqama: IqamaSettings) => {
    setLocalSettings((prev) => ({
      ...prev,
      iqama: nextIqama,
    }));
  };

  const handlePrayerAdjustmentChange = (key: keyof PrayerAdjustments, value: number) => {
    setSaveError(null);
    const clamped = Math.max(-60, Math.min(60, Math.trunc(value)));
    setLocalSettings((prev) => ({
      ...prev,
      prayerAdjustments: {
        ...prev.prayerAdjustments,
        [key]: clamped,
      },
    }));
  };

  const hasNonZeroAdjustments = ADJUSTMENT_KEYS.some(
    (key) => localSettings.prayerAdjustments[key] !== 0,
  );

  const labelForAdjustment = (key: keyof PrayerAdjustments) =>
    key === 'sunrise' ? t('salats.shuruq') : getSalatName(key);

  return (
    <SettingsPageLayout
      title={t('settings.salatTimesSettings')}
      contentClassName="max-w-md mx-auto px-5 py-6 space-y-6">
      {/* Calculation Method */}
      <SettingsSection
        title={t('settings.calculationMethod')}
        description={t('settings.calculationMethodDesc')}>
        <div className="mb-3 flex items-center justify-between gap-3 rounded-lg border border-border bg-muted/30 px-3 py-2.5">
          <div className="min-w-0">
            <p className="text-sm font-medium">{t('settings.autoCalculationMethod')}</p>
            <p className="text-xs text-muted-foreground">
              {t('settings.autoCalculationMethodDesc')}
            </p>
          </div>
          <Switch
            aria-label={t('settings.autoCalculationMethod')}
            checked={localSettings.autoMethod}
            onCheckedChange={handleAutoMethodToggle}
            className="shrink-0"
          />
        </div>
        <CalculationMethodSelect
          value={localSettings.method}
          onChange={(value) => {
            setSaveError(null);
            setLocalSettings((prev) => ({ ...prev, method: value, autoMethod: false }));
          }}
          triggerClassName="bg-card"
        />
      </SettingsSection>

      {/* Madhab */}
      <SettingsSection
        title={t('settings.madhab')}
        description={t('settings.madhabDesc')}>
        <MadhabSelector
          value={localSettings.madhab}
          onChange={(value) => {
            setSaveError(null);
            setLocalSettings((prev) => ({ ...prev, madhab: value }));
          }}
        />
      </SettingsSection>

      {/* Per-Prayer Minute Adjustments */}
      <SettingsSection
        title={t('settings.prayerAdjustments')}
        description={t('settings.prayerAdjustmentsDesc')}>
        <div className="space-y-3">
          {ADJUSTMENT_KEYS.map((key) => {
            const label = labelForAdjustment(key);
            return (
              <div key={key} className="space-y-1">
                <Label htmlFor={`prayer-adj-${key}`} className="text-sm font-medium">
                  {label}
                </Label>
                <NumberAdjustmentControl
                  id={`prayer-adj-${key}`}
                  label={label}
                  value={localSettings.prayerAdjustments[key]}
                  min={-60}
                  max={60}
                  onChange={(value) => handlePrayerAdjustmentChange(key, value)}
                />
              </div>
            );
          })}
          {hasNonZeroAdjustments && (
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="w-full"
              onClick={() => {
                setSaveError(null);
                setLocalSettings((prev) => ({
                  ...prev,
                  prayerAdjustments: { ...DEFAULT_PRAYER_ADJUSTMENTS },
                }));
              }}>
              {t('settings.resetAdjustments')}
            </Button>
          )}
        </div>
      </SettingsSection>

      {/* Mosque Iqama */}
      <SettingsSection
        title={t('settings.jamaahTimes')}
        description={t('settings.jamaahTimesDesc')}>
        <IqamaSettingsSection
          value={localSettings.iqama}
          onChange={handleIqamaChange}
          countryCode={countryCode}
          timeFormat={timeFormat}
          previewWindows={previewWindows}
        />
      </SettingsSection>

      {saveError && (
        <p className="rounded-lg border border-destructive/30 bg-destructive/10 p-3 text-sm text-destructive">
          {saveError}
        </p>
      )}

      <SettingsSaveButton onClick={handleSave} />
    </SettingsPageLayout>
  );
};

export default PrayerTimesSettings;
