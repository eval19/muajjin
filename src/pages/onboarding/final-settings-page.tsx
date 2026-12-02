import { CalculationMethodSelect } from '@/components/calculation-method-select';
import { MadhabSelector } from '@/components/madhab-selector';
import { MizanWidgetCardCta } from '@/components/mizan-widget-card-cta';
import { OnboardingPageLayout } from '@/components/onboarding/onboarding-page-layout';
import { OnboardingStepHeader } from '@/components/onboarding/onboarding-step-header';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { Label } from '@/components/ui/label';
import { Switch } from '@/components/ui/switch';
import { useApp } from '@/contexts/app-context';
import { useTranslation } from '@/contexts/translation-context';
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
import { recommendPrayerPreset } from '@/utils/prayer-preset-recommender';
import { derivePrayerDay, formatTime, getNextSalat } from '@/utils/time-utils';
import { App } from '@capacitor/app';
import { Capacitor } from '@capacitor/core';
import { Bell, CalendarDays, CheckCircle2, Clock, Scale, Sparkles } from 'lucide-react';
import { useTheme } from 'next-themes';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';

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

  const { method, madhab, autoMethod, latitude, longitude, country, countryCode } = appSettings;
  const [settings, setSettings] = useState<Pick<UserSettings, 'method' | 'madhab' | 'autoMethod'>>({
    method,
    madhab,
    autoMethod,
  });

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

  const refreshReliability = useCallback(async (fromResume = false) => {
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
  }, [nativeAndroid]);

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

  const isReadyToFinish = settings.madhab !== null && hasValidLocation;

  const handlePinWidget = useCallback(async () => {
    if (!nativeAndroid || pinning) return;
    setPinning(true);
    try {
      if (hasValidLocation && settings.madhab !== null) {
        updateSettings(settings);
        const mergedSettings: UserSettings = { ...appSettings, ...settings };
        const widgetTheme = theme === 'light' || theme === 'dark' ? theme : 'system';
        const presentation = buildWidgetPresentation(
          mergedSettings,
          t,
          activeTranslation?.meta.languageCode ?? 'en',
          direction,
          widgetTheme,
        );
        await syncPrayerTimesToWidget({ settings: mergedSettings, presentation }).catch(() => {});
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

  return (
    <OnboardingPageLayout
      currentStep={3}
      onBack={() => navigate('/onboarding/location')}>
      <OnboardingStepHeader
        title={t('onboarding.confirmPrayerTimesTitle')}
        description={t('onboarding.confirmPrayerTimesDesc')}
        icon={<CalendarDays className="h-10 w-10 text-primary" />}
      />

      <Card className="shadow-lg">
        <CardContent className="space-y-5 p-5">
          {/* Recommendation Badge + Auto-Select Toggle */}
          <div className="space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2 text-sm font-semibold">
                <CalendarDays className="h-4 w-4 text-primary" />
                <Label>{t('settings.calculationMethod')}</Label>
              </div>
              {settings.method === recommendation.method && (
                <span className="inline-flex items-center gap-1 rounded-full bg-primary/10 px-2.5 py-0.5 text-xs font-medium text-primary">
                  <Sparkles className="h-3 w-3" />
                  <bdi>{recommendedBadgeText}</bdi>
                </span>
              )}
            </div>

            <div className="flex items-center justify-between gap-3 rounded-lg border border-border bg-muted/30 px-3 py-2.5">
              <div className="min-w-0">
                <p className="text-sm font-medium">{t('settings.autoCalculationMethod')}</p>
                <p className="text-xs text-muted-foreground">
                  {t('settings.autoCalculationMethodDesc')}
                </p>
              </div>
              <Switch
                aria-label={t('settings.autoCalculationMethod')}
                checked={settings.autoMethod}
                onCheckedChange={handleAutoToggle}
                className="shrink-0"
              />
            </div>

            <CalculationMethodSelect
              value={settings.method}
              onChange={(value) =>
                setSettings((prev) => ({ ...prev, method: value, autoMethod: false }))
              }
              triggerClassName="w-full bg-card"
            />
          </div>

          {/* Madhab Selection */}
          <div className="space-y-2.5">
            <div className="flex items-center gap-2 text-sm font-semibold">
              <Scale className="h-4 w-4 text-primary" />
              <Label>{t('settings.madhab')}</Label>
            </div>
            <p className="text-xs text-muted-foreground">
              {t('settings.madhabDesc')}
            </p>
            <MadhabSelector
              value={settings.madhab}
              onChange={(value) => setSettings((prev) => ({ ...prev, madhab: value }))}
            />
          </div>

          {/* Today's 5-Prayer Live Preview Strip */}
          <div className="space-y-2 border-t border-border pt-4">
            <p className="text-xs font-semibold uppercase tracking-wide text-muted-foreground">
              {t('onboarding.todaysPreview')}
            </p>
            {previewTimes ? (
              <div className="grid grid-cols-[repeat(auto-fit,minmax(4.2rem,1fr))] gap-2">
                {(
                  [
                    ['Fajr', previewTimes.Fajr],
                    ['Dhuhr', previewTimes.Dhuhr],
                    ['Asr', previewTimes.Asr],
                    ['Maghrib', previewTimes.Maghrib],
                    ['Isha', previewTimes.Isha],
                  ] as const
                ).map(([prayer, time]) => (
                  <div
                    key={prayer}
                    className="rounded-lg border border-border bg-muted/40 px-2 py-2 text-center">
                    <p className="truncate text-[11px] font-medium text-muted-foreground">
                      {getSalatName(prayer)}
                    </p>
                    <p className="mt-0.5 text-xs font-semibold tabular-nums text-foreground">
                      <bdi dir="ltr">{formatTime(time, appSettings.timeFormat, t)}</bdi>
                    </p>
                  </div>
                ))}
              </div>
            ) : (
              <p className="rounded-lg border border-destructive/30 bg-destructive/10 p-3 text-xs text-destructive">
                {t('errors.prayerCalculationUnavailable')}
              </p>
            )}
          </div>
        </CardContent>
      </Card>

      {/* Mizan Widget Launchpad + 1-Tap Reliability Controls */}
      {nativeAndroid && (
        <Card className="border-primary/30 shadow-md">
          <CardContent className="space-y-3.5 p-5">
            <div className="space-y-1">
              <p className="text-sm font-semibold">
                {t('onboarding.widgetLaunchpadTitle')}
              </p>
              <p className="text-xs text-muted-foreground">
                {t('onboarding.widgetLaunchpadDesc')}
              </p>
            </div>

            <MizanWidgetCardCta
              prayerName={widgetSample?.prayerName}
              clockText={widgetSample?.clockText}
              countdownText={widgetSample?.countdownText}
              widgetsPresent={widgetsPresent}
              pinSupported={reliability?.pinSupported}
              pinning={pinning}
              showFallbackHint={showPinHint}
              onPinWidget={() => void handlePinWidget()}
            />

            <div className="space-y-2 border-t border-border pt-3">
              <p className="text-xs text-muted-foreground">
                {t('onboarding.optionalPermissionsDesc')}
              </p>

              {widgetBackgroundReady ? (
                <div className="flex items-center gap-2 rounded-lg bg-green-500/10 px-3 py-2 text-xs font-medium text-green-700 dark:text-green-400">
                  <CheckCircle2 className="h-4 w-4 shrink-0" />
                  <span>{t('onboarding.oneTapWidgetAllowed')}</span>
                </div>
              ) : (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="w-full justify-start gap-2"
                  onClick={() => {
                    void openBatteryOptimizationSettings()
                      .then(() => refreshReliability(true))
                      .catch(() => {});
                  }}>
                  <Clock className="h-4 w-4 shrink-0 text-primary" />
                  <span className="truncate">{t('onboarding.oneTapWidgetAllow')}</span>
                </Button>
              )}

              {notificationsReady ? (
                <div className="flex items-center gap-2 rounded-lg bg-green-500/10 px-3 py-2 text-xs font-medium text-green-700 dark:text-green-400">
                  <CheckCircle2 className="h-4 w-4 shrink-0" />
                  <span>{t('onboarding.oneTapNotificationAllowed')}</span>
                </div>
              ) : (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="w-full justify-start gap-2"
                  onClick={() => {
                    void requestNotificationPermission()
                      .then(async (granted) => {
                        if (granted) {
                          await writeLiveUpdateEnabled(true).catch(() => {});
                        }
                      })
                      .then(() => refreshReliability(false))
                      .catch(() => {});
                  }}>
                  <Bell className="h-4 w-4 shrink-0 text-primary" />
                  <span className="truncate">{t('onboarding.oneTapNotificationAllow')}</span>
                </Button>
              )}
            </div>
          </CardContent>
        </Card>
      )}

      {/* Primary Finish CTA (Never Blocked by Permissions) */}
      <Button
        onClick={handleFinish}
        size="lg"
        className="w-full"
        disabled={!isReadyToFinish}>
        {settings.madhab === null || !hasValidLocation
          ? t('onboarding.madhabRequired')
          : t('onboarding.finishSetup')}
      </Button>
    </OnboardingPageLayout>
  );
}
