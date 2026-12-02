import { LabeledInputField } from '@/components/form/labeled-input-field';
import { useTranslation } from '@/contexts/translation-context';
import { CitySearchResult, searchCities } from '@/services/location-service';
import { Loader2, MapPin, Search } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';

interface CitySearchInputProps {
  onSelect: (result: CitySearchResult) => void;
  label?: string;
  placeholder?: string;
  id?: string;
}

export function CitySearchInput({
  onSelect,
  label,
  placeholder,
  id = 'city-search',
}: CitySearchInputProps) {
  const { t } = useTranslation();
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<CitySearchResult[]>([]);
  const [searching, setSearching] = useState(false);
  const [searched, setSearched] = useState(false);
  const abortRef = useRef<AbortController>();

  useEffect(() => {
    const trimmed = query.trim();
    abortRef.current?.abort();
    if (trimmed.length < 2) {
      setResults([]);
      setSearching(false);
      setSearched(false);
      return;
    }

    const controller = new AbortController();
    abortRef.current = controller;
    setSearching(true);
    const timer = setTimeout(() => {
      void searchCities(trimmed, controller.signal)
        .then((matches) => {
          if (abortRef.current !== controller || controller.signal.aborted) return;
          setResults(matches);
          setSearched(true);
        })
        .catch(() => {
          if (abortRef.current !== controller || controller.signal.aborted) return;
          setResults([]);
          setSearched(true);
        })
        .finally(() => {
          if (abortRef.current === controller) {
            setSearching(false);
          }
        });
    }, 250);

    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [query]);

  const handleSelect = (item: CitySearchResult) => {
    abortRef.current?.abort();
    setQuery('');
    setResults([]);
    setSearched(false);
    setSearching(false);
    onSelect(item);
  };

  return (
    <div className="space-y-2">
      <div className="relative">
        <LabeledInputField
          id={id}
          label={label ?? t('onboarding.searchCity')}
          placeholder={placeholder ?? t('settings.searchCityPlaceholder')}
          value={query}
          onChange={setQuery}
          containerClassName="space-y-1.5"
          inputClassName="ps-9 bg-card"
        />
        <Search className="pointer-events-none absolute bottom-2.5 start-3 h-4 w-4 text-muted-foreground" />
      </div>

      {searching && (
        <div className="flex items-center gap-2 px-1 text-xs text-muted-foreground">
          <Loader2 className="h-3.5 w-3.5 animate-spin" />
          <span>{t('onboarding.searchingCities')}</span>
        </div>
      )}

      {!searching && results.length > 0 && (
        <div
          role="listbox"
          aria-label={label ?? t('onboarding.searchCity')}
          className="max-h-52 divide-y divide-border overflow-y-auto rounded-lg border border-border bg-card shadow-sm">
          {results.map((item, index) => (
            <button
              key={`${item.city}-${item.latitude}-${item.longitude}-${index}`}
              type="button"
              role="option"
              aria-selected={false}
              onClick={() => handleSelect(item)}
              className="flex w-full items-center justify-between gap-2 px-3 py-2.5 text-start text-sm transition-colors hover:bg-accent/60 focus-visible:bg-accent focus-visible:outline-none">
              <span className="flex min-w-0 items-center gap-2">
                <MapPin className="h-4 w-4 shrink-0 text-primary" />
                <span className="min-w-0 truncate font-medium">
                  <bdi>{item.displayName}</bdi>
                </span>
              </span>
              <span
                dir="ltr"
                className="shrink-0 font-mono text-xs text-muted-foreground tabular-nums">
                {item.latitude.toFixed(2)}, {item.longitude.toFixed(2)}
              </span>
            </button>
          ))}
        </div>
      )}

      {!searching && searched && query.trim().length >= 2 && results.length === 0 && (
        <p className="px-1 text-xs text-muted-foreground">
          {t('onboarding.noCitiesFound')}
        </p>
      )}
    </div>
  );
}
