import { Button } from '@/components/ui/button';
import { useTranslation } from '@/contexts/translation-context';
import { cn } from '@/lib/utils';
import { ArrowLeft } from 'lucide-react';
import { ReactNode } from 'react';

interface OnboardingPageLayoutProps {
  children: ReactNode;
  footer?: ReactNode;
  currentStep: number;
  totalSteps?: number;
  onBack?: () => void;
  centerContent?: boolean;
}

export function OnboardingPageLayout({
  children,
  footer,
  currentStep,
  totalSteps = 3,
  onBack,
  centerContent = false,
}: OnboardingPageLayoutProps) {
  const { t } = useTranslation();
  const stepText = t('onboarding.stepIndicator', {
    current: currentStep,
    total: totalSteps,
  });

  return (
    <div className="onboarding-shell flex flex-col bg-background text-foreground">
      <div className="mx-auto flex w-full max-w-md flex-1 flex-col px-5">
        <header className="flex min-h-11 items-center justify-between gap-3 pb-2">
          {currentStep > 1 && onBack ? (
            <Button
              type="button"
              variant="ghost"
              size="sm"
              onClick={onBack}
              className="-ms-2 min-h-11 gap-1.5 px-2.5 text-muted-foreground hover:text-foreground">
              <ArrowLeft aria-hidden="true" className="h-4 w-4 rtl:rotate-180" />
              <span>{t('common.back')}</span>
            </Button>
          ) : null}

          <div
            role="progressbar"
            aria-valuenow={currentStep}
            aria-valuemin={1}
            aria-valuemax={totalSteps}
            aria-label={stepText}
            className="ms-auto flex items-center gap-2.5">
            <span className="text-xs font-medium tabular-nums text-muted-foreground">
              {stepText}
            </span>
            <div aria-hidden="true" className="flex items-center gap-1.5">
              {Array.from({ length: totalSteps }).map((_, index) => {
                const filled = index < currentStep;
                const active = index + 1 === currentStep;
                return (
                  <span
                    key={index}
                    className={`h-1.5 rounded-full transition-colors ${
                      active
                        ? 'w-6 bg-primary'
                        : filled
                          ? 'w-3 bg-primary/45'
                          : 'w-3 bg-border'
                    }`}
                  />
                );
              })}
            </div>
          </div>
        </header>

        <main
          className={cn(
            'flex flex-1 flex-col gap-5 py-3',
            centerContent ? 'justify-center' : 'justify-start',
          )}>
          {children}
        </main>

        {footer ? <footer className="mt-auto pt-4">{footer}</footer> : null}
      </div>
    </div>
  );
}
