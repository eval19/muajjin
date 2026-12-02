import { CurrentPrayerContainer } from '@/components/current-prayer-container';
import { DateTimeContainer } from '@/components/date-time-container';
import { FastingTimesContainer } from '@/components/fasting-times-container';
import { MizanWidgetCardCta } from '@/components/mizan-widget-card-cta';
import { NextPrayerContainer } from '@/components/next-prayer-container';
import { PrayerTimesContainer } from '@/components/prayer-times-container';
import { ProhibitedTimesContainer } from '@/components/prohibited-times-container';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { DEFAULT_CONTAINER_ORDER } from '@/constants/default-settings';
import { useApp } from '@/contexts/app-context';
import { useTranslation } from '@/contexts/translation-context';
import { useLocalStorage } from '@/hooks/use-local-storage';
import { useLocalDate } from '@/hooks/use-visible-clock';
import {
  openBatteryOptimizationSettings,
  readWidgetReliability,
  requestPinPrayerWidget,
} from '@/services/widget-sync-service';
import type { WidgetReliability } from '@/services/widget-sync-service';
import { EContainerType } from '@/types/enums';
import { derivePrayerDay, formatTime, getNextSalat } from '@/utils/time-utils';
import { App } from '@capacitor/app';
import { Capacitor } from '@capacitor/core';
import { Clock, X } from 'lucide-react';
import { Fragment, useCallback, useEffect, useMemo, useRef, useState } from 'react';
import type { FC } from 'react';

// Default visible containers - all visible by default
const defaultVisibleContainers: Record<string, boolean> = {
  [EContainerType.DateTime]: true,
  [EContainerType.CurrentSalat]: true,
  [EContainerType.NextSalat]: true,
  [EContainerType.SalatTimes]: true,
  [EContainerType.ProhibitedTimes]: true,
  [EContainerType.SaumTimes]: true,
};

const HomeDashboardPage: FC = () => {
  const { t, mounted } = useTranslation();
  const { settings, bridgeFailed } = useApp();
  const date = useLocalDate();
  const [containerOrder] = useLocalStorage<string[]>(
    'muajjin-container-order',
    DEFAULT_CONTAINER_ORDER,
  );
  const [visibleContainers] = useLocalStorage<Record<string, boolean>>(
    'muajjin-visible-containers',
    defaultVisibleContainers,
  );
  const [bannerDismissed, setBannerDismissed] = useLocalStorage<boolean>(
    'muajjin-widget-banner-dismissed',
    false,
  );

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
      // Optional banner stays hidden if diagnostics cannot be read.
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

  const result = useMemo(() => {
    try {
      return { day: derivePrayerDay(date, settings, t), error: null };
    } catch (error) {
      return { day: null, error };
    }
  }, [date, settings, t]);

  const nextSalat = useMemo(() => {
    if (!result.day) return null;
    return getNextSalat(result.day.timeline, new Date());
  }, [result.day]);

  const handlePinWidget = useCallback(async () => {
    if (!nativeAndroid || pinning) return;
    setPinning(true);
    try {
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
  }, [nativeAndroid, pinning, refreshReliability]);

  const salatTimes = result.day?.prayers ?? [];
  const prohibitedTimes = result.day?.prohibitedTimes ?? [];

  // Render containers based on user order
  const renderContainers = () => {
    if (!result.day) return null;
    return (
      <Fragment>
        {containerOrder.map((containerId, index) => {
          // Skip rendering if container is not visible
          if (!visibleContainers[containerId]) {
            return null;
          }

          switch (containerId) {
            case EContainerType.DateTime:
              return (
                <div
                  key={containerId}
                  className="duration-500 animate-in fade-in slide-in-from-bottom-4"
                  style={{ animationDelay: `${index * 100}ms` }}>
                  <DateTimeContainer
                    date={date}
                    hijriAdjustment={settings.hijriAdjustment}
                    hijriDateChangeAtMaghrib={settings.hijriDateChangeAtMaghrib}
                    maghribTimestamp={result.day.maghribForHijri}
                    location={{
                      city: settings.city ?? '',
                      country: '',
                    }}
                    timeFormat={settings.timeFormat}
                  />
                </div>
              );
            case EContainerType.CurrentSalat:
              return (
                <div
                  key={containerId}
                  className="duration-500 animate-in fade-in slide-in-from-bottom-4"
                  style={{ animationDelay: `${index * 100}ms` }}>
                  <CurrentPrayerContainer
                    allPrayers={result.day.timeline}
                    timeFormat={settings.timeFormat}
                  />
                </div>
              );
            case EContainerType.NextSalat:
              return (
                <div
                  key={containerId}
                  className="duration-500 animate-in fade-in slide-in-from-bottom-4"
                  style={{ animationDelay: `${index * 100}ms` }}>
                  <NextPrayerContainer
                    allPrayers={result.day.timeline}
                    timeFormat={settings.timeFormat}
                  />
                </div>
              );
            case EContainerType.SalatTimes:
              return (
                <div
                  key={containerId}
                  className="duration-500 animate-in fade-in slide-in-from-bottom-4"
                  style={{ animationDelay: `${index * 100}ms` }}>
                  <PrayerTimesContainer
                    salats={salatTimes}
                    allPrayers={result.day.timeline}
                    timeFormat={settings.timeFormat}
                  />
                </div>
              );
            case EContainerType.ProhibitedTimes:
              return (
                <div
                  key={containerId}
                  className="duration-500 animate-in fade-in slide-in-from-bottom-4"
                  style={{ animationDelay: `${index * 100}ms` }}>
                  <ProhibitedTimesContainer
                    prohibitedTimes={prohibitedTimes}
                    timeline={result.day.prohibitedTimeline}
                    timeFormat={settings.timeFormat}
                  />
                </div>
              );
            case EContainerType.SaumTimes:
              return (
                <div
                  key={containerId}
                  className="duration-500 animate-in fade-in slide-in-from-bottom-4"
                  style={{ animationDelay: `${index * 100}ms` }}>
                  <FastingTimesContainer
                    suhoorTime={result.day.suhoorTime}
                    iftarTime={result.day.iftarTime}
                    events={result.day.fastingEvents}
                    timeFormat={settings.timeFormat}
                  />
                </div>
              );
            default:
              return null;
          }
        })}
      </Fragment>
    );
  };

  const showAddWidgetCard =
    nativeAndroid && !bannerDismissed && reliability && !reliability.widgetsPresent;
  const showReliabilityCard =
    nativeAndroid &&
    !bannerDismissed &&
    reliability &&
    reliability.widgetsPresent &&
    !reliability.batteryUnrestricted;

  return (
    <div className="min-h-screen bg-background">
      {/* Main Content */}
      <div className="mx-auto max-w-md space-y-6 px-5 py-6">
        {bridgeFailed && (
          <div role="alert" className="rounded-lg border border-destructive/50 p-4 text-destructive">
            {t('errors.widgetSyncFailed')}
          </div>
        )}

        {showAddWidgetCard && (
          <Card className="border-primary/30 shadow-sm">
            <CardContent className="space-y-3 p-4">
              <div className="flex items-start justify-between gap-2">
                <div className="space-y-0.5">
                  <p className="text-sm font-semibold">{t('home.widgetPromptTitle')}</p>
                  <p className="text-xs text-muted-foreground">{t('home.widgetPromptDesc')}</p>
                </div>
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  aria-label={t('home.dismissPrompt')}
                  className="h-7 w-7 shrink-0 text-muted-foreground"
                  onClick={() => setBannerDismissed(true)}>
                  <X className="h-4 w-4" />
                </Button>
              </div>
              <MizanWidgetCardCta
                prayerName={nextSalat?.name}
                clockText={nextSalat ? formatTime(nextSalat.start, settings.timeFormat, t) : undefined}
                widgetsPresent={false}
                pinSupported={reliability.pinSupported}
                pinning={pinning}
                showFallbackHint={showPinHint}
                onPinWidget={() => void handlePinWidget()}
              />
            </CardContent>
          </Card>
        )}

        {showReliabilityCard && (
          <Card className="border-amber-500/30 shadow-sm">
            <CardContent className="space-y-2.5 p-4">
              <div className="flex items-start justify-between gap-2">
                <div className="space-y-0.5">
                  <p className="text-sm font-semibold">{t('onboarding.batteryTitle')}</p>
                  <p className="text-xs text-muted-foreground">{t('onboarding.batteryDesc')}</p>
                </div>
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  aria-label={t('home.dismissPrompt')}
                  className="h-7 w-7 shrink-0 text-muted-foreground"
                  onClick={() => setBannerDismissed(true)}>
                  <X className="h-4 w-4" />
                </Button>
              </div>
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
                <span className="truncate">{t('settings.allowBackgroundOneTap')}</span>
              </Button>
            </CardContent>
          </Card>
        )}

        {!mounted ? (
          <div className="flex h-[60vh] animate-pulse flex-col items-center justify-center">
            <div className="flex flex-col items-center gap-4">
              <div
                className="h-12 w-12 animate-bounce rounded-full bg-secondary"
                style={{ animationDelay: '0ms' }}></div>
              <div
                className="h-4 w-32 rounded bg-secondary"
                style={{ animationDelay: '150ms' }}></div>
              <div
                className="h-3 w-24 rounded bg-secondary"
                style={{ animationDelay: '300ms' }}></div>
            </div>
          </div>
        ) : result.day ? (
          renderContainers()
        ) : (
          <div role="alert" className="rounded-lg border border-destructive/50 p-4 text-destructive">
            {t('errors.prayerCalculationUnavailable')}
          </div>
        )}
      </div>
    </div>
  );
};

export default HomeDashboardPage;
