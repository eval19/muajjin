import { Button } from '@/components/ui/button';
import { useTranslation } from '@/contexts/translation-context';
import { ArrowLeft } from 'lucide-react';
import { ReactNode } from 'react';

interface OnboardingPageLayoutProps {
  children: ReactNode;
  currentStep: number;
  totalSteps?: number;
  onBack?: () => void;
}

export function OnboardingPageLayout({
  children,
  currentStep,
  totalSteps = 3,
  onBack,
}: OnboardingPageLayoutProps) {
  const { t } = useTranslation();

  return (
    <div className="min-h-screen bg-background">
      <div className="mx-auto max-w-md space-y-6 px-5 py-6">
        {currentStep > 1 && onBack && (
          <div className="flex items-center justify-between">
            <Button
              type="button"
              variant="ghost"
              size="sm"
              onClick={onBack}
              className="-ms-2 gap-1.5 text-muted-foreground hover:text-foreground">
              <ArrowLeft className="h-4 w-4 rtl:rotate-180" />
              <span>{t('common.back')}</span>
            </Button>
            <span className="text-xs font-medium text-muted-foreground">
              {t('onboarding.stepIndicator', {
                current: currentStep,
                total: totalSteps,
              })}
            </span>
          </div>
        )}
        {children}
      </div>

      <div className="mx-auto max-w-md px-5 py-4">
        <div className="flex justify-center gap-2">
          {Array.from({ length: totalSteps }).map((_, index) => (
            <div
              key={index}
              className={`h-2 w-2 rounded-full ${
                index < currentStep ? 'bg-primary' : 'bg-muted'
              }`}
            />
          ))}
        </div>
      </div>
    </div>
  );
}
