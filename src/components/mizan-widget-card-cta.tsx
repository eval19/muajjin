import { Button } from '@/components/ui/button';
import { useTranslation } from '@/contexts/translation-context';
import { CheckCircle2, LayoutGrid } from 'lucide-react';
import type { FC } from 'react';

interface MizanWidgetCardCtaProps {
  prayerName?: string;
  clockText?: string;
  countdownText?: string;
  widgetsPresent: boolean;
  pinSupported?: boolean;
  pinning?: boolean;
  showFallbackHint?: boolean;
  onPinWidget: () => void;
}

export const MizanWidgetCardCta: FC<MizanWidgetCardCtaProps> = ({
  prayerName,
  clockText,
  countdownText = '2:13:59',
  widgetsPresent,
  pinSupported,
  pinning = false,
  showFallbackHint = false,
  onPinWidget,
}) => {
  const { t, getSalatName } = useTranslation();
  const displayPrayer = prayerName || getSalatName('Asr');
  const displayLabel = `${displayPrayer} ${t('nativeWidget.in')}`;

  return (
    <div className="space-y-3">
      {/* Live Mizan Meridian Flood mini-preview */}
      <div
        aria-hidden="true"
        className="relative overflow-hidden rounded-[20px] border border-[#E3E9E5] bg-[#FCFDFC] px-4 py-3 shadow-xs dark:border-[#37423D] dark:bg-[#141A17]">
        <div className="pointer-events-none absolute inset-y-0 start-0 w-[38%] bg-[#E5F3EC] dark:bg-[#1A342B]" />
        <div className="pointer-events-none absolute inset-y-0 start-[38%] w-[1.5px] -translate-x-1/2 rtl:translate-x-1/2 bg-[#369679]/35" />
        <div className="pointer-events-none absolute top-0 start-[38%] h-[6px] w-[3px] -translate-x-1/2 rtl:translate-x-1/2 rounded-b-sm bg-[#369679]" />
        <div className="pointer-events-none absolute bottom-0 start-[38%] h-[6px] w-[3px] -translate-x-1/2 rtl:translate-x-1/2 rounded-t-sm bg-[#369679]" />

        <div className="relative z-10 flex items-center justify-between gap-2">
          <span className="truncate text-xs font-bold text-[#0B6E5B] dark:text-[#5FD3B5]">
            {displayLabel}
          </span>
          {clockText && (
            <span className="shrink-0 text-[11px] font-medium tabular-nums text-[#4B5A53] dark:text-[#B4C0BA]">
              <bdi dir="ltr">{clockText}</bdi>
            </span>
          )}
        </div>
        <div className="relative z-10 mt-1.5 text-start text-2xl font-bold leading-none tracking-tight tabular-nums text-[#14201B] dark:text-[#EEF3F0]">
          <bdi dir="ltr">{countdownText}</bdi>
        </div>
      </div>

      {widgetsPresent ? (
        <div className="flex items-center gap-2 rounded-lg bg-green-500/10 px-3 py-2 text-xs font-medium text-green-700 dark:text-green-400">
          <CheckCircle2 className="h-4 w-4 shrink-0" />
          <span>{t('onboarding.widgetAddedBadge')}</span>
        </div>
      ) : (
        <div className="space-y-1.5">
          <Button
            type="button"
            variant="default"
            size="sm"
            disabled={pinning}
            className="w-full justify-center gap-2"
            onClick={onPinWidget}>
            <LayoutGrid className="h-4 w-4 shrink-0" />
            <span className="truncate">{t('onboarding.addWidgetButton')}</span>
          </Button>
          {(showFallbackHint || pinSupported === false) && (
            <p className="text-[11px] leading-snug text-muted-foreground">
              {t('onboarding.addWidgetFallbackHint')}
            </p>
          )}
        </div>
      )}
    </div>
  );
};
