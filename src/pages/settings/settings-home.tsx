import { SettingsPageLayout } from '@/components/settings/settings-page-layout';
import { Card } from '@/components/ui/card';
import { SelectionButtonGroup } from '@/components/ui/selection-button-group';
import { useTranslation } from '@/contexts/translation-context';
import {
  CalendarDays,
  ChevronRight,
  Clock,
  Info,
  Languages,
  Monitor,
  Moon,
  Palette,
  Sun,
  Sunrise,
} from 'lucide-react';
import { useTheme } from 'next-themes';
import { useEffect, useState } from 'react';
import type { FC } from 'react';
import { useNavigate } from 'react-router-dom';

const SettingsHome: FC = () => {
  const navigate = useNavigate();
  const { t, activeTranslation } = useTranslation();
  const { theme, setTheme } = useTheme();
  const [mounted, setMounted] = useState(false);

  useEffect(() => {
    setMounted(true);
  }, []);

  const settingsCategories = [
    {
      id: 'prayer-times',
      icon: CalendarDays,
      label: t('settings.salatTimesSettings'),
      color: 'text-blue-500',
      bgColor: 'bg-blue-500/10',
      route: '/settings/prayer-times',
    },
    {
      id: 'fasting',
      icon: Sunrise,
      label: t('settings.saumSettings'),
      color: 'text-orange-500',
      bgColor: 'bg-orange-500/10',
      route: '/settings/fasting',
    },
    {
      id: 'hijri',
      icon: Moon,
      label: t('settings.hijriSettings'),
      color: 'text-purple-500',
      bgColor: 'bg-purple-500/10',
      route: '/settings/hijri',
    },
    {
      id: 'time-location',
      icon: Clock,
      label: t('settings.timeLocationSettings'),
      color: 'text-primary',
      bgColor: 'bg-primary/10',
      route: '/settings/time-location',
    },
    {
      id: 'display',
      icon: Palette,
      label: t('settings.displaySettings'),
      color: 'text-pink-500',
      bgColor: 'bg-pink-500/10',
      route: '/settings/display',
    },
    {
      id: 'translations',
      icon: Languages,
      label: t('settings.translations'),
      subtitle: activeTranslation?.meta.languageName ?? 'English',
      color: 'text-indigo-500',
      bgColor: 'bg-indigo-500/10',
      route: '/settings/translations',
    },
    {
      id: 'about',
      icon: Info,
      label: t('settings.aboutSettings'),
      color: 'text-muted-foreground',
      bgColor: 'bg-muted/20',
      route: '/settings/about',
    },
  ];

  return (
    <SettingsPageLayout
      title={t('settings.title')}
      showBackButton={false}
      contentClassName="max-w-md mx-auto px-5 py-6 space-y-3">
      <Card className="p-4">
        <div className="space-y-4">
          <div className="space-y-1">
            <p className="font-semibold">{t('settings.theme')}</p>
            <p className="text-sm text-muted-foreground">
              {t('settings.themeDesc')}
            </p>
          </div>

          <SelectionButtonGroup
            value={theme as 'light' | 'dark' | 'system'}
            onChange={(value) => setTheme(value)}
            options={[
              {
                value: 'light',
                icon: <Sun className="h-4 w-4 shrink-0" />,
                label: t('settings.light'),
                disabled: !mounted,
              },
              {
                value: 'dark',
                icon: <Moon className="h-4 w-4 shrink-0" />,
                label: t('settings.dark'),
                disabled: !mounted,
              },
              {
                value: 'system',
                icon: <Monitor className="h-4 w-4 shrink-0" />,
                label: t('settings.system'),
                disabled: !mounted,
              },
            ]}
          />
        </div>
      </Card>

      {settingsCategories.map((category) => {
        const Icon = category.icon;
        return (
          <Card key={category.id} className="overflow-hidden">
            <button
              type="button"
              className="flex w-full items-center gap-3 p-3 text-start transition-colors hover:bg-accent/50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-ring"
              onClick={() => navigate(category.route)}>
              <div
                className={`h-10 w-10 shrink-0 rounded-xl ${category.bgColor} flex items-center justify-center`}>
                <Icon className={`h-5 w-5 ${category.color}`} />
              </div>

              <span className="min-w-0 flex-1 break-words font-semibold">
                {category.label}
                {'subtitle' in category && category.subtitle && (
                  <span className="block text-xs font-normal text-muted-foreground">
                    <bdi>{category.subtitle}</bdi>
                  </span>
                )}
              </span>
              <ChevronRight className="h-5 w-5 shrink-0 text-muted-foreground rtl:rotate-180" />
            </button>
          </Card>
        );
      })}
    </SettingsPageLayout>
  );
};

export default SettingsHome;
