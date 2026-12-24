import type { CareType, CurrentWeather, DailyWeather, HealthStatus, Role, Season } from '../types';

/** "2026-12-21" biçimindeki tarihi saat diliminden etkilenmeden yerel tarihe çevirir. */
/**
 * "Evet, İstanbul'dayım" gibi cümleler için bulunma eki: son ünlüye göre -da/-de, sert ünsüzden sonra -ta/-te.
 * Örnekler: İstanbul'dayım, İzmir'deyim, Muş'tayım, Rize'deyim.
 */
export function iAmIn(place: string): string {
  const lower = place.toLocaleLowerCase('tr-TR');
  const vowels = [...lower].filter((c) => 'aıoueiöü'.includes(c));
  const front = 'eiöü'.includes(vowels[vowels.length - 1] ?? 'a');
  const hard = 'çfhkpsşt'.includes(lower[lower.length - 1] ?? '');
  return `${place}'${hard ? 't' : 'd'}${front ? 'eyim' : 'ayım'}`;
}

export function parseDate(iso: string): Date {
  const [year, month, day] = iso.split('-').map(Number);
  return new Date(year, month - 1, day);
}

/** Bugünden itibaren gün farkı: 0 bugün, 1 yarın, -1 dün. */
export function daysFrom(today: string, date: string): number {
  return Math.round((parseDate(date).getTime() - parseDate(today).getTime()) / 86_400_000);
}

/** ISO tarihe gün ekler: addDays("2026-12-30", 3) → "2027-01-02". */
export function addDays(iso: string, days: number): string {
  const date = parseDate(iso);
  date.setDate(date.getDate() + days);
  return toIso(date);
}

function toIso(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

const longDate = new Intl.DateTimeFormat('tr-TR', { day: 'numeric', month: 'long', weekday: 'long' });
const shortDate = new Intl.DateTimeFormat('tr-TR', { day: 'numeric', month: 'short' });
const weekday = new Intl.DateTimeFormat('tr-TR', { weekday: 'short' });

export const formatLongDate = (iso: string) => longDate.format(parseDate(iso));
export const formatShortDate = (iso: string) => shortDate.format(parseDate(iso));
export const formatWeekday = (iso: string) => weekday.format(parseDate(iso));

/** Kullanıcıya yakın bir dille göreli tarih: "Bugün", "Yarın", "3 gün sonra", "2 gün önce". */
export function relativeDay(today: string, date: string): string {
  const diff = daysFrom(today, date);
  if (diff === 0) return 'Bugün';
  if (diff === 1) return 'Yarın';
  if (diff === -1) return 'Dün';
  return diff > 0 ? `${diff} gün sonra` : `${-diff} gün önce`;
}

/** Sulama planına göre kalan su yüzdesi: yeni sulandıysa 100, sulama günü geldiyse 0. */
export function waterLevel(today: string, lastWatered: string, nextWatering: string): number {
  const remaining = daysFrom(today, nextWatering);
  const total = daysFrom(lastWatered, nextWatering);
  if (remaining <= 0 || total <= 0) return 0;
  return Math.min(100, Math.round((remaining / total) * 100));
}

export const careLabel: Record<CareType, string> = {
  WATERED: 'Sulama',
  FERTILIZED: 'Gübreleme',
};

export const careDoneLabel: Record<CareType, string> = {
  WATERED: 'Sulandı',
  FERTILIZED: 'Gübrelendi',
};

/** Bitki adının altındaki satır: ad zaten tür adıysa tekrar etmek yerine bilimsel adı gösterir. */
export function speciesSubtitle(name: string, commonName: string | undefined, freeText: string | null): string | null {
  if (commonName && commonName.toLocaleLowerCase('tr-TR') !== name.trim().toLocaleLowerCase('tr-TR')) return commonName;
  return freeText;
}

export type WeatherKind = 'rain' | 'drizzle' | 'frost' | 'windy' | 'hot' | 'sunny';

/**
 * Uygulamanın kurallarıyla aynı eşikler: ≥ 5 mm yağmurlu, ≥ 30 °C sıcak (WateringScheduler);
 * en düşük ≤ 0 °C don, ≥ 50 km/s rüzgârlı (WeatherAlertService).
 */
export function weatherKind(day: DailyWeather): WeatherKind {
  if (day.precipitationMm >= 5) return 'rain';
  if (day.minTemperature != null && day.minTemperature <= 0) return 'frost';
  if (day.maxWindKmh != null && day.maxWindKmh >= 50) return 'windy';
  if (day.precipitationMm > 0) return 'drizzle';
  if (day.maxTemperature >= 30) return 'hot';
  return 'sunny';
}

/**
 * Şu anki havanın türü; yalnızca anlık ölçümden bilinebilenler. Günlük tahmine bakılmaz: gece beklenen don,
 * öğlen "şu an don" gibi gösterilmemelidir. Belirgin bir durum yoksa boş döner.
 */
export function currentWeatherKind(current: CurrentWeather): WeatherKind | null {
  if (current.temperature <= 0) return 'frost';
  if (current.windKmh != null && current.windKmh >= 50) return 'windy';
  if (current.temperature >= 30) return 'hot';
  return null;
}

export const weatherText: Record<WeatherKind, string> = {
  rain: 'Yağmurlu',
  drizzle: 'Hafif yağışlı',
  frost: 'Don',
  windy: 'Rüzgârlı',
  hot: 'Çok sıcak',
  sunny: 'Açık',
};

export const healthInfo: Record<HealthStatus, { label: string; className: string }> = {
  HEALTHY: { label: 'Sağlıklı', className: 'health-healthy' },
  NEEDS_ATTENTION: { label: 'İlgi istiyor', className: 'health-attention' },
  SICK: { label: 'Hasta', className: 'health-sick' },
};

/** Not zamanı: "21 Ara 14:05". */
export function formatDateTime(iso: string): string {
  return new Date(iso).toLocaleString('tr-TR', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });
}

export const seasonInfo: Record<Season, { label: string; note: string }> = {
  WINTER: { label: 'Kış', note: 'Sulama aralıkları %50 uzatıldı' },
  SPRING: { label: 'İlkbahar', note: 'Normal sulama aralıkları' },
  SUMMER: { label: 'Yaz', note: 'Sulama aralıkları %20 kısaltıldı' },
  AUTUMN: { label: 'Sonbahar', note: 'Normal sulama aralıkları' },
};

const monthTitleFormat = new Intl.DateTimeFormat('tr-TR', { month: 'long', year: 'numeric' });

/** "2026-12" → "Aralık 2026". */
export function monthTitle(month: string): string {
  const [year, m] = month.split('-').map(Number);
  return monthTitleFormat.format(new Date(year, m - 1, 1));
}

const shortMonthFormat = new Intl.DateTimeFormat('tr-TR', { month: 'short' });

/** "2026-04-16" → "Nis". */
export const formatShortMonth = (iso: string) => shortMonthFormat.format(parseDate(iso));

/** Ayı `delta` ay kaydırır: shiftMonth("2026-12", 1) → "2027-01". */
export function shiftMonth(month: string, delta: number): string {
  const [year, m] = month.split('-').map(Number);
  const date = new Date(year, m - 1 + delta, 1);
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`;
}

/** İki ay arasındaki fark (b − a). */
export function monthsBetween(a: string, b: string): number {
  const [ya, ma] = a.split('-').map(Number);
  const [yb, mb] = b.split('-').map(Number);
  return (yb - ya) * 12 + (mb - ma);
}

/**
 * Pazartesiden başlayan takvim ızgarası: ayın günleri ISO tarih olarak, ilk haftanın boş günleri `null`.
 * Son hafta da 7 güne tamamlanır.
 */
export function monthGrid(month: string): (string | null)[] {
  const [year, m] = month.split('-').map(Number);
  const leading = (new Date(year, m - 1, 1).getDay() + 6) % 7;
  const days = new Date(year, m, 0).getDate();
  const cells: (string | null)[] = Array(leading).fill(null);
  for (let d = 1; d <= days; d++) cells.push(`${month}-${String(d).padStart(2, '0')}`);
  while (cells.length % 7 !== 0) cells.push(null);
  return cells;
}

export const roleLabel: Record<Role, string> = {
  USER: 'Kullanıcı',
  GARDENER: 'Bahçıvan',
  ADMIN: 'Yönetici',
};

export function todayIso(): string {
  return toIso(new Date());
}
