import { CalculationMethodSelect } from '@/components/calculation-method-select';
import {
  AsrShadowDiagram,
  OnboardingInfoPanel,
  OnboardingInfoPill,
  TwilightHorizonDiagram,
} from '@/components/onboarding/onboarding-disclosure';
import { OnboardingPageLayout } from '@/components/onboarding/onboarding-page-layout';
import { OnboardingStepHeader } from '@/components/onboarding/onboarding-step-header';
import { Button } from '@/components/ui/button';
import { Switch } from '@/components/ui/switch';
import { useApp } from '@/contexts/app-context';
import { useTranslation } from '@/contexts/translation-context';
import { cn } from '@/lib/utils';
import { CALCULATION_METHOD_KEYS } from '@/services/prayer-times-local';
import {
  buildWidgetPresentation,
  openBatteryOptimizationSettings,
  readWidgetReliability,
  requestNotificationPermission,
  requestPinPrayerWidget,
  syncPrayerTimesToWidget,
  writeLiveUpdateEnabled,
} from '@/services/widget-sync-service';
import type { WidgetReliability } from '@/services/widget-sync-service';
import type { IqamaPrayerId, IqamaSettings, UserSettings } from '@/types';
import {
  IQAMA_MAX_GAP_MINUTES,
  IQAMA_PRAYER_IDS,
  buildPresetIqamaSettings,
  createDefaultIqamaSettings,
  effectiveIqamaSettings,
  extractLegacyJamaahTimes,
  getCountryIqamaPreset,
  hasAnyIqamaRule,
} from '@/utils/iqama-utils';
import { getPrayerMethodMetadata } from '@/utils/prayer-method-metadata';
import { recommendPrayerPreset } from '@/utils/prayer-preset-recommender';
import {
  derivePrayerDay,
  formatTime,
  getCurrentSalat,
  getNextSalat,
  getPrayerCountdown,
} from '@/utils/time-utils';
import { App } from '@capacitor/app';
import { Capacitor } from '@capacitor/core';
import {
  Bell,
  BookOpen,
  Check,
  CheckCircle2,
  ChevronDown,
  Clock,
  HelpCircle,
  Info,
  LayoutGrid,
  Scale,
  Sparkles,
} from 'lucide-react';
import { useTheme } from 'next-themes';
import {
  type CSSProperties,
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react';
import { useNavigate } from 'react-router-dom';

type OpenInfoSection = 'method' | 'madhab' | 'permissions' | null;

function formatCountdownHms(ms: number): string {
  const totalSec = Math.max(0, Math.floor(ms / 1000));
  const hours = Math.floor(totalSec / 3600);
  const minutes = Math.floor((totalSec % 3600) / 60);
  const seconds = totalSec % 60;
  if (hours > 0) {
    return `${hours}:${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`;
  }
  return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`;
}

export default function FinalSettingsPage() {
  const navigate = useNavigate();
  const { t, getSalatName, activeTranslation, direction } = useTranslation();
  const { theme } = useTheme();
  const { settings: appSettings, updateSettings } = useApp();

  const {
    method,
    madhab,
    autoMethod,
    iqama,
    jamaahTimes,
    latitude,
    longitude,
    country,
    countryCode,
  } = appSettings;
  const initialIqama = useMemo(
    () => effectiveIqamaSettings({ iqama, jamaahTimes }),
    [iqama, jamaahTimes],
  );
  const [settings, setSettings] = useState<
    Pick<UserSettings, 'method' | 'madhab' | 'autoMethod'> & {
      iqama: IqamaSettings;
    }
  >({
    method,
    madhab,
    autoMethod,
    iqama: initialIqama,
  });

  const [calcOpen, setCalcOpen] = useState(madhab === null);
  const [openInfo, setOpenInfo] = useState<OpenInfoSection>(null);
  const [iqamaOpen, setIqamaOpen] = useState(false);
  const [iqamaTipOpen, setIqamaTipOpen] = useState(false);
  const [widgetOpen, setWidgetOpen] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);
  const [previewNow, setPreviewNow] = useState(() => Date.now());

  useEffect(() => {
    setSettings({ method, madhab, autoMethod, iqama: initialIqama });
    if (madhab === null) setCalcOpen(true);
  }, [method, madhab, autoMethod, initialIqama]);

  // Tick the optional Mizan widget preview every second only while its drawer is open.
  useEffect(() => {
    if (!widgetOpen) return;
    setPreviewNow(Date.now());
    const id = window.setInterval(() => setPreviewNow(Date.now()), 1000);
    return () => window.clearInterval(id);
  }, [widgetOpen]);

  const hasValidLocation =
    typeof latitude === 'number' &&
    Number.isFinite(latitude) &&
    Math.abs(latitude) <= 90 &&
    typeof longitude === 'number' &&
    Number.isFinite(longitude) &&
    Math.abs(longitude) <= 180;
  useEffect(() => {
    if (!hasValidLocation) navigate('/onboarding/location', { replace: true });
  }, [hasValidLocation, navigate]);

  const nativeAndroid =
    Capacitor.isNativePlatform() && Capacitor.getPlatform() === 'android';
  const [reliability, setReliability] = useState<WidgetReliability | null>(null);
  const [pinning, setPinning] = useState(false);
  const [showPinHint, setShowPinHint] = useState(false);
  const pinRequestedRef = useRef(false);

  const refreshReliability = useCallback(
    async (fromResume = false) => {
      if (!nativeAndroid) return;
      try {
        const latest = await readWidgetReliability();
        setReliability(latest);
        if (latest.widgetsPresent) {
          pinRequestedRef.current = false;
          setShowPinHint(false);
        } else if (fromResume && pinRequestedRef.current) {
          setShowPinHint(true);
        }
      } catch {
        // Optional card stays non-blocking even if diagnostics are unavailable.
      }
    },
    [nativeAndroid],
  );

  useEffect(() => {
    if (!nativeAndroid) return;
    void refreshReliability(false);
    const onFocus = () => void refreshReliability(true);
    window.addEventListener('focus', onFocus);
    const listener = App.addListener('appStateChange', ({ isActive }) => {
      if (isActive) void refreshReliability(true);
    });
    void listener.catch(() => {});
    return () => {
      window.removeEventListener('focus', onFocus);
      void listener.then((handle) => handle.remove()).catch(() => {});
    };
  }, [nativeAndroid, refreshReliability]);

  // Single calculation pass for both today's 5-prayer strip and live Iqama clocks.
  const previewDay = useMemo(() => {
    if (!hasValidLocation || settings.madhab === null) return null;
    try {
      return derivePrayerDay(
        new Date(),
        {
          ...appSettings,
          method: settings.method,
          madhab: settings.madhab,
          iqama: settings.iqama,
          jamaahTimes: extractLegacyJamaahTimes(settings.iqama),
        },
        t,
      );
    } catch {
      return null;
    }
  }, [appSettings, hasValidLocation, settings.iqama, settings.madhab, settings.method, t]);

  const fivePrayers = useMemo(() => {
    if (!previewDay) return null;
    const byId = new Map(previewDay.prayers.map((p) => [p.id, p]));
    const rows = IQAMA_PRAYER_IDS.map((id) => {
      const entry = byId.get(id);
      return entry
        ? {
            id,
            name: entry.name,
            start: entry.start,
            iqama: entry.jamaah,
          }
        : null;
    });
    return rows.every((r) => r !== null)
      ? (rows as Array<{
          id: IqamaPrayerId;
          name: string;
          start: string;
          iqama?: string;
        }>)
      : null;
  }, [previewDay]);

  const iqamaClockByPrayer = useMemo(() => {
    const map: Partial<Record<IqamaPrayerId, string>> = {};
    if (!fivePrayers) return map;
    for (const row of fivePrayers) {
      if (row.iqama) map[row.id] = row.iqama;
    }
    return map;
  }, [fivePrayers]);

  const widgetSample = useMemo(() => {
    if (!previewDay) return null;
    const nowDate = new Date(previewNow);
    const current = getCurrentSalat(previewDay.timeline, nowDate);
    const countdown = current ? getPrayerCountdown(current, nowDate) : null;
    if (
      current &&
      countdown?.target === 'jamaah' &&
      current.startTimestamp &&
      current.jamaahTimestamp &&
      current.jamaah
    ) {
      const span = Math.max(1, current.jamaahTimestamp - current.startTimestamp);
      const pct = Math.max(
        0,
        Math.min(100, ((previewNow - current.startTimestamp) / span) * 100),
      );
      return {
        isIqama: true,
        prayerName: current.name,
        clockText: formatTime(current.jamaah, appSettings.timeFormat, t),
        countdownText: formatCountdownHms(current.jamaahTimestamp - previewNow),
        percent: pct,
      };
    }

    const next = getNextSalat(previewDay.timeline, nowDate);
    if (!next?.startTimestamp) return null;
    const windowStart = current?.startTimestamp ?? previewNow - 3_600_000;
    const span = Math.max(1, next.startTimestamp - windowStart);
    const pct = Math.max(
      0,
      Math.min(100, ((previewNow - windowStart) / span) * 100),
    );
    return {
      isIqama: false,
      prayerName: next.name,
      clockText: formatTime(next.start, appSettings.timeFormat, t),
      countdownText: formatCountdownHms(next.startTimestamp - previewNow),
      percent: pct,
    };
  }, [appSettings.timeFormat, previewDay, previewNow, t]);

  const iqamaPreset = useMemo(
    () => getCountryIqamaPreset(countryCode),
    [countryCode],
  );
  const anyIqamaActive = hasAnyIqamaRule(settings.iqama);
  const iqamaPresetValues = iqamaPreset
    ? `${IQAMA_PRAYER_IDS.map((id) => iqamaPreset.gaps[id]).join(' · ')} ${t('settings.iqamaMinUnit')}`
    : '';
  const iqamaPresetMatches = Boolean(
    iqamaPreset &&
      IQAMA_PRAYER_IDS.every((id) => {
        const rule = settings.iqama.rules[id];
        return rule.mode === 'gap' && rule.minutes === iqamaPreset.gaps[id];
      }),
  );

  const recommendation = useMemo(
    () => recommendPrayerPreset({ countryCode, country }),
    [countryCode, country],
  );

  const methodMeta = useMemo(
    () => getPrayerMethodMetadata(settings.method, t),
    [settings.method, t],
  );

  const methodDisplayName = t(
    CALCULATION_METHOD_KEYS[settings.method] || 'calculationMethods.other',
  );
  const madhabShortLabel =
    settings.madhab === 1
      ? t('madhabs.hanafi')
      : settings.madhab === 0
        ? t('onboarding.diagramStandardShadow').replace(/\s*\([^)]*\)/, '')
        : t('onboarding.madhabRequired');

  const persistPendingSettings = useCallback(() => {
    if (!hasValidLocation || settings.madhab === null) return null;
    const persisted = {
      ...settings,
      jamaahTimes: extractLegacyJamaahTimes(settings.iqama),
    };
    updateSettings(persisted);
    return { ...appSettings, ...persisted } as UserSettings;
  }, [appSettings, hasValidLocation, settings, updateSettings]);

  const handleAutoToggle = (enabled: boolean) => {
    if (enabled) {
      setSettings((prev) => ({
        ...prev,
        autoMethod: true,
        method: recommendation.method,
        madhab: recommendation.madhab,
      }));
    } else {
      setSettings((prev) => ({ ...prev, autoMethod: false }));
    }
  };

  const stepOnboardingIqama = (id: IqamaPrayerId, delta: number) => {
    setSettings((prev) => {
      const current = prev.iqama.rules[id];
      if (current.mode === 'fixed') return prev;
      const base = current.mode === 'gap' ? current.minutes : 0;
      const nextMinutes = Math.max(0, Math.min(IQAMA_MAX_GAP_MINUTES, base + delta));
      return {
        ...prev,
        iqama: {
          ...prev.iqama,
          rules: {
            ...prev.iqama.rules,
            [id]: nextMinutes > 0 ? { mode: 'gap', minutes: nextMinutes } : { mode: 'off' },
          },
        },
      };
    });
  };

  const toggleInfo = (section: Exclude<OpenInfoSection, null>) => {
    setOpenInfo((prev) => (prev === section ? null : section));
  };

  const isReadyToFinish = settings.madhab !== null && hasValidLocation;

  const handlePinWidget = useCallback(async () => {
    if (!nativeAndroid || pinning) return;
    setPinning(true);
    setActionError(null);
    try {
      const mergedSettings = persistPendingSettings();
      if (mergedSettings) {
        const widgetTheme =
          theme === 'light' || theme === 'dark' ? theme : 'system';
        const presentation = buildWidgetPresentation(
          mergedSettings,
          t,
          activeTranslation?.meta.languageCode ?? 'en',
          direction,
          widgetTheme,
        );
        await syncPrayerTimesToWidget({
          settings: mergedSettings,
          presentation,
        }).catch(() => {});
      }
      const res = await requestPinPrayerWidget();
      if (!res.supported || !res.requested) {
        pinRequestedRef.current = false;
        setShowPinHint(true);
        setWidgetOpen(true);
      } else {
        pinRequestedRef.current = true;
      }
      await refreshReliability(false);
    } catch {
      pinRequestedRef.current = false;
      setShowPinHint(true);
      setWidgetOpen(true);
    } finally {
      setPinning(false);
    }
  }, [
    activeTranslation,
    direction,
    nativeAndroid,
    persistPendingSettings,
    pinning,
    refreshReliability,
    t,
    theme,
  ]);

  const handleFinish = () => {
    if (!hasValidLocation) {
      navigate('/onboarding/location', { replace: true });
      return;
    }
    if (settings.madhab === null) {
      setCalcOpen(true);
      return;
    }
    if (
      updateSettings({
        ...settings,
        jamaahTimes: extractLegacyJamaahTimes(settings.iqama),
        onboardingComplete: true,
      })
    ) {
      navigate('/', { replace: true });
    }
  };

  const widgetBackgroundReady = Boolean(reliability?.batteryUnrestricted);
  const notificationsReady = Boolean(reliability?.notificationsAllowed);
  const widgetsPresent = Boolean(reliability?.widgetsPresent);

  const recommendedBadgeText = country?.trim()
    ? t('onboarding.recommendedForCountry', { country: country.trim() })
    : t('onboarding.recommendedDefault');

  const activeLocationLabel = appSettings.city?.trim()
    ? country?.trim()
      ? `${appSettings.city.trim()}, ${country.trim()}`
      : appSettings.city.trim()
    : null;

  const isRtl = direction === 'rtl';
  const widgetDisplayPrayer = widgetSample?.prayerName || getSalatName('Asr');
  const iqamaWord = t('nativeWidget.iqama');
  const inWord = t('nativeWidget.in');

  const iqamaCompactSummary = useMemo(() => {
    if (!anyIqamaActive) return t('onboarding.iqamaStatusOff');
    const allGaps = IQAMA_PRAYER_IDS.every(
      (id) => settings.iqama.rules[id].mode === 'gap',
    );
    if (allGaps) {
      const nums = IQAMA_PRAYER_IDS.map((id) => {
        const r = settings.iqama.rules[id];
        return r.mode === 'gap' ? r.minutes : 0;
      }).join(' · ');
      return `${nums} ${t('settings.iqamaMinUnit')}`;
    }
    return t('onboarding.iqamaStatusActive');
  }, [anyIqamaActive, settings.iqama.rules, t]);

  return (
    <OnboardingPageLayout
      currentStep={3}
      onBack={() => navigate('/onboarding/location')}
      footer={
        <Button
          onClick={handleFinish}
          size="lg"
          className="onboarding-cta min-h-12 w-full rounded-xl text-base font-semibold"
          disabled={!isReadyToFinish}>
          {settings.madhab === null || !hasValidLocation
            ? t('onboarding.madhabRequired')
            : t('onboarding.finishSetup')}
        </Button>
      }>
      <OnboardingStepHeader
        title={t('onboarding.readyTitle')}
        description={
          activeLocationLabel
            ? `${activeLocationLabel} · ${t('onboarding.readyDesc')}`
            : t('onboarding.readyDesc')
        }
      />

      {/* Card 1: Calm Focal Hero — Today's Prayer Times + Quiet Auto-Matched Summary */}
      <section
        aria-labelledby="onboarding-preview-heading"
        className="onboarding-sheet space-y-4 rounded-2xl bg-card px-3.5 py-4 sm:p-5">
        <div className="space-y-2.5">
          <div className="flex items-center justify-between gap-2">
            <h2
              id="onboarding-preview-heading"
              className="text-sm font-semibold text-foreground">
              {t('onboarding.todaysPreview')}
            </h2>
            {anyIqamaActive && (
              <span className="text-xs font-semibold text-[#8F5B00] dark:text-[#FACC15]">
                {t('onboarding.iqamaPreviewLegend')}
              </span>
            )}
          </div>

          {settings.madhab === null ? (
            <p className="onboarding-panel rounded-xl px-3 py-2.5 text-xs text-muted-foreground">
              {t('onboarding.madhabRequired')}
            </p>
          ) : fivePrayers ? (
            <div className="onboarding-panel grid grid-cols-5 divide-x divide-border/70 rounded-xl py-3 text-center rtl:divide-x-reverse">
              {fivePrayers.map((row) => (
                <div key={row.id} className="min-w-0 overflow-hidden px-0.5">
                  <p className="truncate text-[11px] font-medium text-muted-foreground sm:text-xs">
                    {row.name}
                  </p>
                  <p className="mt-1 truncate text-[11px] font-semibold tabular-nums text-foreground sm:text-xs">
                    <span className="sr-only">{t('salatTimes.start')}: </span>
                    <bdi dir="ltr">
                      {formatTime(row.start, appSettings.timeFormat, t)}
                    </bdi>
                  </p>
                  {anyIqamaActive && (
                    <p className="mt-0.5 truncate text-[10px] font-semibold tabular-nums text-[#8F5B00] dark:text-[#FACC15] sm:text-[11px]">
                      <span className="sr-only">{t('salatTimes.jamaah')}: </span>
                      <bdi dir="ltr">
                        {row.iqama
                          ? formatTime(row.iqama, appSettings.timeFormat, t)
                          : '—'}
                      </bdi>
                    </p>
                  )}
                </div>
              ))}
            </div>
          ) : (
            <p
              role="alert"
              className="rounded-xl bg-destructive/10 p-3 text-xs text-red-700 dark:text-red-300">
              {t('errors.prayerCalculationUnavailable')}
            </p>
          )}
        </div>

        {/* Quiet 1-Line Auto-Matched Summary + Expandable Calculation Controls */}
        <div className="border-t border-border/60 pt-3.5">
          <div className="flex items-center justify-between gap-3">
            <div className="min-w-0">
              <div className="flex items-center gap-1.5 text-xs font-medium text-foreground">
                {settings.method === recommendation.method && (
                  <Sparkles
                    aria-hidden="true"
                    className="h-3.5 w-3.5 shrink-0 text-[#0B6E5B] dark:text-[#86DEC2]"
                  />
                )}
                <span className="truncate">
                  <bdi>{methodDisplayName}</bdi>
                </span>
              </div>
              <p className="mt-0.5 truncate text-xs text-muted-foreground">
                {madhabShortLabel}
                {settings.method === recommendation.method
                  ? ` · ${recommendedBadgeText}`
                  : ''}
              </p>
            </div>

            <button
              type="button"
              aria-expanded={calcOpen}
              aria-controls="onboarding-calc-panel"
              onClick={() => setCalcOpen((prev) => !prev)}
              className="onboarding-pill inline-flex min-h-11 shrink-0 items-center gap-1 rounded-full px-3.5 py-2 text-xs font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring">
              <span>{calcOpen ? t('onboarding.iqamaDone') : t('common.change')}</span>
              <ChevronDown
                aria-hidden="true"
                className={cn(
                  'h-3.5 w-3.5 transition-transform duration-150',
                  calcOpen && 'rotate-180',
                )}
              />
            </button>
          </div>

          {calcOpen && (
            <div
              id="onboarding-calc-panel"
              role="region"
              aria-label={t('settings.calculationMethod')}
              className="mt-4 space-y-4 border-t border-border/60 pt-4">
              {/* Calculation Method */}
              <div className="space-y-2.5">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h3 className="text-xs font-semibold text-foreground">
                    {t('settings.calculationMethod')}
                  </h3>
                  <OnboardingInfoPill
                    panelId="calc-method-note"
                    label={methodMeta.parameterBadge}
                    icon={<BookOpen className="h-3.5 w-3.5" />}
                    open={openInfo === 'method'}
                    onToggle={() => toggleInfo('method')}
                  />
                </div>

                <CalculationMethodSelect
                  value={settings.method}
                  onChange={(value) =>
                    setSettings((prev) => ({
                      ...prev,
                      method: value,
                      autoMethod: false,
                    }))
                  }
                  triggerClassName="min-h-11 w-full bg-background"
                />

                <div className="flex items-center justify-between gap-3 pt-0.5">
                  <span className="truncate text-xs text-muted-foreground">
                    {settings.method === recommendation.method
                      ? recommendedBadgeText
                      : ''}
                  </span>
                  <label className="ms-auto flex min-h-11 shrink-0 cursor-pointer items-center gap-2 text-xs text-muted-foreground">
                    <span>{t('onboarding.autoShort')}</span>
                    <Switch
                      aria-label={t('settings.autoCalculationMethod')}
                      checked={settings.autoMethod}
                      onCheckedChange={handleAutoToggle}
                    />
                  </label>
                </div>

                {openInfo === 'method' && (
                  <OnboardingInfoPanel
                    id="calc-method-note"
                    title={t('onboarding.methodExplainSummary')}
                    closeLabel={t('common.close')}
                    onClose={() => setOpenInfo(null)}>
                    <TwilightHorizonDiagram
                      dawnLabel={t('onboarding.diagramFajrAngle')}
                      horizonLabel={t('onboarding.diagramHorizon')}
                      duskLabel={t('onboarding.diagramIshaAngle')}
                    />
                    <p className="font-medium text-foreground">
                      {methodMeta.originText}
                    </p>
                    <p>{t('onboarding.methodGeneralExplain')}</p>
                    <p>
                      {country?.trim() && settings.method === recommendation.method
                        ? t('onboarding.methodMatchedNote', {
                            country: country.trim(),
                          })
                        : t('onboarding.methodFallbackNote')}
                    </p>
                  </OnboardingInfoPanel>
                )}
              </div>

              {/* Asr Madhab */}
              <div className="space-y-2.5 border-t border-border/60 pt-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h3 className="text-xs font-semibold text-foreground">
                    {t('settings.madhab')}
                  </h3>
                  <OnboardingInfoPill
                    panelId="madhab-note"
                    label={t('onboarding.madhabExplainBadge')}
                    icon={<Scale className="h-3.5 w-3.5" />}
                    open={openInfo === 'madhab'}
                    onToggle={() => toggleInfo('madhab')}
                  />
                </div>

                <div
                  role="group"
                  aria-label={t('settings.madhab')}
                  className="grid grid-cols-2 gap-2.5">
                  {(
                    [
                      { value: 0 as const, label: t('madhabs.shafi') },
                      { value: 1 as const, label: t('madhabs.hanafi') },
                    ] as const
                  ).map((option) => {
                    const selected = settings.madhab === option.value;
                    return (
                      <button
                        key={option.value}
                        type="button"
                        aria-pressed={selected}
                        onClick={() =>
                          setSettings((prev) => ({
                            ...prev,
                            madhab: option.value,
                          }))
                        }
                        className={cn(
                          'h-auto min-h-11 rounded-xl border px-3 py-2 text-center text-xs leading-snug transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2',
                          selected
                            ? 'onboarding-pill border-primary/40 font-semibold'
                            : 'border-border bg-background/40 font-medium text-muted-foreground hover:text-foreground',
                        )}>
                        {option.label}
                      </button>
                    );
                  })}
                </div>

                {openInfo === 'madhab' && (
                  <OnboardingInfoPanel
                    id="madhab-note"
                    title={t('onboarding.madhabExplainSummary')}
                    closeLabel={t('common.close')}
                    onClose={() => setOpenInfo(null)}>
                    <AsrShadowDiagram
                      standardLabel={t('onboarding.diagramStandardShadow')}
                      hanafiLabel={t('onboarding.diagramHanafiShadow')}
                    />
                    <p>{t('onboarding.madhabExplainBody')}</p>
                  </OnboardingInfoPanel>
                )}
              </div>
            </div>
          )}
        </div>
      </section>

      {/* Card 2: Quiet Optional Setup (Collapsed by default so Step 3 stays serene & scannable) */}
      <section
        aria-labelledby="onboarding-extras-heading"
        className="onboarding-sheet divide-y divide-border/60 rounded-2xl bg-card px-5 py-2">
        <div className="py-2">
          <h2
            id="onboarding-extras-heading"
            className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
            {t('onboarding.optionalExtras')}
          </h2>
        </div>

        {/* Optional Row 1: Mosque Iqama */}
        <div className="py-3">
          <div className="flex items-center justify-between gap-3">
            <div className="flex min-w-0 items-center gap-3">
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-primary/10 text-[#0B6E5B] dark:text-[#86DEC2]">
                <Clock aria-hidden="true" className="h-4 w-4" />
              </div>
              <div className="min-w-0">
                <p className="text-sm font-semibold text-foreground">
                  {t('onboarding.iqamaTitle')}
                </p>
                <p
                  className={cn(
                    'truncate text-xs tabular-nums',
                    anyIqamaActive
                      ? 'font-medium text-[#8F5B00] dark:text-[#FACC15]'
                      : 'text-muted-foreground',
                  )}>
                  {anyIqamaActive ? (
                    <bdi dir="ltr">{iqamaCompactSummary}</bdi>
                  ) : (
                    iqamaCompactSummary
                  )}
                </p>
              </div>
            </div>

            <button
              type="button"
              aria-expanded={iqamaOpen}
              aria-controls="onboarding-iqama-panel"
              onClick={() => setIqamaOpen((prev) => !prev)}
              className="onboarding-pill inline-flex min-h-11 shrink-0 items-center gap-1 rounded-full px-3.5 py-2 text-xs font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring">
              <span>
                {iqamaOpen
                  ? t('onboarding.iqamaDone')
                  : anyIqamaActive
                    ? t('common.edit')
                    : t('onboarding.iqamaAdd')}
              </span>
              <ChevronDown
                aria-hidden="true"
                className={cn(
                  'h-3.5 w-3.5 transition-transform duration-150',
                  iqamaOpen && 'rotate-180',
                )}
              />
            </button>
          </div>

          {iqamaOpen && (
            <div
              id="onboarding-iqama-panel"
              role="region"
              aria-label={t('onboarding.iqamaTitle')}
              className="mt-3.5 space-y-3 border-t border-border/60 pt-3.5">
              {/* Action-first header: label + collapsible How to find? + Turn off all */}
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-xs font-semibold text-foreground">
                  {t('onboarding.iqamaMinutesHeading')}
                </span>
                <div className="flex items-center gap-1">
                  <button
                    type="button"
                    aria-expanded={iqamaTipOpen}
                    aria-controls="onboarding-iqama-tip"
                    onClick={() => setIqamaTipOpen((prev) => !prev)}
                    className="inline-flex min-h-11 items-center gap-1 rounded-lg px-2.5 text-xs font-medium text-[#0B6E5B] hover:bg-primary/10 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring dark:text-[#86DEC2]">
                    <HelpCircle aria-hidden="true" className="h-3.5 w-3.5" />
                    <span>{t('settings.iqamaHowToFind')}</span>
                  </button>
                  {anyIqamaActive && (
                    <button
                      type="button"
                      onClick={() =>
                        setSettings((prev) => ({
                          ...prev,
                          iqama: {
                            ...createDefaultIqamaSettings(),
                            skipFridayDhuhr: prev.iqama.skipFridayDhuhr,
                          },
                        }))
                      }
                      className="inline-flex min-h-11 items-center rounded-lg px-2.5 text-xs font-medium text-muted-foreground hover:bg-muted/60 hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring">
                      {t('settings.iqamaClearAll')}
                    </button>
                  )}
                </div>
              </div>

              {iqamaTipOpen && (
                <div
                  id="onboarding-iqama-tip"
                  role="note"
                  className="onboarding-panel rounded-xl px-3.5 py-2.5 text-xs leading-relaxed text-muted-foreground">
                  {t('onboarding.iqamaOnboardingTip')}
                </div>
              )}

              {/* Saudi Ministry preset (SA only) — clean 2-line button, never wraps "min)" */}
              {iqamaPreset && (
                <button
                  type="button"
                  onClick={() =>
                    setSettings((prev) => ({
                      ...prev,
                      iqama: buildPresetIqamaSettings(
                        iqamaPreset,
                        prev.iqama.skipFridayDhuhr,
                      ),
                    }))
                  }
                  className={cn(
                    'flex min-h-12 w-full items-center justify-between gap-3 rounded-xl border px-3.5 py-2.5 text-start transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring',
                    iqamaPresetMatches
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
                        {t(iqamaPreset.labelKey)}
                      </p>
                      <p className="mt-0.5 truncate text-xs font-medium tabular-nums text-muted-foreground">
                        <bdi dir="ltr">{iqamaPresetValues}</bdi>
                      </p>
                    </div>
                  </div>
                  {iqamaPresetMatches && (
                    <span className="inline-flex shrink-0 items-center gap-1 rounded-full bg-[#0B6E5B] px-2 py-0.5 text-[11px] font-semibold text-white dark:bg-[#1F4035] dark:text-[#86DEC2]">
                      <Check aria-hidden="true" className="h-3 w-3" />
                      <span>{t('settings.iqamaPresetApplied')}</span>
                    </span>
                  )}
                </button>
              )}

              {/* 5 organized prayer rows with inline live resolved clock time */}
              <div className="space-y-1.5">
                {IQAMA_PRAYER_IDS.map((id) => {
                  const rule = settings.iqama.rules[id];
                  const isFixed = rule.mode === 'fixed';
                  const minutes = rule.mode === 'gap' ? rule.minutes : 0;
                  const prayerName = getSalatName(id);
                  const resolvedClock = iqamaClockByPrayer[id];
                  const isTodayFriday = new Date().getDay() === 5;
                  const skippedForFriday =
                    id === 'dhuhr' &&
                    isTodayFriday &&
                    settings.iqama.skipFridayDhuhr &&
                    rule.mode !== 'off';
                  const outOfWindow = Boolean(
                    fivePrayers &&
                      rule.mode !== 'off' &&
                      !skippedForFriday &&
                      !resolvedClock,
                  );

                  return (
                    <div
                      key={id}
                      className="space-y-1 rounded-xl border border-border/70 bg-background/40 px-3 py-1.5">
                      <div className="flex items-center justify-between gap-2">
                        <div className="min-w-0">
                          <p className="text-sm font-medium text-foreground">
                            {prayerName}
                          </p>
                          {skippedForFriday ? (
                            <p className="text-xs text-muted-foreground">
                              {t('settings.iqamaSkippedFriday')}
                            </p>
                          ) : resolvedClock ? (
                            <p className="text-xs font-semibold tabular-nums text-[#8F5B00] dark:text-[#FACC15]">
                              <bdi dir="ltr">
                                {formatTime(resolvedClock, appSettings.timeFormat, t)}
                              </bdi>
                            </p>
                          ) : isFixed ? (
                            <p className="text-xs text-muted-foreground">
                              {t('onboarding.iqamaFixedSaved')}
                            </p>
                          ) : null}
                        </div>

                        {isFixed ? (
                          <span
                            dir="ltr"
                            className="rounded-lg border border-border/70 bg-card px-2.5 py-1.5 text-xs font-semibold tabular-nums text-foreground">
                            {formatTime(rule.clock, appSettings.timeFormat, t)}
                          </span>
                        ) : (
                          <div className="flex items-center gap-1.5">
                            <button
                              type="button"
                              aria-label={t('common.decreaseValue', {
                                label: `${prayerName} ${t('settings.iqamaMinutesLabel')}`,
                              })}
                              disabled={minutes <= 0}
                              onClick={() => stepOnboardingIqama(id, -5)}
                              className="inline-flex h-11 w-11 items-center justify-center rounded-lg border border-border bg-card text-base font-semibold text-foreground transition-colors hover:bg-muted/60 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:opacity-45">
                              −
                            </button>
                            <span
                              aria-live="polite"
                              aria-atomic="true"
                              className={cn(
                                'min-w-[3.75rem] text-center text-xs font-semibold tabular-nums',
                                minutes > 0
                                  ? 'text-[#8F5B00] dark:text-[#FACC15]'
                                  : 'text-muted-foreground',
                              )}>
                              {minutes > 0 ? (
                                <bdi dir="ltr">{`+${minutes} ${t('settings.iqamaMinUnit')}`}</bdi>
                              ) : (
                                '—'
                              )}
                            </span>
                            <button
                              type="button"
                              aria-label={t('common.increaseValue', {
                                label: `${prayerName} ${t('settings.iqamaMinutesLabel')}`,
                              })}
                              disabled={minutes >= IQAMA_MAX_GAP_MINUTES}
                              onClick={() => stepOnboardingIqama(id, 5)}
                              className="inline-flex h-11 w-11 items-center justify-center rounded-lg border border-border bg-card text-base font-semibold text-foreground transition-colors hover:bg-muted/60 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:opacity-45">
                              +
                            </button>
                          </div>
                        )}
                      </div>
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

              <p className="text-xs leading-relaxed text-muted-foreground">
                {t('onboarding.iqamaFooterNote')}
              </p>
            </div>
          )}
        </div>

        {/* Optional Row 2: Android Home-Screen Widget (Mizan) & Background Options */}
        {nativeAndroid && (
          <div className="py-3">
            <div className="flex items-center justify-between gap-3">
              <div className="flex min-w-0 items-center gap-3">
                <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-primary/10 text-[#0B6E5B] dark:text-[#86DEC2]">
                  {widgetsPresent ? (
                    <CheckCircle2 aria-hidden="true" className="h-4 w-4" />
                  ) : (
                    <LayoutGrid aria-hidden="true" className="h-4 w-4" />
                  )}
                </div>
                <div className="min-w-0">
                  <p className="text-sm font-semibold text-foreground">
                    {t('onboarding.widgetShortTitle')}
                  </p>
                  <p
                    className={cn(
                      'truncate text-xs',
                      widgetsPresent
                        ? 'font-medium text-[#0B6E5B] dark:text-[#86DEC2]'
                        : 'text-muted-foreground',
                    )}>
                    {widgetsPresent
                      ? t('onboarding.widgetAddedBadge')
                      : t('onboarding.widgetShortDesc')}
                  </p>
                </div>
              </div>

              <div className="flex shrink-0 items-center gap-1.5">
                {!widgetsPresent && (
                  <button
                    type="button"
                    disabled={pinning}
                    onClick={() => void handlePinWidget()}
                    className="onboarding-pill inline-flex min-h-11 items-center rounded-full px-3.5 py-2 text-xs font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:opacity-50">
                    {t('onboarding.iqamaAdd')}
                  </button>
                )}
                <button
                  type="button"
                  aria-expanded={widgetOpen}
                  aria-controls="onboarding-widget-panel"
                  aria-label={t('onboarding.widgetOptions')}
                  onClick={() => setWidgetOpen((prev) => !prev)}
                  className={cn(
                    'inline-flex min-h-11 items-center justify-center gap-1 rounded-full border border-border/70 px-3 py-2 text-xs font-medium text-muted-foreground transition-colors hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring',
                    !widgetsPresent && 'w-11 px-0',
                  )}>
                  {widgetsPresent && <span>{t('onboarding.widgetOptions')}</span>}
                  <ChevronDown
                    aria-hidden="true"
                    className={cn(
                      'h-3.5 w-3.5 transition-transform duration-150',
                      widgetOpen && 'rotate-180',
                    )}
                  />
                </button>
              </div>
            </div>

            {widgetOpen && (
              <div
                id="onboarding-widget-panel"
                role="region"
                aria-label={t('onboarding.widgetShortTitle')}
                className="mt-3.5 space-y-3 border-t border-border/60 pt-3.5">
                {/* Live Ticking Mizan Widget Preview (Exact Native Palette & Start/Finish Corner Fade) */}
                {(() => {
                  const pct = widgetSample?.percent ?? 38;
                  const smoothstep = (e0: number, e1: number, x: number) => {
                    const tVal = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
                    return tVal * tVal * (3 - 2 * tVal);
                  };
                  const dist = Math.min(pct, 100 - pct);
                  const startOpacity = smoothstep(0, 3, pct);
                  const finishFill = 1 - smoothstep(0, 10, 100 - pct);
                  const lineOpacity = smoothstep(4.5, 13.5, dist);
                  const capOpacity = smoothstep(11, 15.5, dist);
                  const featherPct = 10;
                  const leadPct = 3.5;
                  const solidStop = Math.max(0, pct - featherPct);
                  const midStop = Math.max(
                    solidStop,
                    Math.min(100, pct - featherPct * 0.45),
                  );
                  const endStop = Math.min(100, pct + leadPct);
                  const floodStyle = {
                    opacity: pct > 0.2 ? startOpacity : 0,
                    '--mizan-flood-color': widgetSample?.isIqama
                      ? 'var(--mizan-flood-iqama)'
                      : 'var(--mizan-flood-calm)',
                    '--mizan-solid-stop': `${solidStop.toFixed(2)}%`,
                    '--mizan-mid-stop': `${midStop.toFixed(2)}%`,
                    '--mizan-end-stop': `${endStop.toFixed(2)}%`,
                    '--mizan-mid-pct': `${Math.round(82 + 18 * finishFill)}%`,
                    '--mizan-clear-pct': `${Math.round(100 * finishFill)}%`,
                  } as CSSProperties;

                  return (
                    <div
                      aria-hidden="true"
                      className={cn(
                        'mizan-preview-card relative overflow-hidden rounded-[22px] border px-4 py-3',
                        widgetSample?.isIqama
                          ? 'border-[#158062]/85 bg-[#FCFDFC] shadow-[inset_0_0_16px_rgba(23,148,112,0.26)] dark:border-[#45B896]/85 dark:bg-[#141A17] dark:shadow-[inset_0_0_20px_rgba(54,150,121,0.36)]'
                          : 'border-[#E3E9E5] bg-[#FCFDFC] dark:border-[#37423D] dark:bg-[#141A17]',
                      )}>
                      <div
                        style={floodStyle}
                        className="mizan-preview-flood pointer-events-none absolute inset-0"
                      />
                      {lineOpacity > 0.01 && (
                        <div
                          style={{
                            insetInlineStart: `${pct.toFixed(2)}%`,
                            opacity: lineOpacity,
                          }}
                          className="mizan-preview-hairline pointer-events-none absolute inset-y-0 w-[1.5px] ltr:-translate-x-1/2 rtl:translate-x-1/2"
                        />
                      )}
                      {capOpacity > 0.01 && (
                        <>
                          <div
                            style={{
                              insetInlineStart: `${pct.toFixed(2)}%`,
                              opacity: capOpacity,
                            }}
                            className="pointer-events-none absolute top-0 h-[6px] w-[3px] ltr:-translate-x-1/2 rtl:translate-x-1/2 rounded-b-sm bg-[#369679] dark:bg-[#45B896]"
                          />
                          <div
                            style={{
                              insetInlineStart: `${pct.toFixed(2)}%`,
                              opacity: capOpacity,
                            }}
                            className="pointer-events-none absolute bottom-0 h-[6px] w-[3px] ltr:-translate-x-1/2 rtl:translate-x-1/2 rounded-t-sm bg-[#369679] dark:bg-[#45B896]"
                          />
                        </>
                      )}

                      <div className="relative z-10 flex items-center justify-between gap-2">
                        <span className="truncate text-xs font-bold text-[#0B6E5B] dark:text-[#5FD3B5]">
                          {widgetSample?.isIqama ? (
                            isRtl ? (
                              <>
                                <span className="text-[#7A4B00] dark:text-[#FACC15]">
                                  {iqamaWord}
                                </span>{' '}
                                {widgetDisplayPrayer} {inWord}
                              </>
                            ) : (
                              <>
                                {widgetDisplayPrayer}{' '}
                                <span className="text-[#7A4B00] dark:text-[#FACC15]">
                                  {iqamaWord}
                                </span>{' '}
                                {inWord}
                              </>
                            )
                          ) : (
                            `${widgetDisplayPrayer} ${inWord}`
                          )}
                        </span>
                        {widgetSample?.clockText && (
                          <span className="shrink-0 text-[11px] font-medium tabular-nums text-[#4B5A53] dark:text-[#B4C0BA]">
                            <bdi dir="ltr">{widgetSample.clockText}</bdi>
                          </span>
                        )}
                      </div>
                      <div className="relative z-10 mt-1 text-start text-2xl font-bold leading-none tracking-tight tabular-nums text-[#14201B] dark:text-[#EEF3F0]">
                        <bdi dir="ltr">
                          {widgetSample?.countdownText ?? '2:13:59'}
                        </bdi>
                      </div>
                    </div>
                  );
                })()}

                {(showPinHint || reliability?.pinSupported === false) &&
                  !widgetsPresent && (
                    <p className="text-xs leading-snug text-muted-foreground">
                      {t('onboarding.addWidgetFallbackHint')}
                    </p>
                  )}

                {/* Compact Optional 1-Tap Reliability Controls */}
                <div className="grid grid-cols-2 gap-2">
                  {widgetBackgroundReady ? (
                    <div className="onboarding-pill flex min-h-11 items-center gap-1.5 rounded-xl px-3 py-2 text-xs font-semibold leading-snug">
                      <CheckCircle2 aria-hidden="true" className="h-4 w-4 shrink-0" />
                      <span>{t('onboarding.batteryShort')}</span>
                    </div>
                  ) : (
                    <button
                      type="button"
                      onClick={() => {
                        setActionError(null);
                        persistPendingSettings();
                        void openBatteryOptimizationSettings()
                          .then(() => refreshReliability(true))
                          .catch(() =>
                            setActionError(t('onboarding.actionFailed')),
                          );
                      }}
                      className="flex h-auto min-h-11 items-center justify-center gap-1.5 rounded-xl border border-border bg-background/40 px-2.5 py-2 text-center text-xs font-medium leading-snug text-foreground transition-colors hover:bg-muted/60 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring">
                      <Clock aria-hidden="true" className="h-3.5 w-3.5 shrink-0 text-[#0B6E5B] dark:text-[#86DEC2]" />
                      <span>{t('onboarding.batteryShort')}</span>
                    </button>
                  )}

                  {notificationsReady ? (
                    <div className="onboarding-pill flex min-h-11 items-center gap-1.5 rounded-xl px-3 py-2 text-xs font-semibold leading-snug">
                      <CheckCircle2 aria-hidden="true" className="h-4 w-4 shrink-0" />
                      <span>{t('onboarding.liveBarShort')}</span>
                    </div>
                  ) : (
                    <button
                      type="button"
                      onClick={() => {
                        setActionError(null);
                        persistPendingSettings();
                        void requestNotificationPermission()
                          .then(async (granted) => {
                            if (granted) {
                              await writeLiveUpdateEnabled(true).catch(() => {});
                            }
                          })
                          .then(() => refreshReliability(false))
                          .catch(() =>
                            setActionError(t('onboarding.actionFailed')),
                          );
                      }}
                      className="flex h-auto min-h-11 items-center justify-center gap-1.5 rounded-xl border border-border bg-background/40 px-2.5 py-2 text-center text-xs font-medium leading-snug text-foreground transition-colors hover:bg-muted/60 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring">
                      <Bell aria-hidden="true" className="h-3.5 w-3.5 shrink-0 text-[#0B6E5B] dark:text-[#86DEC2]" />
                      <span>{t('onboarding.liveBarShort')}</span>
                    </button>
                  )}
                </div>

                {actionError && (
                  <p
                    role="alert"
                    className="text-xs font-medium text-red-700 dark:text-red-300">
                    {actionError}
                  </p>
                )}

                <div className="flex justify-start">
                  <OnboardingInfoPill
                    panelId="permissions-note"
                    label={t('onboarding.permissionsExplainSummary')}
                    icon={<Info className="h-3.5 w-3.5" />}
                    open={openInfo === 'permissions'}
                    onToggle={() => toggleInfo('permissions')}
                  />
                </div>

                {openInfo === 'permissions' && (
                  <OnboardingInfoPanel
                    id="permissions-note"
                    title={t('onboarding.permissionsExplainSummary')}
                    closeLabel={t('common.close')}
                    onClose={() => setOpenInfo(null)}>
                    <p>{t('onboarding.permissionsExplainBody')}</p>
                  </OnboardingInfoPanel>
                )}
              </div>
            )}
          </div>
        )}
      </section>
    </OnboardingPageLayout>
  );
}
