import { cn } from '@/lib/utils';
import { ChevronDown, X } from 'lucide-react';
import type { ReactNode } from 'react';

interface OnboardingInfoPillProps {
  label: string;
  open: boolean;
  panelId: string;
  onToggle: () => void;
  icon?: ReactNode;
  hintPulse?: boolean;
  className?: string;
}

/**
 * Compact Athar-inspired tappable discovery pill that toggles an inline explanation
 * panel without cluttering calm screens at rest.
 */
export function OnboardingInfoPill({
  label,
  open,
  panelId,
  onToggle,
  icon,
  hintPulse = false,
  className,
}: OnboardingInfoPillProps) {
  return (
    <button
      type="button"
      aria-expanded={open}
      aria-controls={panelId}
      onClick={onToggle}
      className={cn(
        'onboarding-pill onboarding-touch-y inline-flex min-h-8 items-center gap-1.5 rounded-full px-3 py-1.5 text-xs font-semibold leading-none transition-transform active:scale-95 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2',
        hintPulse && !open && 'onboarding-pill-hint',
        className,
      )}>
      {icon ? (
        <span aria-hidden="true" className="shrink-0">
          {icon}
        </span>
      ) : null}
      <span className="tabular-nums">
        <bdi>{label}</bdi>
      </span>
      <ChevronDown
        aria-hidden="true"
        className={cn(
          'h-3 w-3 shrink-0 opacity-75 transition-transform duration-150',
          open && 'rotate-180',
        )}
      />
    </button>
  );
}

interface OnboardingInfoPanelProps {
  id: string;
  title: string;
  closeLabel: string;
  onClose: () => void;
  children: ReactNode;
  className?: string;
}

/**
 * Soft elevated note card revealed directly beneath the control that opened it.
 */
export function OnboardingInfoPanel({
  id,
  title,
  closeLabel,
  onClose,
  children,
  className,
}: OnboardingInfoPanelProps) {
  return (
    <div
      id={id}
      role="note"
      className={cn(
        'onboarding-panel-reveal onboarding-panel rounded-xl px-4 py-3 text-start text-xs leading-relaxed text-muted-foreground',
        className,
      )}>
      <div className="mb-2 flex items-center justify-between gap-2">
        <span className="font-semibold text-foreground">{title}</span>
        <button
          type="button"
          onClick={onClose}
          aria-label={closeLabel}
          className="onboarding-touch-y -me-1.5 inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-full text-muted-foreground transition-colors hover:bg-background/60 hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring">
          <X aria-hidden="true" className="h-3.5 w-3.5" />
        </button>
      </div>
      <div className="space-y-2.5">{children}</div>
    </div>
  );
}

export function TwilightHorizonDiagram({
  dawnLabel,
  horizonLabel,
  duskLabel,
}: {
  dawnLabel: string;
  horizonLabel: string;
  duskLabel: string;
}) {
  return (
    <div
      aria-hidden="true"
      className="rounded-lg bg-background/50 px-3 py-2.5">
      <svg
        viewBox="0 0 260 72"
        className="mx-auto block h-14 w-full max-w-[240px] overflow-visible rtl:-scale-x-100"
        fill="none">
        <path
          d="M 42 40 Q 130 -4 218 40"
          stroke="currentColor"
          strokeOpacity="0.24"
          strokeWidth="1.5"
          strokeDasharray="3 3"
        />
        <path
          d="M 18 58 Q 30 48 42 40"
          className="stroke-primary"
          strokeWidth="2"
          strokeLinecap="round"
        />
        <path
          d="M 218 40 Q 230 48 242 58"
          className="text-[#9A4A00] dark:text-[#FBBF24]"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
        />
        <line
          x1="10"
          y1="40"
          x2="250"
          y2="40"
          stroke="currentColor"
          strokeOpacity="0.35"
          strokeWidth="1.5"
          strokeLinecap="round"
        />
        <circle
          cx="130"
          cy="17"
          r="3.5"
          className="fill-primary/25 stroke-primary"
          strokeWidth="1.5"
        />
        <circle cx="18" cy="58" r="3" className="fill-primary" />
        <circle
          cx="242"
          cy="58"
          r="3"
          className="text-[#9A4A00] dark:text-[#FBBF24]"
          fill="currentColor"
        />
      </svg>
      <div className="mt-1 flex items-center justify-between gap-2 text-[11px] font-medium">
        <span className="text-[#145C48] dark:text-[#86DEC2]">{dawnLabel}</span>
        <span className="text-muted-foreground">{horizonLabel}</span>
        <span className="text-[#8A530B] dark:text-[#FBBF24]">{duskLabel}</span>
      </div>
    </div>
  );
}

export function AsrShadowDiagram({
  standardLabel,
  hanafiLabel,
}: {
  standardLabel: string;
  hanafiLabel: string;
}) {
  return (
    <div
      aria-hidden="true"
      className="rounded-lg bg-background/50 px-3 py-2.5">
      <div className="grid grid-cols-2 gap-4">
        <div className="space-y-1">
          <svg
            viewBox="0 0 110 42"
            className="block h-10 w-full overflow-visible"
            fill="none">
            <line
              x1="10"
              y1="34"
              x2="100"
              y2="34"
              stroke="currentColor"
              strokeOpacity="0.25"
              strokeWidth="1.5"
            />
            <line
              x1="28"
              y1="10"
              x2="28"
              y2="34"
              stroke="currentColor"
              strokeOpacity="0.7"
              strokeWidth="2.5"
              strokeLinecap="round"
            />
            <line
              x1="28"
              y1="34"
              x2="56"
              y2="34"
              className="stroke-primary"
              strokeWidth="3"
              strokeLinecap="round"
            />
            <line
              x1="28"
              y1="10"
              x2="56"
              y2="34"
              className="stroke-primary"
              strokeOpacity="0.45"
              strokeWidth="1.25"
              strokeDasharray="2.5 2.5"
            />
          </svg>
          <p className="text-[11px] font-semibold text-[#145C48] dark:text-[#86DEC2]">
            {standardLabel}
          </p>
        </div>

        <div className="space-y-1">
          <svg
            viewBox="0 0 110 42"
            className="block h-10 w-full overflow-visible"
            fill="none">
            <line
              x1="8"
              y1="34"
              x2="104"
              y2="34"
              stroke="currentColor"
              strokeOpacity="0.25"
              strokeWidth="1.5"
            />
            <line
              x1="22"
              y1="10"
              x2="22"
              y2="34"
              stroke="currentColor"
              strokeOpacity="0.7"
              strokeWidth="2.5"
              strokeLinecap="round"
            />
            <line
              x1="22"
              y1="34"
              x2="80"
              y2="34"
              className="text-[#9A4A00] dark:text-[#FBBF24]"
              stroke="currentColor"
              strokeWidth="3"
              strokeLinecap="round"
            />
            <line
              x1="22"
              y1="10"
              x2="80"
              y2="34"
              className="text-[#9A4A00] dark:text-[#FBBF24]"
              stroke="currentColor"
              strokeOpacity="0.45"
              strokeWidth="1.25"
              strokeDasharray="2.5 2.5"
            />
          </svg>
          <p className="text-[11px] font-semibold text-[#8A530B] dark:text-[#FBBF24]">
            {hanafiLabel}
          </p>
        </div>
      </div>
    </div>
  );
}

export function SolarLatitudeDiagram({
  dawnLabel,
  noonLabel,
  sunsetLabel,
}: {
  dawnLabel: string;
  noonLabel: string;
  sunsetLabel: string;
}) {
  return (
    <div
      aria-hidden="true"
      className="rounded-lg bg-background/50 px-3 py-2.5">
      <svg
        viewBox="0 0 260 50"
        className="mx-auto block h-11 w-full max-w-[240px] overflow-visible rtl:-scale-x-100"
        fill="none">
        <line
          x1="12"
          y1="40"
          x2="248"
          y2="40"
          stroke="currentColor"
          strokeOpacity="0.25"
          strokeWidth="1.5"
          strokeLinecap="round"
        />
        <path
          d="M 28 40 Q 130 -2 232 40"
          className="stroke-primary"
          strokeWidth="2"
          strokeLinecap="round"
        />
        <circle cx="28" cy="40" r="3" className="fill-primary" />
        <circle
          cx="130"
          cy="19"
          r="3.5"
          className="text-[#9A4A00] dark:text-[#FBBF24]"
          fill="currentColor"
        />
        <circle
          cx="232"
          cy="40"
          r="3"
          className="text-[#9A4A00] dark:text-[#FBBF24]"
          fill="currentColor"
        />
      </svg>
      <div className="mt-1 flex items-center justify-between gap-2 text-[11px] font-medium text-muted-foreground">
        <span>{dawnLabel}</span>
        <span>{noonLabel}</span>
        <span>{sunsetLabel}</span>
      </div>
    </div>
  );
}
