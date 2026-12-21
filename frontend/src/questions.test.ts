import { describe, expect, it } from 'vitest';
import { formatHours, landingFor, waitingFor } from './questions';

describe('waitingFor', () => {
  const now = new Date('2026-12-21T12:00:00Z');
  it.each([
    ['2026-12-21T11:59:40Z', 'az önce'],
    ['2026-12-21T11:35:00Z', '25 dk'],
    ['2026-12-21T09:00:00Z', '3 saat'],
    ['2026-12-18T12:00:00Z', '3 gün'],
  ])('%s için "%s"', (createdAt, expected) => expect(waitingFor(createdAt, now)).toBe(expected));
});

describe('formatHours', () => {
  it.each([[null, '—'], [0.2, '12 dk'], [3.5, '3,5 saat'], [60, '2,5 gün']])('%s → %s', (hours, expected) =>
    expect(formatHours(hours)).toBe(expected));
});

describe('landingFor', () => {
  it('her rol kendi başlangıç sayfasına gider', () => {
    expect(landingFor('USER')).toBe('/');
    expect(landingFor('GARDENER', '/')).toBe('/bahcivan');
    expect(landingFor('ADMIN')).toBe('/yonetim');
  });

  it('gitmek istenen sayfaya dönülür ama başka rolün paneline dönülmez', () => {
    expect(landingFor('USER', '/bitkiler/5')).toBe('/bitkiler/5');
    expect(landingFor('ADMIN', '/yonetim/kullanicilar')).toBe('/yonetim/kullanicilar');
    expect(landingFor('GARDENER', '/yonetim')).toBe('/bahcivan');
    expect(landingFor('USER', '/bahcivan/soru/3')).toBe('/');
  });

  it('formda seçilen rol önceliklidir ama hesapta olmayan yetkiyi vermez', () => {
    expect(landingFor('GARDENER', '/ayarlar', 'GARDENER')).toBe('/bahcivan');
    expect(landingFor('GARDENER', '/bahcivan/katalog', 'GARDENER')).toBe('/bahcivan/katalog');
    expect(landingFor('GARDENER', '/bahcivan/katalog', 'USER')).toBe('/');
    expect(landingFor('ADMIN', '/takvim', 'USER')).toBe('/takvim');
    expect(landingFor('USER', '/yonetim', 'ADMIN')).toBe('/');
    expect(landingFor('GARDENER', undefined, 'ADMIN')).toBe('/bahcivan');
  });
});
