import { LabeledInputField } from '@/components/form/labeled-input-field';
import { CitySearchInput } from '@/components/location/city-search-input';
import { LocationStatusAlert } from '@/components/location/location-status-alert';
import {
  OnboardingInfoPanel,
  OnboardingInfoPill,
  SolarLatitudeDiagram,
} from '@/components/onboarding/onboarding-disclosure';
import { OnboardingPageLayout } from '@/components/onboarding/onboarding-page-layout';
import { OnboardingStepHeader } from '@/components/onboarding/onboarding-step-header';
import { Button } from '@/components/ui/button';
import { DEFAULT_PRAYER_ADJUSTMENTS } from '@/constants/default-settings';
import { createDefaultIqamaSettings, effectiveIqamaSettings, extractLegacyJamaahTimes } from '@/utils/iqama-utils';
import { useApp } from '@/contexts/app-context';
import { useTranslation } from '@/contexts/translation-context';
import { useLocationDetection } from '@/hooks/use-location-detection';
import { recommendPrayerPreset } from '@/utils/prayer-preset-recommender';
import { CheckCircle2, ChevronDown, Compass, Loader2, MapPin } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';

export default function LocationSetupPage() {
  const navigate = useNavigate();
  const { t } = useTranslation();
  const { settings: appSettings, updateSettings } = useApp();

  const hasSavedLocation =
    typeof appSettings.latitude === 'number' &&
    Number.isFinite(appSettings.latitude) &&
    typeof appSettings.longitude === 'number' &&
    Number.isFinite(appSettings.longitude) &&
    Boolean(appSettings.city?.trim()) &&
    !(
      appSettings.city === 'Makkah' &&
      appSettings.country === 'Saudi Arabia' &&
      !appSettings.onboardingComplete
    );

  const [location, setLocation] = useState({
    city: hasSavedLocation ? appSettings.city ?? '' : '',
    country: hasSavedLocation ? appSettings.country ?? '' : '',
    countryCode: hasSavedLocation ? appSettings.countryCode ?? '' : '',
    latitude: hasSavedLocation ? String(appSettings.latitude) : '',
    longitude: hasSavedLocation ? String(appSettings.longitude) : '',
  });
  const [showManual, setShowManual] = useState(false);
  const [whyOpen, setWhyOpen] = useState(false);
  const [whySeen, setWhySeen] = useState(false);

  const { detect, cancel, isDetecting, status } = useLocationDetection(
    (result) => {
      setLocation({
        city: result.city,
        country: result.country,
        countryCode: result.countryCode ?? '',
        latitude: String(result.latitude),
        longitude: String(result.longitude),
      });
    },
  );

  const latitude =
    location.latitude.trim() === '' ? NaN : Number(location.latitude);
  const longitude =
    location.longitude.trim() === '' ? NaN : Number(location.longitude);
  const valid =
    Number.isFinite(latitude) &&
    latitude >= -90 &&
    latitude <= 90 &&
    Number.isFinite(longitude) &&
    longitude >= -180 &&
    longitude <= 180;

  const changeLocation = (
    key: 'city' | 'latitude' | 'longitude',
    value: string,
  ) => {
    cancel();
    setLocation((previous) => ({
      ...previous,
      ...(key === 'latitude' || key === 'longitude'
        ? { country: '', countryCode: '' }
        : {}),
      [key]: value,
    }));
  };

  const handleContinue = () => {
    if (!valid || !location.city.trim()) return;
    cancel();
    const preset = recommendPrayerPreset({
      countryCode: location.countryCode,
      country: location.country,
    });
    const preservedIqama = appSettings.iqama
      ? effectiveIqamaSettings(appSettings)
      : createDefaultIqamaSettings();
    if (
      updateSettings({
        latitude,
        longitude,
        city: location.city.trim(),
        country: location.country.trim(),
        countryCode: preset.regionCode ?? location.countryCode,
        autoMethod: true,
        method: preset.method,
        madhab: preset.madhab,
        timeFormat: 'system',
        iqama: preservedIqama,
        jamaahTimes: extractLegacyJamaahTimes(preservedIqama),
        prayerAdjustments: { ...DEFAULT_PRAYER_ADJUSTMENTS },
        suhoorAdjustment: 0,
        iftarAdjustment: 0,
        hijriAdjustment: 0,
        hijriDateChangeAtMaghrib: true,
        manualLocation: true,
      })
    ) {
      navigate('/onboarding/settings');
    }
  };

  return (
    <OnboardingPageLayout
      currentStep={2}
      centerContent
      onBack={() => navigate('/onboarding/welcome')}
      footer={
        <Button
          onClick={handleContinue}
          size="lg"
          className="onboarding-cta min-h-12 w-full rounded-xl text-base font-semibold"
          disabled={!location.city.trim() || !valid}>
          {t('onboarding.continue')}
        </Button>
      }>
      <div className="space-y-3">
        <OnboardingStepHeader
          title={t('onboarding.setLocation')}
          description={t('onboarding.setLocationDesc')}
          action={
            <OnboardingInfoPill
              panelId="location-why-note"
              label={t('onboarding.pillWhyCoordinates')}
              icon={<Compass className="h-3.5 w-3.5" />}
              open={whyOpen}
              hintPulse={!whySeen}
              onToggle={() => {
                setWhySeen(true);
                setWhyOpen((prev) => !prev);
              }}
            />
          }
        />

        {whyOpen && (
          <OnboardingInfoPanel
            id="location-why-note"
            title={t('onboarding.pillWhyCoordinates')}
            closeLabel={t('common.close')}
            onClose={() => setWhyOpen(false)}>
            <SolarLatitudeDiagram
              dawnLabel={t('onboarding.diagramDawn')}
              noonLabel={t('onboarding.diagramNoon')}
              sunsetLabel={t('onboarding.diagramSunset')}
            />
            <p>{t('onboarding.locationWhyBody1')}</p>
            <p>{t('onboarding.locationWhyBody2')}</p>
          </OnboardingInfoPanel>
        )}
      </div>

      {/* Whisper-Soft Sheet */}
      <section
        aria-label={t('onboarding.setLocation')}
        className="onboarding-sheet space-y-4 rounded-2xl bg-card p-5">
        <Button
          type="button"
          onClick={detect}
          disabled={isDetecting}
          size="lg"
          className="onboarding-cta min-h-12 w-full rounded-xl font-semibold">
          {isDetecting ? (
            <>
              <Loader2 aria-hidden="true" className="me-2 h-4 w-4 animate-spin" />
              <span>{t('onboarding.detecting')}</span>
            </>
          ) : (
            <>
              <MapPin aria-hidden="true" className="me-2 h-4 w-4" />
              <span>{t('onboarding.autoDetect')}</span>
            </>
          )}
        </Button>

        <LocationStatusAlert status={status} mode="onboarding" />

        <CitySearchInput
          onSelect={(selected) => {
            cancel();
            setLocation({
              city: selected.city,
              country: selected.country,
              countryCode: selected.countryCode ?? '',
              latitude: String(selected.latitude),
              longitude: String(selected.longitude),
            });
          }}
        />

        {valid && location.city.trim() && (
          <div className="flex items-start gap-2.5 border-t border-border/60 pt-3.5">
            <CheckCircle2
              aria-hidden="true"
              className="mt-0.5 h-4 w-4 shrink-0 text-primary"
            />
            <div className="min-w-0 flex-1 space-y-0.5">
              <p className="text-xs font-medium text-muted-foreground">
                {t('onboarding.selectedLocationCard')}
              </p>
              <p className="truncate text-sm font-semibold text-foreground">
                <bdi>
                  {location.country
                    ? `${location.city}, ${location.country}`
                    : location.city}
                </bdi>
              </p>
              <p
                dir="ltr"
                className="text-xs tabular-nums text-muted-foreground">
                {latitude.toFixed(4)}, {longitude.toFixed(4)}
              </p>
            </div>
          </div>
        )}

        <div className="border-t border-border/60 pt-1">
          <button
            type="button"
            onClick={() => setShowManual((prev) => !prev)}
            aria-expanded={showManual}
            className="flex min-h-11 w-full items-center justify-between gap-2 rounded-lg py-1.5 text-xs font-medium text-muted-foreground transition-colors hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring">
            <span>{t('settings.manualCoordinatesToggle')}</span>
            <ChevronDown
              aria-hidden="true"
              className={`h-4 w-4 transition-transform duration-150 ${
                showManual ? 'rotate-180' : ''
              }`}
            />
          </button>

          {showManual && (
            <div className="space-y-3 pb-1 pt-2">
              <LabeledInputField
                id="location-name"
                label={t('onboarding.locationName')}
                placeholder={t('onboarding.locationPlaceholder')}
                value={location.city}
                onChange={(value) => changeLocation('city', value)}
                containerClassName="space-y-1.5"
                inputClassName="min-h-11 bg-background"
              />

              <div className="grid grid-cols-[repeat(auto-fit,minmax(8.5rem,1fr))] gap-3">
                <LabeledInputField
                  id="latitude"
                  type="number"
                  step="0.0001"
                  label={t('onboarding.latitude')}
                  placeholder={t('onboarding.latitudePlaceholder')}
                  value={location.latitude}
                  onChange={(value) => changeLocation('latitude', value)}
                  min={-90}
                  max={90}
                  required
                  containerClassName="min-w-0 space-y-1.5"
                  inputClassName="min-h-11 bg-background"
                />

                <LabeledInputField
                  id="longitude"
                  type="number"
                  step="0.0001"
                  label={t('onboarding.longitude')}
                  placeholder={t('onboarding.longitudePlaceholder')}
                  value={location.longitude}
                  onChange={(value) => changeLocation('longitude', value)}
                  min={-180}
                  max={180}
                  required
                  containerClassName="min-w-0 space-y-1.5"
                  inputClassName="min-h-11 bg-background"
                />
              </div>
            </div>
          )}
        </div>
      </section>
    </OnboardingPageLayout>
  );
}
