import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { useTranslation } from '@/contexts/translation-context';
import { useEffect, useState } from 'react';
import type { FC } from 'react';

interface NumberAdjustmentControlProps {
  id: string;
  label: string;
  value: number;
  min: number;
  max: number;
  onChange: (value: number) => void;
}

export const NumberAdjustmentControl: FC<NumberAdjustmentControlProps> = ({
  id,
  label,
  value,
  min,
  max,
  onChange,
}) => {
  const { t } = useTranslation();
  const [draft, setDraft] = useState(String(value));

  useEffect(() => {
    setDraft(String(value));
  }, [value]);

  const commit = (raw: string) => {
    const parsed = Number.parseInt(raw, 10);
    if (!Number.isSafeInteger(parsed)) {
      setDraft(String(value));
      return;
    }
    const clamped = Math.max(min, Math.min(max, parsed));
    setDraft(String(clamped));
    if (clamped !== value) {
      onChange(clamped);
    }
  };

  return (
    <div className="flex items-center gap-3">
      <Button
        type="button"
        variant="outline"
        size="icon"
        aria-label={t('common.decreaseValue', { label })}
        disabled={value <= min || !Number.isSafeInteger(value - 1)}
        onClick={() => onChange(Math.max(min, value - 1))}
        className="h-11 w-11 shrink-0">
        −
      </Button>
      <Input
        id={id}
        type="text"
        role="spinbutton"
        inputMode={min < 0 ? 'text' : 'numeric'}
        dir="ltr"
        aria-label={label}
        aria-valuenow={value}
        aria-valuemin={min}
        aria-valuemax={max}
        value={draft}
        onChange={(e) => {
          const raw = e.target.value;
          const pattern = min < 0 ? /^-?\d*$/ : /^\d*$/;
          if (!pattern.test(raw)) return;
          setDraft(raw);
          const parsed = Number.parseInt(raw, 10);
          if (Number.isSafeInteger(parsed) && parsed >= min && parsed <= max) {
            onChange(parsed);
          }
        }}
        onKeyDown={(e) => {
          if (e.key === 'ArrowUp') {
            e.preventDefault();
            onChange(Math.min(max, value + 1));
          } else if (e.key === 'ArrowDown') {
            e.preventDefault();
            onChange(Math.max(min, value - 1));
          } else if (e.key === 'Enter') {
            commit(draft);
          }
        }}
        onBlur={() => commit(draft)}
        className="h-11 min-w-0 bg-card text-center tabular-nums"
      />
      <Button
        type="button"
        variant="outline"
        size="icon"
        aria-label={t('common.increaseValue', { label })}
        disabled={value >= max || !Number.isSafeInteger(value + 1)}
        onClick={() => onChange(Math.min(max, value + 1))}
        className="h-11 w-11 shrink-0">
        +
      </Button>
    </div>
  );
};
