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
import { calculatePrayerTimesLocally } from '@/services/prayer-times-local';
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
import { UserSettings } from '@/types';
import { getPrayerMethodMetadata } from '@/utils/prayer-method-metadata';
import { recommendPrayerPreset } from '@/utils/prayer-preset-recommender';
import { derivePrayerDay, formatTime, getNextSalat } from '@/utils/time-utils';
import { App } from '@capacitor/app';
import { Capacitor } from '@capacitor/core';
import {
  Bell,
  BookOpen,
  CheckCircle2,
  Clock,
  Info,
  LayoutGrid,
  Scale,
  Sparkles,
} from 'lucide-react';
import { useTheme } from 'next-themes';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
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
    latitude,
    longitude,
    country,
    countryCode,
  } = appSettings;
  const [settings, setSettings] = useState<
    Pick<UserSettings, 'method' | 'madhab' | 'autoMethod'>
  >({
    method,
    madhab,
    autoMethod,
  });
  const [openInfo, setOpenInfo] = useState<OpenInfoSection>(null);
  const [methodSeen, setMethodSeen] = useState(false);

  useEffect(() => {
    setSettings({ method, madhab, autoMethod });
  }, [method, madhab, autoMethod]);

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

  const previewTimes = useMemo(() => {
    if (!hasValidLocation || settings.madhab === null) return null;
    try {
      return calculatePrayerTimesLocally(new Date(), {
        ...appSettings,
        method: settings.method,
        madhab: settings.madhab,
      });
    } catch {
      return null;
    }
  }, [appSettings, hasValidLocation, settings.madhab, settings.method]);

  const widgetSample = useMemo(() => {
    if (!hasValidLocation || settings.madhab === null) return null;
    try {
      const now = new Date();
      const day = derivePrayerDay(
        now,
        { ...appSettings, method: settings.method, madhab: settings.madhab },
        t,
      );
      const next = getNextSalat(day.timeline, now);
      if (!next?.startTimestamp) return null;
      return {
        prayerName: next.name,
        clockText: formatTime(next.start, appSettings.timeFormat, t),
        countdownText: formatCountdownHms(next.startTimestamp - now.getTime()),
      };
    } catch {
      return null;
    }
  }, [appSettings, hasValidLocation, settings.madhab, settings.method, t]);

  const recommendation = useMemo(
    () => recommendPrayerPreset({ countryCode, country }),
    [countryCode, country],
  );

  const methodMeta = useMemo(
    () => getPrayerMethodMetadata(settings.method, t),
    [settings.method, t],
  );

  const handleAutoToggle = (enabled: boolean) => {
    if (enabled) {
      setSettings({
        autoMethod: true,
        method: recommendation.method,
        madhab: recommendation.madhab,
      });
    } else {
      setSettings((prev) => ({ ...prev, autoMethod: false }));
    }
  };

  const toggleInfo = (section: Exclude<OpenInfoSection, null>) => {
    if (section === 'method') setMethodSeen(true);
    setOpenInfo((prev) => (prev === section ? null : section));
  };

  const isReadyToFinish = settings.madhab !== null && hasValidLocation;

  const handlePinWidget = useCallback(async () => {
    if (!nativeAndroid || pinning) return;
    setPinning(true);
    try {
      if (hasValidLocation && settings.madhab !== null) {
        updateSettings(settings);
        const mergedSettings: UserSettings = { ...appSettings, ...settings };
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
      } else {
        pinRequestedRef.current = true;
      }
      await refreshReliability(false);
    } catch {
      pinRequestedRef.current = false;
      setShowPinHint(true);
    } finally {
      setPinning(false);
    }
  }, [
    activeTranslation,
    appSettings,
    direction,
    hasValidLocation,
    nativeAndroid,
    pinning,
    refreshReliability,
    settings,
    t,
    theme,
    updateSettings,
  ]);

  const handleFinish = () => {
    if (!hasValidLocation) {
      navigate('/onboarding/location', { replace: true });
      return;
    }
    if (settings.madhab === null) {
      return;
    }
    if (updateSettings({ ...settings, onboardingComplete: true })) {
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

  const widgetDisplayPrayer = widgetSample?.prayerName || getSalatName('Asr');
  const widgetDisplayLabel = `${widgetDisplayPrayer} ${t('nativeWidget.in')}`;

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
        title={t('onboarding.confirmPrayerTimesTitle')}
        description={
          activeLocationLabel
            ? `${activeLocationLabel} · ${t('onboarding.confirmPrayerTimesDesc')}`
            : t('onboarding.confirmPrayerTimesDesc')
        }
      />

      {/* Sheet 1: Calculation Method, Asr Madhab & 5-Prayer Strip */}
      <section
        aria-labelledby="onboarding-calc-heading"
        className="onboarding-sheet space-y-4 rounded-2xl bg-card p-5">
        {/* Calculation Method */}
        <div className="space-y-2.5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2
              id="onboarding-calc-heading"
              className="text-sm font-semibold text-foreground">
              {t('settings.calculationMethod')}
            </h2>
            <OnboardingInfoPill
              panelId="calc-method-note"
              label={methodMeta.parameterBadge}
              icon={<BookOpen className="h-3.5 w-3.5" />}
              open={openInfo === 'method'}
              hintPulse={!methodSeen}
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
            {settings.method === recommendation.method ? (
              <span className="inline-flex min-w-0 items-center gap-1 text-xs font-medium text-[#145C48] dark:text-[#86DEC2]">
                <Sparkles aria-hidden="true" className="h-3 w-3 shrink-0" />
                <span className="truncate">
                  <bdi>{recommendedBadgeText}</bdi>
                </span>
              </span>
            ) : (
              <span />
            )}

            <label className="ms-auto flex shrink-0 cursor-pointer items-center gap-2 text-xs text-muted-foreground">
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
            <h2 className="text-sm font-semibold text-foreground">
              {t('settings.madhab')}
            </h2>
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
                    setSettings((prev) => ({ ...prev, madhab: option.value }))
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

        {/* Single Horizontal 5-Prayer Timetable Strip */}
        <div className="space-y-2 border-t border-border/60 pt-4">
          <h2 className="text-xs font-medium text-muted-foreground">
            {t('onboarding.todaysPreview')}
          </h2>

          {settings.madhab === null ? (
            <p className="onboarding-panel rounded-xl px-3 py-2.5 text-xs text-muted-foreground">
              {t('onboarding.madhabRequired')}
            </p>
          ) : previewTimes ? (
            <div className="onboarding-panel grid grid-cols-5 divide-x divide-border/70 rounded-xl py-2.5 text-center rtl:divide-x-reverse">
              {(
                [
                  ['Fajr', previewTimes.Fajr],
                  ['Dhuhr', previewTimes.Dhuhr],
                  ['Asr', previewTimes.Asr],
                  ['Maghrib', previewTimes.Maghrib],
                  ['Isha', previewTimes.Isha],
                ] as const
              ).map(([prayer, time]) => (
                <div key={prayer} className="min-w-0 px-0.5">
                  <p className="truncate text-[11px] font-medium text-muted-foreground">
                    {getSalatName(prayer)}
                  </p>
                  <p className="mt-0.5 whitespace-nowrap text-[11px] font-semibold tabular-nums text-foreground">
                    <bdi dir="ltr">
                      {formatTime(time, appSettings.timeFormat, t)}
                    </bdi>
                  </p>
                </div>
              ))}
            </div>
          ) : (
            <p
              role="alert"
              className="rounded-xl bg-destructive/10 p-3 text-xs text-destructive">
              {t('errors.prayerCalculationUnavailable')}
            </p>
          )}
        </div>
      </section>

      {/* Sheet 2: Optional Home-Screen Mizan Widget & Background Permissions (Android only) */}
      {nativeAndroid && (
        <section
          aria-labelledby="onboarding-widget-heading"
          className="onboarding-sheet space-y-3 rounded-2xl bg-card p-5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2
              id="onboarding-widget-heading"
              className="text-sm font-semibold text-foreground">
              {t('onboarding.widgetLaunchpadTitle')}
            </h2>
            <OnboardingInfoPill
              panelId="permissions-note"
              label={t('onboarding.permissionsExplainBadge')}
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

          {/* Compact Mizan Widget Preview */}
          <div
            aria-hidden="true"
            className="relative overflow-hidden rounded-[20px] border border-border bg-[#FCFDFC] px-4 py-3 dark:bg-[#172130]">
            <div className="pointer-events-none absolute inset-y-0 start-0 w-[38%] bg-[#E5F3EC] dark:bg-[#1F3A3D]" />
            <div className="pointer-events-none absolute inset-y-0 start-[38%] w-[1.5px] -translate-x-1/2 rtl:translate-x-1/2 bg-[#369679]/45" />
            <div className="pointer-events-none absolute top-0 start-[38%] h-[6px] w-[3px] -translate-x-1/2 rtl:translate-x-1/2 rounded-b-sm bg-[#369679]" />
            <div className="pointer-events-none absolute bottom-0 start-[38%] h-[6px] w-[3px] -translate-x-1/2 rtl:translate-x-1/2 rounded-t-sm bg-[#369679]" />

            <div className="relative z-10 flex items-center justify-between gap-2">
              <span className="truncate text-xs font-bold text-[#145C48] dark:text-[#86DEC2]">
                {widgetDisplayLabel}
              </span>
              {widgetSample?.clockText && (
                <span className="shrink-0 text-[11px] font-medium tabular-nums text-[#3F4E49] dark:text-[#CBD5E1]">
                  <bdi dir="ltr">{widgetSample.clockText}</bdi>
                </span>
              )}
            </div>
            <div className="relative z-10 mt-1 text-start text-2xl font-bold leading-none tracking-tight tabular-nums text-[#14201B] dark:text-[#F8FAFC]">
              <bdi dir="ltr">{widgetSample?.countdownText ?? '2:13:59'}</bdi>
            </div>
          </div>

          {widgetsPresent ? (
            <div className="onboarding-pill flex min-h-11 items-center gap-2 rounded-xl px-3.5 py-2 text-xs font-semibold">
              <CheckCircle2 aria-hidden="true" className="h-4 w-4 shrink-0" />
              <span>{t('onboarding.widgetAddedBadge')}</span>
            </div>
          ) : (
            <div className="space-y-1.5">
              <Button
                type="button"
                variant="secondary"
                disabled={pinning}
                onClick={() => void handlePinWidget()}
                className="onboarding-pill h-auto min-h-11 w-full justify-center gap-2 whitespace-normal rounded-xl border border-primary/35 px-4 py-2 text-center text-xs font-semibold leading-snug hover:opacity-90">
                <LayoutGrid aria-hidden="true" className="h-4 w-4 shrink-0" />
                <span>{t('onboarding.addWidgetButton')}</span>
              </Button>
              {(showPinHint || reliability?.pinSupported === false) && (
                <p className="text-[11px] leading-snug text-muted-foreground">
                  {t('onboarding.addWidgetFallbackHint')}
                </p>
              )}
            </div>
          )}

          {/* Compact Optional 1-Tap Controls */}
          <div className="grid grid-cols-2 gap-2 pt-0.5">
            {widgetBackgroundReady ? (
              <div className="onboarding-pill flex min-h-11 items-center gap-1.5 rounded-xl px-3 py-2 text-xs font-semibold leading-snug">
                <CheckCircle2 aria-hidden="true" className="h-4 w-4 shrink-0" />
                <span>{t('onboarding.batteryShort')}</span>
              </div>
            ) : (
              <button
                type="button"
                onClick={() => {
                  if (hasValidLocation && settings.madhab !== null) {
                    updateSettings(settings);
                  }
                  void openBatteryOptimizationSettings()
                    .then(() => refreshReliability(true))
                    .catch(() => {});
                }}
                className="flex h-auto min-h-11 items-center justify-center gap-1.5 rounded-xl border border-border bg-background/40 px-2.5 py-2 text-center text-xs font-medium leading-snug text-foreground transition-colors hover:bg-muted/60 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring">
                <Clock aria-hidden="true" className="h-3.5 w-3.5 shrink-0 text-primary" />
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
                  void requestNotificationPermission()
                    .then(async (granted) => {
                      if (granted) {
                        await writeLiveUpdateEnabled(true).catch(() => {});
                      }
                    })
                    .then(() => refreshReliability(false))
                    .catch(() => {});
                }}
                className="flex h-auto min-h-11 items-center justify-center gap-1.5 rounded-xl border border-border bg-background/40 px-2.5 py-2 text-center text-xs font-medium leading-snug text-foreground transition-colors hover:bg-muted/60 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring">
                <Bell aria-hidden="true" className="h-3.5 w-3.5 shrink-0 text-primary" />
                <span>{t('onboarding.liveBarShort')}</span>
              </button>
            )}
          </div>
        </section>
      )}
    </OnboardingPageLayout>
  );
}
