import { NumberAdjustmentControl } from '@/components/settings/number-adjustment-control';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Switch } from '@/components/ui/switch';
import { useTranslation } from '@/contexts/translation-context';
import { cn } from '@/lib/utils';
import { formatPrayerClock } from '@/services/prayer-times-local';
import type { IqamaPrayerId, IqamaRule, IqamaSettings, UserSettings } from '@/types';
import {
  IQAMA_MAX_GAP_MINUTES,
  IQAMA_MIN_GAP_MINUTES,
  IQAMA_PRAYER_IDS,
  buildPresetIqamaSettings,
  createDefaultIqamaSettings,
  getCountryIqamaPreset,
  hasAnyIqamaRule,
  resolveIqamaForPrayer,
} from '@/utils/iqama-utils';
import { formatTime } from '@/utils/time-utils';
import { ArrowRight, Check, ChevronDown, HelpCircle, Sparkles, X } from 'lucide-react';
import { useState } from 'react';
import type { FC } from 'react';

const DEFAULT_GAP_BY_PRAYER: Record<IqamaPrayerId, number> = {
  fajr: 20,
  dhuhr: 15,
  asr: 15,
  maghrib: 10,
  isha: 15,
};

interface PrayerPreviewWindow {
  start: Date;
  boundary: Date;
}

interface IqamaSettingsSectionProps {
  value: IqamaSettings;
  onChange: (next: IqamaSettings) => void;
  countryCode?: string;
  timeFormat: UserSettings['timeFormat'];
  previewWindows?: Partial<Record<IqamaPrayerId, PrayerPreviewWindow>>;
}

export const IqamaSettingsSection: FC<IqamaSettingsSectionProps> = ({
  value,
  onChange,
  countryCode,
  timeFormat,
  previewWindows,
}) => {
  const { t, getSalatName } = useTranslation();
  const [tipOpen, setTipOpen] = useState(false);

  const preset = getCountryIqamaPreset(countryCode);
  const anyActive = hasAnyIqamaRule(value);
  const isTodayFriday = new Date().getDay() === 5;
  const presetValuesSummary = preset
    ? `${IQAMA_PRAYER_IDS.map((id) => preset.gaps[id]).join(' · ')} ${t('settings.iqamaMinUnit')}`
    : '';
  const presetMatches = Boolean(
    preset &&
      IQAMA_PRAYER_IDS.every((id) => {
        const rule = value.rules[id];
        return rule.mode === 'gap' && rule.minutes === preset.gaps[id];
      }),
  );

  const setRule = (id: IqamaPrayerId, rule: IqamaRule) => {
    onChange({
      ...value,
      rules: {
        ...value.rules,
        [id]: rule,
      },
    });
  };

  const switchMode = (id: IqamaPrayerId, mode: IqamaRule['mode']) => {
    const current = value.rules[id];
    if (current.mode === mode) return;
    if (mode === 'off') {
      setRule(id, { mode: 'off' });
      return;
    }
    if (mode === 'gap') {
      setRule(id, { mode: 'gap', minutes: DEFAULT_GAP_BY_PRAYER[id] });
      return;
    }
    const win = previewWindows?.[id];
    const fallbackClock = win
      ? formatPrayerClock(
          new Date(win.start.getTime() + DEFAULT_GAP_BY_PRAYER[id] * 60_000),
        )
      : '12:30';
    setRule(id, { mode: 'fixed', clock: fallbackClock });
  };

  return (
    <div className="space-y-3">
      {/* Helpful Mosque-Gap Tip Toggle + Clear All */}
      <div className="flex flex-wrap items-center gap-2">
        <button
          type="button"
          aria-expanded={tipOpen}
          aria-controls="settings-iqama-tip"
          onClick={() => setTipOpen((prev) => !prev)}
          className="inline-flex min-h-11 items-center gap-1.5 rounded-full bg-primary/10 px-3.5 py-2 text-xs font-semibold text-[#0B6E5B] transition-colors hover:bg-primary/15 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring dark:text-[#86DEC2]">
          <HelpCircle aria-hidden="true" className="h-3.5 w-3.5 shrink-0" />
          <span>{t('settings.iqamaHowToFind')}</span>
          <ChevronDown
            aria-hidden="true"
            className={cn(
              'h-3 w-3 shrink-0 transition-transform duration-150',
              tipOpen && 'rotate-180',
            )}
          />
        </button>

        {anyActive && (
          <Button
            type="button"
            variant="ghost"
            size="sm"
            onClick={() =>
              onChange({
                ...createDefaultIqamaSettings(),
                skipFridayDhuhr: value.skipFridayDhuhr,
              })
            }
            className="ms-auto min-h-11 px-3 text-xs text-muted-foreground hover:text-foreground">
            {t('settings.iqamaClearAll')}
          </Button>
        )}
      </div>

      {tipOpen && (
        <div
          id="settings-iqama-tip"
          role="note"
          className="rounded-xl border border-border bg-muted/40 px-3.5 py-3 text-xs leading-relaxed text-muted-foreground">
          <div className="mb-1.5 flex items-center justify-between gap-2">
            <span className="font-semibold text-foreground">
              {t('settings.iqamaTipTitle')}
            </span>
            <button
              type="button"
              onClick={() => setTipOpen(false)}
              aria-label={t('common.close')}
              className="-me-1.5 inline-flex h-11 w-11 items-center justify-center rounded-full text-muted-foreground hover:bg-background/60 hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring">
              <X aria-hidden="true" className="h-4 w-4" />
            </button>
          </div>
          <p>{t('settings.iqamaTipBody')}</p>
        </div>
      )}

      {preset && (
        <button
          type="button"
          onClick={() =>
            onChange(buildPresetIqamaSettings(preset, value.skipFridayDhuhr))
          }
          className={cn(
            'flex min-h-12 w-full items-center justify-between gap-3 rounded-xl border px-3.5 py-2.5 text-start transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring',
            presetMatches
              ? 'border-[#0B6E5B]/50 bg-primary/15 dark:border-[#5FD3B5]/45'
              : 'border-primary/35 bg-primary/10 hover:bg-primary/15',
          )}>
          <div className="flex min-w-0 items-start gap-2.5">
            <Sparkles
              aria-hidden="true"
              className="mt-0.5 h-4 w-4 shrink-0 text-[#0B6E5B] dark:text-[#86DEC2]"
            />
            <div className="min-w-0">
              <p className="text-xs font-semibold text-[#0B6E5B] dark:text-[#86DEC2]">
                {t(preset.labelKey)}
              </p>
              <p className="mt-0.5 truncate text-xs font-medium tabular-nums text-muted-foreground">
                <bdi dir="ltr">{presetValuesSummary}</bdi>
              </p>
            </div>
          </div>
          {presetMatches && (
            <span className="inline-flex shrink-0 items-center gap-1 rounded-full bg-[#0B6E5B] px-2 py-0.5 text-[11px] font-semibold text-white dark:bg-[#1F4035] dark:text-[#86DEC2]">
              <Check aria-hidden="true" className="h-3 w-3" />
              <span>{t('settings.iqamaPresetApplied')}</span>
            </span>
          )}
        </button>
      )}

      {/* 2-line per-prayer cards */}
      <div className="space-y-2.5">
        {IQAMA_PRAYER_IDS.map((id) => {
          const rule = value.rules[id];
          const label = getSalatName(id);
          const win = previewWindows?.[id];
          const adhanClock = win ? formatPrayerClock(win.start) : null;
          const skippedForFriday =
            id === 'dhuhr' && isTodayFriday && value.skipFridayDhuhr && rule.mode !== 'off';
          const resolved = win
            ? resolveIqamaForPrayer(
                id,
                win.start,
                win.boundary,
                rule,
                isTodayFriday && value.skipFridayDhuhr,
              )
            : undefined;
          const outOfWindow = Boolean(
            win && rule.mode !== 'off' && !skippedForFriday && !resolved,
          );

          return (
            <div
              key={id}
              className="space-y-2.5 rounded-xl border border-border bg-card p-3">
              {/* Line 1: Prayer name + live Adhan -> Iqama preview + Off/Gap/Fixed toggle */}
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="min-w-0">
                  <p className="text-sm font-semibold text-foreground">{label}</p>
                  {adhanClock && (
                    <p className="mt-0.5 flex flex-wrap items-center gap-1.5 text-xs tabular-nums text-muted-foreground">
                      <bdi dir="ltr">{formatTime(adhanClock, timeFormat, t)}</bdi>
                      <ArrowRight
                        aria-hidden="true"
                        className="h-3 w-3 shrink-0 opacity-75 rtl:rotate-180"
                      />
                      {skippedForFriday ? (
                        <span className="font-medium text-muted-foreground">
                          {t('settings.iqamaSkippedFriday')}
                        </span>
                      ) : (
                        <span
                          className={cn(
                            'font-semibold',
                            resolved
                              ? 'text-[#8F5B00] dark:text-[#FACC15]'
                              : 'text-muted-foreground',
                          )}>
                          <bdi dir="ltr">
                            {resolved ? formatTime(resolved.clock, timeFormat, t) : '—'}
                          </bdi>
                        </span>
                      )}
                    </p>
                  )}
                </div>

                <div
                  role="group"
                  aria-label={`${label} ${t('settings.iqamaModeGroup')}`}
                  className="inline-flex shrink-0 rounded-lg border border-border bg-muted/40 p-0.5 text-xs">
                  {(
                    [
                      ['off', t('settings.iqamaModeOff')],
                      ['gap', t('settings.iqamaModeGap')],
                      ['fixed', t('settings.iqamaModeFixed')],
                    ] as const
                  ).map(([mode, text]) => {
                    const active = rule.mode === mode;
                    return (
                      <button
                        key={mode}
                        type="button"
                        aria-pressed={active}
                        onClick={() => switchMode(id, mode)}
                        className={cn(
                          'min-h-11 rounded-md px-3 py-1.5 font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring',
                          active
                            ? 'bg-[#0B6E5B] font-semibold text-white'
                            : 'text-muted-foreground hover:text-foreground',
                        )}>
                        {text}
                      </button>
                    );
                  })}
                </div>
              </div>

              {/* Line 2: Stepper or fixed clock input */}
              {rule.mode === 'gap' && (
                <div className="space-y-1">
                  <NumberAdjustmentControl
                    id={`iqama-gap-${id}`}
                    label={`${label} ${t('settings.iqamaMinutesLabel')}`}
                    value={rule.minutes}
                    min={IQAMA_MIN_GAP_MINUTES}
                    max={IQAMA_MAX_GAP_MINUTES}
                    onChange={(minutes) => {
                      const clamped = Math.max(
                        IQAMA_MIN_GAP_MINUTES,
                        Math.min(IQAMA_MAX_GAP_MINUTES, Math.trunc(minutes)),
                      );
                      setRule(id, { mode: 'gap', minutes: clamped });
                    }}
                  />
                  <p className="text-center text-xs text-muted-foreground">
                    {t('settings.iqamaMinutesAfterAdhan', { minutes: rule.minutes })}
                  </p>
                </div>
              )}

              {rule.mode === 'fixed' && (
                <Input
                  id={`iqama-fixed-${id}`}
                  type="time"
                  dir="ltr"
                  aria-label={`${label} ${t('settings.iqamaModeFixed')}`}
                  value={rule.clock}
                  onChange={(e) => {
                    const nextClock = e.target.value;
                    if (/^([01]\d|2[0-3]):([0-5]\d)$/.test(nextClock)) {
                      setRule(id, { mode: 'fixed', clock: nextClock });
                    }
                  }}
                  className="h-11 bg-background tabular-nums"
                />
              )}

              {outOfWindow && (
                <p
                  role="alert"
                  className="text-xs font-medium text-red-700 dark:text-red-300">
                  {t('settings.iqamaOutsideWindow')}
                </p>
              )}
            </div>
          );
        })}
      </div>

      {/* Friday Jumu'ah switch */}
      <label className="flex min-h-11 cursor-pointer items-center justify-between gap-3 rounded-xl border border-border bg-muted/30 px-3 py-2.5">
        <div className="min-w-0">
          <p className="text-sm font-medium text-foreground">
            {t('settings.iqamaSkipFriday')}
          </p>
          <p className="text-xs text-muted-foreground">
            {t('settings.iqamaSkipFridayDesc')}
          </p>
        </div>
        <Switch
          aria-label={t('settings.iqamaSkipFriday')}
          checked={value.skipFridayDhuhr}
          onCheckedChange={(checked) =>
            onChange({ ...value, skipFridayDhuhr: checked })
          }
          className="shrink-0"
        />
      </label>
    </div>
  );
};
