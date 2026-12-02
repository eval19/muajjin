export interface PrayerPresetRecommendation {
  method: number;
  madhab: 0 | 1;
  regionCode: string | null;
}

const COUNTRY_NAME_TO_CODE: Record<string, string> = {
  sudan: 'SD',
  'republic of the sudan': 'SD',
  'السودان': 'SD',
  egypt: 'EG',
  'مصر': 'EG',
  libya: 'LY',
  'ليبيا': 'LY',
  'south sudan': 'SS',
  chad: 'TD',
  eritrea: 'ER',
  somalia: 'SO',
  djibouti: 'DJ',
  indonesia: 'ID',
  'republic of indonesia': 'ID',
  'إندونيسيا': 'ID',
  'timor-leste': 'TL',
  malaysia: 'MY',
  'ماليزيا': 'MY',
  brunei: 'BN',
  singapore: 'SG',
  'سنغافورة': 'SG',
  'saudi arabia': 'SA',
  'kingdom of saudi arabia': 'SA',
  ksa: 'SA',
  'السعودية': 'SA',
  'المملكة العربية السعودية': 'SA',
  yemen: 'YE',
  'اليمن': 'YE',
  bahrain: 'BH',
  'البحرين': 'BH',
  oman: 'OM',
  'عمان': 'OM',
  'سلطنة عمان': 'OM',
  'united arab emirates': 'AE',
  uae: 'AE',
  'الإمارات': 'AE',
  'الإمارات العربية المتحدة': 'AE',
  kuwait: 'KW',
  'الكويت': 'KW',
  qatar: 'QA',
  'قطر': 'QA',
  iran: 'IR',
  'إيران': 'IR',
  turkey: 'TR',
  'türkiye': 'TR',
  turkiye: 'TR',
  'تركيا': 'TR',
  azerbaijan: 'AZ',
  cyprus: 'CY',
  pakistan: 'PK',
  'باكستان': 'PK',
  bangladesh: 'BD',
  'بنغلاديش': 'BD',
  'বাংলাদেশ': 'BD',
  india: 'IN',
  'الهند': 'IN',
  afghanistan: 'AF',
  nepal: 'NP',
  'sri lanka': 'LK',
  maldives: 'MV',
  uzbekistan: 'UZ',
  kazakhstan: 'KZ',
  kyrgyzstan: 'KG',
  tajikistan: 'TJ',
  turkmenistan: 'TM',
  russia: 'RU',
  'russian federation': 'RU',
  'روسيا': 'RU',
  tunisia: 'TN',
  'تونس': 'TN',
  algeria: 'DZ',
  'الجزائر': 'DZ',
  morocco: 'MA',
  'المغرب': 'MA',
  mauritania: 'MR',
  'موريتانيا': 'MR',
  jordan: 'JO',
  'الأردن': 'JO',
  palestine: 'PS',
  'فلسطين': 'PS',
  syria: 'SY',
  'سوريا': 'SY',
  lebanon: 'LB',
  'لبنان': 'LB',
  iraq: 'IQ',
  'العراق': 'IQ',
  france: 'FR',
  'فرنسا': 'FR',
  'united states': 'US',
  'united states of america': 'US',
  usa: 'US',
  'الولايات المتحدة': 'US',
  canada: 'CA',
  'كندا': 'CA',
  'united kingdom': 'GB',
  uk: 'GB',
  'great britain': 'GB',
  england: 'GB',
  'المملكة المتحدة': 'GB',
  'بريطانيا': 'GB',
  ireland: 'IE',
};

const TIMEZONE_TO_CODE: Record<string, string> = {
  'Africa/Khartoum': 'SD',
  'Africa/Cairo': 'EG',
  'Africa/Tripoli': 'LY',
  'Africa/Juba': 'SS',
  'Africa/Ndjamena': 'TD',
  'Africa/Asmara': 'ER',
  'Africa/Mogadishu': 'SO',
  'Africa/Djibouti': 'DJ',
  'Africa/Casablanca': 'MA',
  'Africa/El_Aaiun': 'MA',
  'Africa/Algiers': 'DZ',
  'Africa/Tunis': 'TN',
  'Africa/Nouakchott': 'MR',
  'Asia/Jakarta': 'ID',
  'Asia/Pontianak': 'ID',
  'Asia/Makassar': 'ID',
  'Asia/Jayapura': 'ID',
  'Asia/Dili': 'TL',
  'Asia/Kuala_Lumpur': 'MY',
  'Asia/Kuching': 'MY',
  'Asia/Brunei': 'BN',
  'Asia/Singapore': 'SG',
  'Asia/Riyadh': 'SA',
  'Asia/Aden': 'YE',
  'Asia/Bahrain': 'BH',
  'Asia/Muscat': 'OM',
  'Asia/Dubai': 'AE',
  'Asia/Kuwait': 'KW',
  'Asia/Qatar': 'QA',
  'Asia/Tehran': 'IR',
  'Europe/Istanbul': 'TR',
  'Asia/Istanbul': 'TR',
  'Asia/Baku': 'AZ',
  'Asia/Nicosia': 'CY',
  'Asia/Karachi': 'PK',
  'Asia/Dhaka': 'BD',
  'Asia/Kolkata': 'IN',
  'Asia/Calcutta': 'IN',
  'Asia/Kabul': 'AF',
  'Asia/Kathmandu': 'NP',
  'Asia/Colombo': 'LK',
  'Indian/Maldives': 'MV',
  'Asia/Tashkent': 'UZ',
  'Asia/Samarkand': 'UZ',
  'Asia/Almaty': 'KZ',
  'Asia/Aqtau': 'KZ',
  'Asia/Bishkek': 'KG',
  'Asia/Dushanbe': 'TJ',
  'Asia/Ashgabat': 'TM',
  'Europe/Moscow': 'RU',
  'Asia/Yekaterinburg': 'RU',
  'Asia/Novosibirsk': 'RU',
  'Asia/Vladivostok': 'RU',
  'Asia/Amman': 'JO',
  'Asia/Gaza': 'PS',
  'Asia/Hebron': 'PS',
  'Asia/Damascus': 'SY',
  'Asia/Beirut': 'LB',
  'Asia/Baghdad': 'IQ',
  'Europe/Paris': 'FR',
  'Europe/London': 'GB',
  'Europe/Dublin': 'IE',
  'America/New_York': 'US',
  'America/Chicago': 'US',
  'America/Denver': 'US',
  'America/Los_Angeles': 'US',
  'America/Phoenix': 'US',
  'America/Detroit': 'US',
  'America/Toronto': 'CA',
  'America/Vancouver': 'CA',
  'America/Edmonton': 'CA',
  'America/Montreal': 'CA',
  'America/Winnipeg': 'CA',
};

const EGYPTIAN_STANDARD = new Set(['SD', 'EG', 'LY', 'SS', 'TD', 'ER', 'SO', 'DJ']);
const KEMENAG_STANDARD = new Set(['ID', 'TL']);
const JAKIM_STANDARD = new Set(['MY', 'BN']);
const UMM_AL_QURA_STANDARD = new Set(['SA', 'YE', 'BH', 'OM']);
const TURKEY_HANAFI = new Set(['TR', 'AZ', 'CY']);
const KARACHI_HANAFI = new Set(['PK', 'BD', 'IN', 'AF', 'NP', 'LK', 'MV']);
const MWL_HANAFI = new Set(['UZ', 'KZ', 'KG', 'TJ', 'TM']);
const LEVANT_STANDARD = new Set(['JO', 'PS', 'SY', 'LB']);
const NORTH_AMERICA_STANDARD = new Set(['US', 'CA']);
const MOONSIGHTING_STANDARD = new Set(['GB', 'IE']);

function normalizeCountryCode(value?: string): string | null {
  if (!value) return null;
  const cleaned = value.trim().toUpperCase();
  return /^[A-Z]{2}$/.test(cleaned) ? cleaned : null;
}

function countryCodeFromName(country?: string): string | null {
  if (!country) return null;
  const normalized = country.trim().toLowerCase().replace(/\s+/g, ' ');
  return COUNTRY_NAME_TO_CODE[normalized] ?? null;
}

function countryCodeFromTimezone(timeZone?: string): string | null {
  const zone = timeZone?.trim() || (() => {
    try {
      return Intl.DateTimeFormat().resolvedOptions().timeZone;
    } catch {
      return '';
    }
  })();
  return TIMEZONE_TO_CODE[zone] ?? null;
}

/**
 * Recommends a default calculation method and Asr madhab from a user's ISO
 * country code, country name, or IANA timezone (falling back safely to MWL).
 */
export function recommendPrayerPreset(input: {
  countryCode?: string;
  country?: string;
  timeZone?: string;
}): PrayerPresetRecommendation {
  const regionCode =
    normalizeCountryCode(input.countryCode) ??
    countryCodeFromName(input.country) ??
    countryCodeFromTimezone(input.timeZone);

  if (!regionCode) {
    return { method: 3, madhab: 0, regionCode: null };
  }
  if (EGYPTIAN_STANDARD.has(regionCode)) return { method: 5, madhab: 0, regionCode };
  if (KEMENAG_STANDARD.has(regionCode)) return { method: 20, madhab: 0, regionCode };
  if (JAKIM_STANDARD.has(regionCode)) return { method: 17, madhab: 0, regionCode };
  if (regionCode === 'SG') return { method: 11, madhab: 0, regionCode };
  if (UMM_AL_QURA_STANDARD.has(regionCode)) return { method: 4, madhab: 0, regionCode };
  if (regionCode === 'AE') return { method: 8, madhab: 0, regionCode };
  if (regionCode === 'KW') return { method: 9, madhab: 0, regionCode };
  if (regionCode === 'QA') return { method: 10, madhab: 0, regionCode };
  if (regionCode === 'IR') return { method: 7, madhab: 0, regionCode };
  if (TURKEY_HANAFI.has(regionCode)) return { method: 13, madhab: 1, regionCode };
  if (KARACHI_HANAFI.has(regionCode)) return { method: 1, madhab: 1, regionCode };
  if (MWL_HANAFI.has(regionCode)) return { method: 3, madhab: 1, regionCode };
  if (regionCode === 'RU') return { method: 14, madhab: 1, regionCode };
  if (regionCode === 'TN') return { method: 18, madhab: 0, regionCode };
  if (regionCode === 'DZ') return { method: 19, madhab: 0, regionCode };
  if (regionCode === 'MA' || regionCode === 'MR') return { method: 21, madhab: 0, regionCode };
  if (LEVANT_STANDARD.has(regionCode)) return { method: 23, madhab: 0, regionCode };
  if (regionCode === 'FR') return { method: 24, madhab: 0, regionCode };
  if (NORTH_AMERICA_STANDARD.has(regionCode)) return { method: 2, madhab: 0, regionCode };
  if (MOONSIGHTING_STANDARD.has(regionCode)) return { method: 12, madhab: 0, regionCode };

  return { method: 3, madhab: 0, regionCode };
}
