export interface OfflineCity {
  city: string;
  country: string;
  countryCode: string;
  latitude: number;
  longitude: number;
  aliases?: readonly string[];
}

export const OFFLINE_CITIES: readonly OfflineCity[] = [
  // Sudan
  { city: 'Khartoum', country: 'Sudan', countryCode: 'SD', latitude: 15.5007, longitude: 32.5599, aliases: ['الخرطوم', 'khartum'] },
  { city: 'Omdurman', country: 'Sudan', countryCode: 'SD', latitude: 15.6445, longitude: 32.4777, aliases: ['أم درمان', 'ام درمان'] },
  { city: 'Khartoum North', country: 'Sudan', countryCode: 'SD', latitude: 15.6333, longitude: 32.6333, aliases: ['Bahri', 'الخرطوم بحري', 'بحري'] },
  { city: 'Port Sudan', country: 'Sudan', countryCode: 'SD', latitude: 19.6158, longitude: 37.2164, aliases: ['بورتسودان'] },
  { city: 'Kassala', country: 'Sudan', countryCode: 'SD', latitude: 15.4510, longitude: 36.4000, aliases: ['كسلا'] },
  { city: 'Wad Madani', country: 'Sudan', countryCode: 'SD', latitude: 14.4012, longitude: 33.5199, aliases: ['ود مدني'] },
  { city: 'El Obeid', country: 'Sudan', countryCode: 'SD', latitude: 13.1842, longitude: 30.2167, aliases: ['الأبيض'] },
  { city: 'Atbara', country: 'Sudan', countryCode: 'SD', latitude: 17.7022, longitude: 33.9864, aliases: ['عطبرة'] },
  { city: 'Nyala', country: 'Sudan', countryCode: 'SD', latitude: 12.0489, longitude: 24.8807, aliases: ['نيالا'] },
  { city: 'Dongola', country: 'Sudan', countryCode: 'SD', latitude: 19.1816, longitude: 30.4769, aliases: ['دنقلا'] },
  // Indonesia
  { city: 'Jakarta', country: 'Indonesia', countryCode: 'ID', latitude: -6.2088, longitude: 106.8456, aliases: ['جاكرتا'] },
  { city: 'Surabaya', country: 'Indonesia', countryCode: 'ID', latitude: -7.2575, longitude: 112.7521, aliases: ['سورابايا'] },
  { city: 'Bandung', country: 'Indonesia', countryCode: 'ID', latitude: -6.9175, longitude: 107.6191, aliases: ['باندونغ'] },
  { city: 'Medan', country: 'Indonesia', countryCode: 'ID', latitude: 3.5952, longitude: 98.6722, aliases: ['ميدان'] },
  { city: 'Bekasi', country: 'Indonesia', countryCode: 'ID', latitude: -6.2383, longitude: 106.9756 },
  { city: 'Semarang', country: 'Indonesia', countryCode: 'ID', latitude: -6.9667, longitude: 110.4167 },
  { city: 'Makassar', country: 'Indonesia', countryCode: 'ID', latitude: -5.1477, longitude: 119.4327, aliases: ['ماكاسار'] },
  { city: 'Palembang', country: 'Indonesia', countryCode: 'ID', latitude: -2.9761, longitude: 104.7754 },
  { city: 'Yogyakarta', country: 'Indonesia', countryCode: 'ID', latitude: -7.7956, longitude: 110.3695, aliases: ['Jogja'] },
  { city: 'Banda Aceh', country: 'Indonesia', countryCode: 'ID', latitude: 5.5483, longitude: 95.3238 },
  { city: 'Denpasar', country: 'Indonesia', countryCode: 'ID', latitude: -8.6705, longitude: 115.2126, aliases: ['Bali'] },
  { city: 'Balikpapan', country: 'Indonesia', countryCode: 'ID', latitude: -1.2379, longitude: 116.8529 },
  { city: 'Banjarmasin', country: 'Indonesia', countryCode: 'ID', latitude: -3.3194, longitude: 114.5908 },
  { city: 'Padang', country: 'Indonesia', countryCode: 'ID', latitude: -0.9471, longitude: 100.4172 },
  { city: 'Pekanbaru', country: 'Indonesia', countryCode: 'ID', latitude: 0.5071, longitude: 101.4478 },
  // Saudi Arabia & Gulf
  { city: 'Makkah', country: 'Saudi Arabia', countryCode: 'SA', latitude: 21.3891, longitude: 39.8579, aliases: ['Mecca', 'مكة', 'مكة المكرمة', 'মক্কা'] },
  { city: 'Madinah', country: 'Saudi Arabia', countryCode: 'SA', latitude: 24.5247, longitude: 39.5692, aliases: ['Medina', 'المدينة', 'المدينة المنورة', 'মদিনা'] },
  { city: 'Riyadh', country: 'Saudi Arabia', countryCode: 'SA', latitude: 24.7136, longitude: 46.6753, aliases: ['الرياض', 'রিয়াদ'] },
  { city: 'Jeddah', country: 'Saudi Arabia', countryCode: 'SA', latitude: 21.4858, longitude: 39.1925, aliases: ['جدة'] },
  { city: 'Dammam', country: 'Saudi Arabia', countryCode: 'SA', latitude: 26.4207, longitude: 50.0888, aliases: ['الدمام'] },
  { city: 'Dubai', country: 'United Arab Emirates', countryCode: 'AE', latitude: 25.2048, longitude: 55.2708, aliases: ['دبي'] },
  { city: 'Abu Dhabi', country: 'United Arab Emirates', countryCode: 'AE', latitude: 24.4539, longitude: 54.3773, aliases: ['أبوظبي', 'ابوظبي'] },
  { city: 'Sharjah', country: 'United Arab Emirates', countryCode: 'AE', latitude: 25.3463, longitude: 55.4209, aliases: ['الشارقة'] },
  { city: 'Doha', country: 'Qatar', countryCode: 'QA', latitude: 25.2854, longitude: 51.5310, aliases: ['الدوحة'] },
  { city: 'Kuwait City', country: 'Kuwait', countryCode: 'KW', latitude: 29.3759, longitude: 47.9774, aliases: ['الكويت'] },
  { city: 'Manama', country: 'Bahrain', countryCode: 'BH', latitude: 26.2285, longitude: 50.5860, aliases: ['المنامة'] },
  { city: 'Muscat', country: 'Oman', countryCode: 'OM', latitude: 23.5880, longitude: 58.3829, aliases: ['مسقط'] },
  { city: "Sana'a", country: 'Yemen', countryCode: 'YE', latitude: 15.3694, longitude: 44.1910, aliases: ['Sanaa', 'صنعاء'] },
  { city: 'Aden', country: 'Yemen', countryCode: 'YE', latitude: 12.7855, longitude: 45.0187, aliases: ['عدن'] },
  // Egypt, Levant & Iraq
  { city: 'Cairo', country: 'Egypt', countryCode: 'EG', latitude: 30.0444, longitude: 31.2357, aliases: ['القاهرة', 'কায়রো'] },
  { city: 'Alexandria', country: 'Egypt', countryCode: 'EG', latitude: 31.2001, longitude: 29.9187, aliases: ['الإسكندرية', 'الاسكندرية'] },
  { city: 'Giza', country: 'Egypt', countryCode: 'EG', latitude: 30.0131, longitude: 31.2089, aliases: ['الجيزة'] },
  { city: 'Aswan', country: 'Egypt', countryCode: 'EG', latitude: 24.0889, longitude: 32.8998, aliases: ['أسوان'] },
  { city: 'Amman', country: 'Jordan', countryCode: 'JO', latitude: 31.9454, longitude: 35.9284, aliases: ['عمّان', 'عمان'] },
  { city: 'Jerusalem', country: 'Palestine', countryCode: 'PS', latitude: 31.7683, longitude: 35.2137, aliases: ['Al-Quds', 'القدس'] },
  { city: 'Gaza', country: 'Palestine', countryCode: 'PS', latitude: 31.5017, longitude: 34.4668, aliases: ['غزة'] },
  { city: 'Ramallah', country: 'Palestine', countryCode: 'PS', latitude: 31.9038, longitude: 35.2034, aliases: ['رام الله'] },
  { city: 'Damascus', country: 'Syria', countryCode: 'SY', latitude: 33.5138, longitude: 36.2765, aliases: ['دمشق'] },
  { city: 'Beirut', country: 'Lebanon', countryCode: 'LB', latitude: 33.8938, longitude: 35.5018, aliases: ['بيروت'] },
  { city: 'Baghdad', country: 'Iraq', countryCode: 'IQ', latitude: 33.3152, longitude: 44.3661, aliases: ['بغداد'] },
  { city: 'Basra', country: 'Iraq', countryCode: 'IQ', latitude: 30.5085, longitude: 47.7804, aliases: ['البصرة'] },
  { city: 'Erbil', country: 'Iraq', countryCode: 'IQ', latitude: 36.1911, longitude: 44.0092, aliases: ['أربيل'] },
  // North & Sub-Saharan Africa
  { city: 'Casablanca', country: 'Morocco', countryCode: 'MA', latitude: 33.5731, longitude: -7.5898, aliases: ['الدار البيضاء'] },
  { city: 'Rabat', country: 'Morocco', countryCode: 'MA', latitude: 34.0209, longitude: -6.8416, aliases: ['الرباط'] },
  { city: 'Marrakesh', country: 'Morocco', countryCode: 'MA', latitude: 31.6295, longitude: -7.9811, aliases: ['Marrakech', 'مراكش'] },
  { city: 'Fez', country: 'Morocco', countryCode: 'MA', latitude: 34.0181, longitude: -5.0078, aliases: ['Fes', 'فاس'] },
  { city: 'Algiers', country: 'Algeria', countryCode: 'DZ', latitude: 36.7538, longitude: 3.0588, aliases: ['الجزائر'] },
  { city: 'Oran', country: 'Algeria', countryCode: 'DZ', latitude: 35.6977, longitude: -0.6308, aliases: ['وهران'] },
  { city: 'Tunis', country: 'Tunisia', countryCode: 'TN', latitude: 36.8065, longitude: 10.1815, aliases: ['تونس'] },
  { city: 'Tripoli', country: 'Libya', countryCode: 'LY', latitude: 32.8872, longitude: 13.1913, aliases: ['طرابلس'] },
  { city: 'Benghazi', country: 'Libya', countryCode: 'LY', latitude: 32.1194, longitude: 20.0868, aliases: ['بنغازي'] },
  { city: 'Nouakchott', country: 'Mauritania', countryCode: 'MR', latitude: 18.0735, longitude: -15.9582, aliases: ['نواكشوط'] },
  { city: 'Mogadishu', country: 'Somalia', countryCode: 'SO', latitude: 2.0469, longitude: 45.3182, aliases: ['مقديشو'] },
  { city: 'Djibouti', country: 'Djibouti', countryCode: 'DJ', latitude: 11.5721, longitude: 43.1456, aliases: ['جيبوتي'] },
  { city: "N'Djamena", country: 'Chad', countryCode: 'TD', latitude: 12.1348, longitude: 15.0557, aliases: ['انجمينا'] },
  { city: 'Lagos', country: 'Nigeria', countryCode: 'NG', latitude: 6.5244, longitude: 3.3792 },
  { city: 'Kano', country: 'Nigeria', countryCode: 'NG', latitude: 12.0022, longitude: 8.5920 },
  { city: 'Abuja', country: 'Nigeria', countryCode: 'NG', latitude: 9.0765, longitude: 7.3986 },
  { city: 'Dakar', country: 'Senegal', countryCode: 'SN', latitude: 14.7167, longitude: -17.4677 },
  { city: 'Nairobi', country: 'Kenya', countryCode: 'KE', latitude: -1.2921, longitude: 36.8219 },
  { city: 'Addis Ababa', country: 'Ethiopia', countryCode: 'ET', latitude: 9.0320, longitude: 38.7469 },
  { city: 'Johannesburg', country: 'South Africa', countryCode: 'ZA', latitude: -26.2041, longitude: 28.0473 },
  { city: 'Cape Town', country: 'South Africa', countryCode: 'ZA', latitude: -33.9249, longitude: 18.4241 },
  // Bangladesh, Pakistan, India & South Asia
  { city: 'Dhaka', country: 'Bangladesh', countryCode: 'BD', latitude: 23.8103, longitude: 90.4125, aliases: ['ঢাকা', 'دكا'] },
  { city: 'Chittagong', country: 'Bangladesh', countryCode: 'BD', latitude: 22.3569, longitude: 91.7832, aliases: ['Chattogram', 'চট্টগ্রাম'] },
  { city: 'Sylhet', country: 'Bangladesh', countryCode: 'BD', latitude: 24.8949, longitude: 91.8687, aliases: ['সিলেট'] },
  { city: 'Rajshahi', country: 'Bangladesh', countryCode: 'BD', latitude: 24.3745, longitude: 88.6042, aliases: ['রাজশাহী'] },
  { city: 'Khulna', country: 'Bangladesh', countryCode: 'BD', latitude: 22.8456, longitude: 89.5403, aliases: ['খুলনা'] },
  { city: 'Karachi', country: 'Pakistan', countryCode: 'PK', latitude: 24.8607, longitude: 67.0011, aliases: ['كراتشي'] },
  { city: 'Lahore', country: 'Pakistan', countryCode: 'PK', latitude: 31.5204, longitude: 74.3587, aliases: ['لاهور'] },
  { city: 'Islamabad', country: 'Pakistan', countryCode: 'PK', latitude: 33.6844, longitude: 73.0479, aliases: ['إسلام أباد'] },
  { city: 'Peshawar', country: 'Pakistan', countryCode: 'PK', latitude: 34.0151, longitude: 71.5249 },
  { city: 'Delhi', country: 'India', countryCode: 'IN', latitude: 28.6139, longitude: 77.2090, aliases: ['New Delhi', 'دلهي'] },
  { city: 'Mumbai', country: 'India', countryCode: 'IN', latitude: 19.0760, longitude: 72.8777 },
  { city: 'Hyderabad', country: 'India', countryCode: 'IN', latitude: 17.3850, longitude: 78.4867 },
  { city: 'Bengaluru', country: 'India', countryCode: 'IN', latitude: 12.9716, longitude: 77.5946, aliases: ['Bangalore'] },
  { city: 'Kolkata', country: 'India', countryCode: 'IN', latitude: 22.5726, longitude: 88.3639, aliases: ['কলকাতা'] },
  { city: 'Lucknow', country: 'India', countryCode: 'IN', latitude: 26.8467, longitude: 80.9462 },
  { city: 'Srinagar', country: 'India', countryCode: 'IN', latitude: 34.0837, longitude: 74.7973 },
  { city: 'Kabul', country: 'Afghanistan', countryCode: 'AF', latitude: 34.5553, longitude: 69.2075, aliases: ['كابول'] },
  { city: 'Colombo', country: 'Sri Lanka', countryCode: 'LK', latitude: 6.9271, longitude: 79.8612 },
  // SE Asia & Central/West Asia & Turkey
  { city: 'Kuala Lumpur', country: 'Malaysia', countryCode: 'MY', latitude: 3.1390, longitude: 101.6869, aliases: ['كوالالمبور'] },
  { city: 'Johor Bahru', country: 'Malaysia', countryCode: 'MY', latitude: 1.4927, longitude: 103.7414 },
  { city: 'George Town', country: 'Malaysia', countryCode: 'MY', latitude: 5.4141, longitude: 100.3288, aliases: ['Penang'] },
  { city: 'Kota Kinabalu', country: 'Malaysia', countryCode: 'MY', latitude: 5.9804, longitude: 116.0735 },
  { city: 'Singapore', country: 'Singapore', countryCode: 'SG', latitude: 1.3521, longitude: 103.8198, aliases: ['سنغافورة'] },
  { city: 'Bandar Seri Begawan', country: 'Brunei', countryCode: 'BN', latitude: 4.9031, longitude: 114.9398 },
  { city: 'Istanbul', country: 'Turkey', countryCode: 'TR', latitude: 41.0082, longitude: 28.9784, aliases: ['إسطنبول', 'اسطنبول'] },
  { city: 'Ankara', country: 'Turkey', countryCode: 'TR', latitude: 39.9334, longitude: 32.8597, aliases: ['أنقرة'] },
  { city: 'Izmir', country: 'Turkey', countryCode: 'TR', latitude: 38.4237, longitude: 27.1428 },
  { city: 'Bursa', country: 'Turkey', countryCode: 'TR', latitude: 40.1885, longitude: 29.0610 },
  { city: 'Tehran', country: 'Iran', countryCode: 'IR', latitude: 35.6892, longitude: 51.3890, aliases: ['طهران'] },
  { city: 'Mashhad', country: 'Iran', countryCode: 'IR', latitude: 36.2605, longitude: 59.6168 },
  { city: 'Tashkent', country: 'Uzbekistan', countryCode: 'UZ', latitude: 41.2995, longitude: 69.2401, aliases: ['طشقند'] },
  { city: 'Almaty', country: 'Kazakhstan', countryCode: 'KZ', latitude: 43.2220, longitude: 76.8512 },
  { city: 'Baku', country: 'Azerbaijan', countryCode: 'AZ', latitude: 40.4093, longitude: 49.8671 },
  { city: 'Moscow', country: 'Russia', countryCode: 'RU', latitude: 55.7558, longitude: 37.6173, aliases: ['موسكو'] },
  { city: 'Kazan', country: 'Russia', countryCode: 'RU', latitude: 55.8304, longitude: 49.0661, aliases: ['قازان'] },
  // Europe
  { city: 'London', country: 'United Kingdom', countryCode: 'GB', latitude: 51.5074, longitude: -0.1278, aliases: ['لندن', 'লন্ডন'] },
  { city: 'Birmingham', country: 'United Kingdom', countryCode: 'GB', latitude: 52.4862, longitude: -1.8904 },
  { city: 'Manchester', country: 'United Kingdom', countryCode: 'GB', latitude: 53.4808, longitude: -2.2426 },
  { city: 'Bradford', country: 'United Kingdom', countryCode: 'GB', latitude: 53.7960, longitude: -1.7594 },
  { city: 'Paris', country: 'France', countryCode: 'FR', latitude: 48.8566, longitude: 2.3522, aliases: ['باريس'] },
  { city: 'Lyon', country: 'France', countryCode: 'FR', latitude: 45.7640, longitude: 4.8357 },
  { city: 'Marseille', country: 'France', countryCode: 'FR', latitude: 43.2965, longitude: 5.3698 },
  { city: 'Berlin', country: 'Germany', countryCode: 'DE', latitude: 52.5200, longitude: 13.4050, aliases: ['برلين'] },
  { city: 'Frankfurt', country: 'Germany', countryCode: 'DE', latitude: 50.1109, longitude: 8.6821 },
  { city: 'Amsterdam', country: 'Netherlands', countryCode: 'NL', latitude: 52.3676, longitude: 4.9041 },
  { city: 'Brussels', country: 'Belgium', countryCode: 'BE', latitude: 50.8503, longitude: 4.3517 },
  { city: 'Madrid', country: 'Spain', countryCode: 'ES', latitude: 40.4168, longitude: -3.7038 },
  { city: 'Rome', country: 'Italy', countryCode: 'IT', latitude: 41.9028, longitude: 12.4964 },
  { city: 'Oslo', country: 'Norway', countryCode: 'NO', latitude: 59.9139, longitude: 10.7522 },
  { city: 'Stockholm', country: 'Sweden', countryCode: 'SE', latitude: 59.3293, longitude: 18.0686 },
  { city: 'Copenhagen', country: 'Denmark', countryCode: 'DK', latitude: 55.6761, longitude: 12.5683 },
  { city: 'Sarajevo', country: 'Bosnia and Herzegovina', countryCode: 'BA', latitude: 43.8563, longitude: 18.4131 },
  // Americas & Oceania & East Asia
  { city: 'New York', country: 'United States', countryCode: 'US', latitude: 40.7128, longitude: -74.0060, aliases: ['نيويورك', 'نيو يورك', 'নিউ ইয়র্ক'] },
  { city: 'Chicago', country: 'United States', countryCode: 'US', latitude: 41.8781, longitude: -87.6298 },
  { city: 'Los Angeles', country: 'United States', countryCode: 'US', latitude: 34.0522, longitude: -118.2437 },
  { city: 'Houston', country: 'United States', countryCode: 'US', latitude: 29.7604, longitude: -95.3698 },
  { city: 'Dearborn', country: 'United States', countryCode: 'US', latitude: 42.3223, longitude: -83.1763 },
  { city: 'Toronto', country: 'Canada', countryCode: 'CA', latitude: 43.6532, longitude: -79.3832, aliases: ['تورونتو'] },
  { city: 'Montreal', country: 'Canada', countryCode: 'CA', latitude: 45.5017, longitude: -73.5673 },
  { city: 'Vancouver', country: 'Canada', countryCode: 'CA', latitude: 49.2827, longitude: -123.1207 },
  { city: 'Sydney', country: 'Australia', countryCode: 'AU', latitude: -33.8688, longitude: 151.2093, aliases: ['سيدني'] },
  { city: 'Melbourne', country: 'Australia', countryCode: 'AU', latitude: -37.8136, longitude: 144.9631 },
  { city: 'Auckland', country: 'New Zealand', countryCode: 'NZ', latitude: -36.8509, longitude: 174.7645 },
  { city: 'Tokyo', country: 'Japan', countryCode: 'JP', latitude: 35.6762, longitude: 139.6503, aliases: ['طوكيو'] },
  { city: 'Seoul', country: 'South Korea', countryCode: 'KR', latitude: 37.5665, longitude: 126.9780 },
  { city: 'Beijing', country: 'China', countryCode: 'CN', latitude: 39.9042, longitude: 116.4074 },
];

export function searchOfflineCities(query: string, limit = 8): OfflineCity[] {
  const normalized = query.trim().toLowerCase();
  if (normalized.length < 1) return [];
  const prefixMatches: OfflineCity[] = [];
  const substringMatches: OfflineCity[] = [];
  for (const entry of OFFLINE_CITIES) {
    const cityLower = entry.city.toLowerCase();
    const countryLower = entry.country.toLowerCase();
    const aliasesLower = entry.aliases?.map((alias) => alias.toLowerCase()) ?? [];
    if (cityLower.startsWith(normalized) || aliasesLower.some((alias) => alias.startsWith(normalized))) {
      prefixMatches.push(entry);
    } else if (
      cityLower.includes(normalized) ||
      countryLower.includes(normalized) ||
      aliasesLower.some((alias) => alias.includes(normalized))
    ) {
      substringMatches.push(entry);
    }
    if (prefixMatches.length >= limit) break;
  }
  return [...prefixMatches, ...substringMatches].slice(0, limit);
}
