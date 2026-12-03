import { cn } from '@/lib/utils';
import { ReactNode } from 'react';

interface OnboardingStepHeaderProps {
  title: string;
  description?: string;
  action?: ReactNode;
  align?: 'start' | 'center';
}

export function OnboardingStepHeader({
  title,
  description,
  action,
  align = 'start',
}: OnboardingStepHeaderProps) {
  return (
    <div
      className={cn(
        'space-y-2',
        align === 'center' ? 'text-center' : 'text-start',
      )}>
      <h1 className="text-2xl font-bold tracking-tight text-foreground">
        {title}
      </h1>
      {description ? (
        <p className="text-sm leading-relaxed text-muted-foreground">
          {description}
        </p>
      ) : null}
      {action ? (
        <div
          className={cn(
            'pt-0.5',
            align === 'center' ? 'flex justify-center' : 'flex flex-wrap gap-2',
          )}>
          {action}
        </div>
      ) : null}
    </div>
  );
}
