import {
  OnboardingInfoPanel,
  OnboardingInfoPill,
} from '@/components/onboarding/onboarding-disclosure';
import { OnboardingPageLayout } from '@/components/onboarding/onboarding-page-layout';
import { Button } from '@/components/ui/button';
import { useTranslation } from '@/contexts/translation-context';
import { cn } from '@/lib/utils';
import { formatTime } from '@/utils/time-utils';
import { LayoutGrid, ShieldCheck } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';

type MizanStage = 'calm' | 'approaching' | 'urgent';
type WelcomeInfo = 'privacy' | 'widget' | null;

interface StageConfig {
  id: MizanStage;
  labelKey: string;
  countdown: string;
  percent: number;
  urgentDot: boolean;
  cardClass: string;
  floodClass: string;
  hairlineClass: string;
  capClass: string;
  labelTextClass: string;
  metaTextClass: string;
}

const MIZAN_STAGES: readonly StageConfig[] = [
  {
    id: 'calm',
    labelKey: 'onboarding.stageCalm',
    countdown: '1:42:18',
    percent: 38,
    urgentDot: false,
    cardClass: 'border-border bg-card dark:bg-[#172130]',
    floodClass: 'bg-[#E5F3EC] dark:bg-[#1F3A3D]',
    hairlineClass: 'bg-[#369679]/45',
    capClass: 'bg-[#369679]',
    labelTextClass: 'text-[#145C48] dark:text-[#86DEC2]',
    metaTextClass: 'text-[#3F4E49] dark:text-[#CBD5E1]',
  },
  {
    id: 'approaching',
    labelKey: 'onboarding.stageApproaching',
    countdown: '0:28:40',
    percent: 68,
    urgentDot: false,
    cardClass:
      'border-[#E3D9BA] bg-[#FCFDFC] dark:border-[#524423] dark:bg-[#1E232B]',
    floodClass: 'bg-[#F6ECD4] dark:bg-[#312A1C]',
    hairlineClass: 'bg-[#A67C06]/45',
    capClass: 'bg-[#8A530B] dark:bg-[#EAB308]',
    labelTextClass: 'text-[#7A4908] dark:text-[#FACC15]',
    metaTextClass: 'text-[#4B4437] dark:text-[#D1D5DB]',
  },
  {
    id: 'urgent',
    labelKey: 'onboarding.stageUrgent',
    countdown: '0:11:05',
    percent: 88,
    urgentDot: true,
    cardClass:
      'border-[#E8BC8E] bg-[#FFFBF5] dark:border-[#6B3D16] dark:bg-[#231D1A]',
    floodClass: 'bg-[#FDE8D4] dark:bg-[#3B2516]',
    hairlineClass: 'bg-[#D9550E]/45',
    capClass: 'bg-[#9A4A00] dark:bg-[#FB923C]',
    labelTextClass: 'text-[#8F4200] dark:text-[#FFB74D]',
    metaTextClass: 'text-[#574538] dark:text-[#E5E7EB]',
  },
];

export default function WelcomePage() {
  const navigate = useNavigate();
  const { t, getSalatName, activeTranslation, setActiveTranslation } =
    useTranslation();
  const [stageIndex, setStageIndex] = useState(0);
  const [activeInfo, setActiveInfo] = useState<WelcomeInfo>(null);
  const [infoDiscovered, setInfoDiscovered] = useState(false);

  const activeLanguageValue = activeTranslation?.id ?? 'en';
  const stage = MIZAN_STAGES[stageIndex] ?? MIZAN_STAGES[0];
  const specimenLabel = `${getSalatName('Asr')} ${t('nativeWidget.in')}`;
  const specimenClock = formatTime('15:45', '12h', t);

  const cycleStage = () => {
    setStageIndex((prev) => (prev + 1) % MIZAN_STAGES.length);
  };

  const toggleInfo = (panel: Exclude<WelcomeInfo, null>) => {
    setInfoDiscovered(true);
    setActiveInfo((prev) => (prev === panel ? null : panel));
  };

  return (
    <OnboardingPageLayout
      currentStep={1}
      centerContent
      footer={
        <Button
          onClick={() => navigate('/onboarding/location')}
          size="lg"
          className="onboarding-cta min-h-12 w-full rounded-xl text-base font-semibold">
          {t('onboarding.getStarted')}
        </Button>
      }>
      {/* Calm Centered Hero */}
      <div className="space-y-2.5 text-center">
        <img
          src="/icon.png"
          alt={t('aboutPage.appName')}
          width={56}
          height={56}
          className="mx-auto h-14 w-14 rounded-2xl object-contain"
        />
        <h1 className="text-3xl font-bold tracking-tight text-foreground">
          {t('onboarding.welcome')}
        </h1>
        <p className="mx-auto max-w-[32ch] text-sm leading-relaxed text-muted-foreground">
          {t('onboarding.heroTagline')}
        </p>
      </div>

      {/* Single Quiet Interactive Mizan Home-Screen Preview */}
      <div className="space-y-2.5">
        <button
          type="button"
          onClick={cycleStage}
          aria-label={`${specimenLabel} ${stage.countdown} (${t(stage.labelKey)}). ${t('onboarding.widgetTapHint')}`}
          className={cn(
            'relative block w-full overflow-hidden rounded-[22px] border px-4 py-3.5 text-start transition-colors duration-300 active:scale-[0.99] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2',
            stage.cardClass,
          )}>
          <div
            aria-hidden="true"
            style={{ width: `${stage.percent}%` }}
            className={cn(
              'pointer-events-none absolute inset-y-0 start-0 transition-[width,background-color] duration-300 ease-out',
              stage.floodClass,
            )}
          />
          <div
            aria-hidden="true"
            style={{ insetInlineStart: `${stage.percent}%` }}
            className={cn(
              'pointer-events-none absolute inset-y-0 w-[1.5px] ltr:-translate-x-1/2 rtl:translate-x-1/2 transition-[inset-inline-start,background-color] duration-300 ease-out',
              stage.hairlineClass,
            )}
          />
          <div
            aria-hidden="true"
            style={{ insetInlineStart: `${stage.percent}%` }}
            className={cn(
              'pointer-events-none absolute top-0 h-[6.5px] w-[3px] ltr:-translate-x-1/2 rtl:translate-x-1/2 rounded-b-sm transition-[inset-inline-start,background-color] duration-300 ease-out',
              stage.capClass,
            )}
          />
          <div
            aria-hidden="true"
            style={{ insetInlineStart: `${stage.percent}%` }}
            className={cn(
              'pointer-events-none absolute bottom-0 h-[6.5px] w-[3px] ltr:-translate-x-1/2 rtl:translate-x-1/2 rounded-t-sm transition-[inset-inline-start,background-color] duration-300 ease-out',
              stage.capClass,
            )}
          />

          <div className="relative z-10 flex items-center justify-between gap-2">
            <span
              className={cn(
                'inline-flex min-w-0 items-center gap-1.5 text-xs font-bold',
                stage.labelTextClass,
              )}>
              {stage.urgentDot ? (
                <span
                  aria-hidden="true"
                  className="h-1.5 w-1.5 shrink-0 rounded-full bg-[#8F4200] dark:bg-[#FFB74D]"
                />
              ) : null}
              <span className="truncate">{specimenLabel}</span>
            </span>
            <span
              className={cn(
                'shrink-0 text-[11px] font-medium tabular-nums',
                stage.metaTextClass,
              )}>
              <bdi dir="ltr">{specimenClock}</bdi>
            </span>
          </div>

          <div className="relative z-10 mt-1.5 flex items-baseline justify-between gap-2">
            <span className="text-[26px] font-bold leading-[1.05] tracking-tight tabular-nums text-[#14201B] dark:text-[#F8FAFC]">
              <bdi dir="ltr">{stage.countdown}</bdi>
            </span>
            <span
              className={cn(
                'text-[11px] font-medium opacity-85',
                stage.metaTextClass,
              )}>
              {t(stage.labelKey)} · {t('onboarding.widgetTapHint')}
            </span>
          </div>
        </button>

        {/* Quiet Athar Discovery Pills */}
        <div className="flex flex-wrap items-center justify-center gap-2 pt-0.5">
          <OnboardingInfoPill
            panelId="welcome-privacy-note"
            label={t('onboarding.pillOfflinePrivacy')}
            icon={<ShieldCheck className="h-3.5 w-3.5" />}
            open={activeInfo === 'privacy'}
            hintPulse={!infoDiscovered}
            onToggle={() => toggleInfo('privacy')}
          />
          <OnboardingInfoPill
            panelId="welcome-widget-note"
            label={t('onboarding.pillAboutWidget')}
            icon={<LayoutGrid className="h-3.5 w-3.5" />}
            open={activeInfo === 'widget'}
            onToggle={() => toggleInfo('widget')}
          />
        </div>

        {activeInfo === 'privacy' && (
          <OnboardingInfoPanel
            id="welcome-privacy-note"
            title={t('onboarding.pillOfflinePrivacy')}
            closeLabel={t('common.close')}
            onClose={() => setActiveInfo(null)}>
            <p>{t('onboarding.howItWorksBody1')}</p>
            <p>{t('onboarding.howItWorksBody2')}</p>
          </OnboardingInfoPanel>
        )}

        {activeInfo === 'widget' && (
          <OnboardingInfoPanel
            id="welcome-widget-note"
            title={t('onboarding.aboutWidgetTitle')}
            closeLabel={t('common.close')}
            onClose={() => setActiveInfo(null)}>
            <p>{t('onboarding.aboutWidgetBody')}</p>
          </OnboardingInfoPanel>
        )}
      </div>

      {/* Calm 1-Tap Language Pills */}
      <div className="space-y-2">
        <p className="text-center text-xs font-medium text-muted-foreground">
          {t('onboarding.chooseLanguage')}
        </p>
        <div
          role="group"
          aria-label={t('onboarding.chooseLanguage')}
          className="grid grid-cols-3 gap-2">
          {(
            [
              { value: 'en', label: <bdi dir="ltr">English</bdi> },
              { value: 'ar', label: <bdi dir="rtl">العربية</bdi> },
              { value: 'bn', label: <bdi dir="ltr">বাংলা</bdi> },
            ] as const
          ).map((option) => {
            const current =
              activeLanguageValue === 'ar' || activeLanguageValue === 'bn'
                ? activeLanguageValue
                : 'en';
            const selected = current === option.value;
            return (
              <button
                key={option.value}
                type="button"
                aria-pressed={selected}
                onClick={() =>
                  setActiveTranslation(
                    option.value === 'en' ? null : option.value,
                  )
                }
                className={cn(
                  'min-h-11 rounded-xl border px-2 text-sm transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2',
                  selected
                    ? 'onboarding-pill border-primary/40 font-semibold'
                    : 'border-transparent bg-muted/60 font-medium text-muted-foreground hover:text-foreground',
                )}>
                {option.label}
              </button>
            );
          })}
        </div>
      </div>
    </OnboardingPageLayout>
  );
}
