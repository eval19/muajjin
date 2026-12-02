import { OnboardingPageLayout } from '@/components/onboarding/onboarding-page-layout';
import { OnboardingStepHeader } from '@/components/onboarding/onboarding-step-header';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { Label } from '@/components/ui/label';
import { SelectionButtonGroup } from '@/components/ui/selection-button-group';
import { useTranslation } from '@/contexts/translation-context';
import { Calendar, Globe, MapPin, Moon, Sunrise } from 'lucide-react';
import { useNavigate } from 'react-router-dom';

export default function WelcomePage() {
  const navigate = useNavigate();
  const { t, activeTranslation, setActiveTranslation } = useTranslation();

  const features = [
    {
      icon: Calendar,
      iconColor: 'text-blue-500',
      iconBg: 'bg-blue-500/10',
      title: t('onboarding.salatTimesFeature'),
      description: t('onboarding.salatTimesDesc'),
    },
    {
      icon: Sunrise,
      iconColor: 'text-orange-500',
      iconBg: 'bg-orange-500/10',
      title: t('onboarding.saumFeature'),
      description: t('onboarding.saumDesc'),
    },
    {
      icon: Moon,
      iconColor: 'text-purple-500',
      iconBg: 'bg-purple-500/10',
      title: t('onboarding.hijriFeature'),
      description: t('onboarding.hijriDesc'),
    },
    {
      icon: MapPin,
      iconColor: 'text-primary',
      iconBg: 'bg-primary/10',
      title: t('onboarding.gpsFeature'),
      description: t('onboarding.gpsDesc'),
    },
  ];

  const activeLanguageValue = activeTranslation?.id ?? 'en';

  return (
    <OnboardingPageLayout currentStep={1}>
      {/* App Logo */}
      <div className="flex justify-center">
        <div className="mx-auto flex h-20 w-20 items-center justify-center">
          <img
            src="/icon.png"
            alt={t('aboutPage.appName')}
            className="h-full w-full object-contain"
          />
        </div>
      </div>

      <OnboardingStepHeader
        title={t('onboarding.welcome')}
        description={t('onboarding.privacyTagline')}
      />

      {/* 1-Tap Language Pills */}
      <div className="space-y-2.5">
        <div className="flex items-center gap-2 text-sm font-semibold">
          <Globe className="h-4 w-4 text-primary" />
          <Label>{t('onboarding.chooseLanguage')}</Label>
        </div>
        <SelectionButtonGroup
          value={
            activeLanguageValue === 'ar' || activeLanguageValue === 'bn'
              ? activeLanguageValue
              : 'en'
          }
          onChange={(lang) => setActiveTranslation(lang === 'en' ? null : lang)}
          options={[
            { value: 'en', label: <bdi dir="ltr">English</bdi> },
            { value: 'ar', label: <bdi dir="rtl">العربية</bdi> },
            { value: 'bn', label: <bdi dir="ltr">বাংলা</bdi> },
          ]}
        />
      </div>

      {/* Highlights Card */}
      <Card className="shadow-lg">
        <CardContent className="p-5">
          <div className="grid grid-cols-2 gap-4">
            {features.map((feature, index) => {
              const Icon = feature.icon;
              return (
                <div key={index} className="min-w-0 space-y-1.5 break-words text-center">
                  <div
                    className={`mx-auto h-11 w-11 rounded-xl ${feature.iconBg} flex items-center justify-center`}>
                    <Icon className={`h-5 w-5 ${feature.iconColor}`} />
                  </div>
                  <h3 className="text-sm font-semibold">{feature.title}</h3>
                  <p className="text-xs text-muted-foreground">
                    {feature.description}
                  </p>
                </div>
              );
            })}
          </div>
        </CardContent>
      </Card>

      {/* Get Started Button (preserve history so Back returns here) */}
      <Button
        onClick={() => navigate('/onboarding/location')}
        size="lg"
        className="w-full">
        {t('onboarding.getStarted')}
      </Button>
    </OnboardingPageLayout>
  );
}
