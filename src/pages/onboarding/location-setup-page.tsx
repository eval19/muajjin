import { LabeledInputField } from '@/components/form/labeled-input-field';
import { CitySearchInput } from '@/components/location/city-search-input';
import { LocationAutoDetectButton } from '@/components/location/location-auto-detect-button';
import { LocationStatusAlert } from '@/components/location/location-status-alert';
import { OnboardingPageLayout } from '@/components/onboarding/onboarding-page-layout';
import { OnboardingStepHeader } from '@/components/onboarding/onboarding-step-header';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { DEFAULT_PRAYER_ADJUSTMENTS } from '@/constants/default-settings';
import { useApp } from '@/contexts/app-context';
import { useTranslation } from '@/contexts/translation-context';
import { useLocationDetection } from '@/hooks/use-location-detection';
import { recommendPrayerPreset } from '@/utils/prayer-preset-recommender';
import { CheckCircle2, ChevronDown, MapPin } from 'lucide-react';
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
    !(appSettings.city === 'Makkah' && appSettings.country === 'Saudi Arabia' && !appSettings.onboardingComplete);

  const [location, setLocation] = useState({
    city: hasSavedLocation ? appSettings.city ?? '' : '',
    country: hasSavedLocation ? appSettings.country ?? '' : '',
    countryCode: hasSavedLocation ? appSettings.countryCode ?? '' : '',
    latitude: hasSavedLocation ? String(appSettings.latitude) : '',
    longitude: hasSavedLocation ? String(appSettings.longitude) : '',
  });
  const [showManual, setShowManual] = useState(false);

  const { detect, cancel, isDetecting, status } = useLocationDetection((result) => {
    setLocation({
      city: result.city,
      country: result.country,
      countryCode: result.countryCode ?? '',
      latitude: String(result.latitude),
      longitude: String(result.longitude),
    });
  });

  const latitude = location.latitude.trim() === '' ? NaN : Number(location.latitude);
  const longitude = location.longitude.trim() === '' ? NaN : Number(location.longitude);
  const valid =
    Number.isFinite(latitude) &&
    latitude >= -90 &&
    latitude <= 90 &&
    Number.isFinite(longitude) &&
    longitude >= -180 &&
    longitude <= 180;

  const changeLocation = (key: 'city' | 'latitude' | 'longitude', value: string) => {
    cancel();
    setLocation((previous) => ({
      ...previous,
      ...(key === 'latitude' || key === 'longitude' ? { country: '', countryCode: '' } : {}),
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
        jamaahTimes: {},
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
      onBack={() => navigate('/onboarding/welcome')}>
      <OnboardingStepHeader
        title={t('onboarding.setLocation')}
        description={t('onboarding.setLocationDesc')}
        icon={<MapPin className="h-10 w-10 text-primary" />}
      />

      <Card className="shadow-lg">
        <CardContent className="space-y-4 p-5">
          {/* Primary Hero CTA: 1-Tap GPS / IP Detection */}
          <LocationAutoDetectButton
            variant="default"
            isDetecting={isDetecting}
            onClick={detect}
          />

          <LocationStatusAlert status={status} mode="onboarding" />

          {/* City Search (Nominatim online + built-in offline fallback) */}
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

          {/* Selected Location Confirmation Card */}
          {valid && location.city.trim() && (
            <div className="flex items-start gap-2.5 rounded-lg border border-primary/25 bg-primary/5 p-3">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-primary" />
              <div className="min-w-0 flex-1 space-y-0.5">
                <p className="text-xs font-medium text-muted-foreground">
                  {t('onboarding.selectedLocationCard')}
                </p>
                <p className="truncate text-sm font-semibold">
                  <bdi>
                    {location.country
                      ? `${location.city}, ${location.country}`
                      : location.city}
                  </bdi>
                </p>
                <p
                  dir="ltr"
                  className="font-mono text-xs text-muted-foreground tabular-nums">
                  {latitude.toFixed(4)}, {longitude.toFixed(4)}
                </p>
              </div>
            </div>
          )}

          {/* Collapsible Manual Coordinate Entry */}
          <div className="border-t border-border pt-2">
            <button
              type="button"
              onClick={() => setShowManual((prev) => !prev)}
              aria-expanded={showManual}
              className="flex w-full items-center justify-between py-1.5 text-xs font-medium text-muted-foreground transition-colors hover:text-foreground">
              <span>{t('settings.manualCoordinatesToggle')}</span>
              <ChevronDown
                className={`h-4 w-4 transition-transform ${showManual ? 'rotate-180' : ''}`}
              />
            </button>

            {showManual && (
              <div className="mt-3 space-y-3">
                <LabeledInputField
                  id="location-name"
                  label={t('onboarding.locationName')}
                  placeholder={t('onboarding.locationPlaceholder')}
                  value={location.city}
                  onChange={(value) => changeLocation('city', value)}
                  containerClassName="space-y-1.5"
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
                  />
                </div>
              </div>
            )}
          </div>
        </CardContent>
      </Card>

      {/* Continue Button */}
      <Button
        onClick={handleContinue}
        size="lg"
        className="w-full"
        disabled={!location.city.trim() || !valid}>
        {t('onboarding.continue')}
      </Button>
    </OnboardingPageLayout>
  );
}
