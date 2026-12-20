import { describe, expect, it } from 'vitest';
import { daysFrom, relativeDay, speciesSubtitle, weatherKind } from './format';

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
