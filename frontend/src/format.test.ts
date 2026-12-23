import { describe, expect, it } from 'vitest';
import { currentWeatherKind, daysFrom, iAmIn, monthGrid, monthTitle, monthsBetween, relativeDay, shiftMonth, speciesSubtitle, waterLevel, weatherKind } from './format';

describe('iAmIn', () => {
  it.each([
    ['İstanbul', "İstanbul'dayım"],
    ['İzmir', "İzmir'deyim"],
    ['Muş', "Muş'tayım"],
    ['Rize', "Rize'deyim"],
    ['Ankara', "Ankara'dayım"],
    ['Kars', "Kars'tayım"],
  ])('%s → %s', (place, expected) => expect(iAmIn(place)).toBe(expected));
});

describe('relativeDay', () => {
  it.each([
    ['2026-12-21', 'Bugün'],
    ['2026-12-22', 'Yarın'],
    ['2026-12-20', 'Dün'],
    ['2026-12-25', '4 gün sonra'],
    ['2026-12-18', '3 gün önce'],
  ])('%s → %s', (date, expected) => {
    expect(relativeDay('2026-12-21', date)).toBe(expected);
  });

  it('ay ve yıl geçişlerinde doğru gün farkını verir', () => {
    expect(daysFrom('2026-12-30', '2027-01-02')).toBe(3);
    expect(daysFrom('2027-03-27', '2027-03-29')).toBe(2); // yaz saati geçişi
  });
});

describe('weatherKind', () => {
  it('uygulamanın eşiklerini kullanır: ≥5 mm yağmur, ≥30 °C sıcak', () => {
    expect(weatherKind({ date: '2026-12-21', maxTemperature: 12, precipitationMm: 5 })).toBe('rain');
    expect(weatherKind({ date: '2026-12-21', maxTemperature: 12, precipitationMm: 0.3 })).toBe('drizzle');
    expect(weatherKind({ date: '2026-12-21', maxTemperature: 30, precipitationMm: 0 })).toBe('hot');
    expect(weatherKind({ date: '2026-12-21', maxTemperature: 29.9, precipitationMm: 0 })).toBe('sunny');
    expect(weatherKind({ date: '2026-12-21', maxTemperature: 4, minTemperature: 0, precipitationMm: 0.4 })).toBe('frost');
    expect(weatherKind({ date: '2026-12-21', maxTemperature: 4, minTemperature: 0, precipitationMm: 6 })).toBe('rain');
    expect(weatherKind({ date: '2026-12-21', maxTemperature: 18, minTemperature: 9, precipitationMm: 0, maxWindKmh: 50 })).toBe('windy');
    expect(weatherKind({ date: '2026-12-21', maxTemperature: 18, minTemperature: null, precipitationMm: 0, maxWindKmh: null })).toBe('sunny');
  });
});

describe('speciesSubtitle', () => {
  it('ad tür adından farklıysa tür adını, aynıysa bilimsel adı gösterir', () => {
    expect(speciesSubtitle('Mutfaktaki', 'Fesleğen', 'Ocimum basilicum')).toBe('Fesleğen');
    expect(speciesSubtitle('fesleğen ', 'Fesleğen', 'Ocimum basilicum')).toBe('Ocimum basilicum');
    expect(speciesSubtitle('Kaktüsüm', undefined, null)).toBeNull();
  });
});

describe('takvim yardımcıları', () => {
  it('ayları yıl sınırında da doğru kaydırır ve farkını hesaplar', () => {
    expect(shiftMonth('2026-12', 1)).toBe('2027-01');
    expect(shiftMonth('2026-01', -1)).toBe('2025-12');
    expect(monthsBetween('2026-12', '2027-12')).toBe(12);
    expect(monthTitle('2027-01')).toBe('Ocak 2027');
  });

  it('ızgara pazartesiden başlar ve tam haftalara tamamlanır', () => {
    const grid = monthGrid('2026-02'); // 1 Şubat 2026 pazar, 28 gün
    expect(grid.slice(0, 7)).toEqual([null, null, null, null, null, null, '2026-02-01']);
    expect(grid).toHaveLength(35);
    expect(grid.filter(Boolean)).toHaveLength(28);
    expect(grid.at(-1)).toBeNull();
  });
});

describe('waterLevel', () => {
  it.each([
    ['yeni sulandı', '2026-12-21', '2026-12-31', 100],
    ['yolun yarısı', '2026-12-16', '2026-12-26', 50],
    ['sulama günü', '2026-12-11', '2026-12-21', 0],
    ['gecikmiş', '2026-12-01', '2026-12-18', 0],
  ])('%s', (_, lastWatered, nextWatering, expected) => {
    expect(waterLevel('2026-12-21', lastWatered, nextWatering)).toBe(expected);
  });
});

describe('currentWeatherKind', () => {
  const now = (temperature: number, windKmh: number | null = null) => ({ temperature, feelsLike: null, windKmh, source: 'test' });
  it('yalnızca anlık ölçümden bilinen durumu döndürür', () => {
    expect(currentWeatherKind(now(9))).toBeNull();
    expect(currentWeatherKind(now(-1))).toBe('frost');
    expect(currentWeatherKind(now(31))).toBe('hot');
    expect(currentWeatherKind(now(15, 60))).toBe('windy');
  });
});
