import { describe, expect, it } from 'vitest';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { StatisticsPage, axisLabel, bucketLabel, chartMax } from './StatisticsPage';
import { demoUser, mockApi, renderPage, signIn } from '../test/utils';
import type { ActivityBucket, Statistics } from '../types';

/** 30 günlük dönem (22 Kas – 21 Ara): her güne bir sütun. */
const days = Array.from({ length: 30 }, (_, i) => {
  const day = new Date(Date.UTC(2026, 10, 22 + i)).toISOString().slice(0, 10);
  return { start: day, end: day, watered: i === 29 ? 3 : i % 3 === 0 ? 1 : 0, fertilized: i === 28 ? 1 : 0 };
});

const months: ActivityBucket[] = [
  { start: '2025-12-22', end: '2025-12-31', watered: 1, fertilized: 0 },
  ...Array.from({ length: 11 }, (_, i) => {
    const start = `2026-${String(i + 1).padStart(2, '0')}-01`;
    const end = new Date(Date.UTC(2026, i + 1, 0)).toISOString().slice(0, 10);
    return { start, end, watered: 4, fertilized: 1 };
  }),
  { start: '2026-12-01', end: '2026-12-21', watered: 5, fertilized: 0 },
];

const stats = (overrides: Partial<Statistics> = {}): Statistics => ({
  periodDays: 30,
  from: '2026-11-22',
  to: '2026-12-21',
  plantCount: 2,
  wateredCount: 9,
  fertilizedCount: 1,
  noteCount: 2,
  onTimePercent: 78,
  overdueNow: 0,
  health: { HEALTHY: 1, NEEDS_ATTENTION: 1, SICK: 0 },
  activityUnit: 'DAY',
  activity: days,
  plants: [
    { plantId: 1, plantName: 'Fesleğen', watered: 6, fertilized: 1, onTimePercent: 83, health: 'NEEDS_ATTENTION' },
    { plantId: 2, plantName: 'Deve tabanı', watered: 3, fertilized: 0, onTimePercent: null, health: 'HEALTHY' },
  ],
  ...overrides,
});

describe('StatisticsPage', () => {
  it('dönem özetini, sağlık dağılımını ve bitki tablosunu gösterir', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: demoUser }, 'GET /api/stats?days=30': { body: stats() } });
    renderPage(<StatisticsPage />);

    expect(await screen.findByTestId('stat-watered')).toHaveTextContent('9');
    expect(screen.getByTestId('stat-on-time')).toHaveTextContent('%78');
    expect(screen.getByTestId('stats-period')).toHaveTextContent('22 Kas – 21 Ara · 2 bitki');
    expect(screen.getByTestId('health-count-needs_attention')).toHaveTextContent('İlgi istiyor1');
    const rows = screen.getAllByTestId('plant-stats-row');
    expect(rows[0]).toHaveTextContent('Fesleğen');
    expect(rows[0]).toHaveTextContent('%83');
    expect(rows[1]).toHaveTextContent('—');
    expect(screen.queryByTestId('stats-overdue')).not.toBeInTheDocument();
  });

  it('dönem değişince yeniden yükler; zamanında oranı yoksa açıklama gösterir', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/stats?days=30': { body: stats() },
      'GET /api/stats?days=7': { body: stats({ periodDays: 7, wateredCount: 2, onTimePercent: null, overdueNow: 1 }) },
    });
    renderPage(<StatisticsPage />);

    await userEvent.click(await screen.findByTestId('period-7'));

    expect(await screen.findByText('Henüz yeterli kayıt yok')).toBeInTheDocument();
    expect(screen.getByTestId('stat-watered')).toHaveTextContent('2');
    expect(screen.getByTestId('stats-overdue')).toHaveTextContent('Şu an 1 bitkinin sulaması gecikmiş.');
    expect(screen.getByTestId('period-7')).toBeChecked();
  });

  it('grafik seçilen dönemi gösterir: 1 ayda her güne bir sütun, tabloya çevrilebilir', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: demoUser }, 'GET /api/stats?days=30': { body: stats() } });
    renderPage(<StatisticsPage />);

    const bars = await screen.findAllByTestId('activity-bar');
    expect(bars).toHaveLength(30);
    expect(within(screen.getByTestId('activity-chart')).getByRole('heading')).toHaveTextContent('Günlük bakım');
    expect(bars[29]).toHaveAccessibleName('21 Ara: 3 sulama, 0 gübreleme');

    await userEvent.hover(bars[28]);
    expect(screen.getByRole('tooltip')).toHaveTextContent('20 Ara');
    expect(bars[28]).toHaveClass('tip-end');

    await userEvent.click(screen.getByTestId('chart-table-toggle'));
    const table = screen.getByTestId('activity-table');
    expect(within(table).getAllByRole('row')).toHaveLength(31);
    expect(within(table).getByRole('columnheader', { name: 'Gün' })).toBeInTheDocument();
  });

  it('1 yıl seçilince grafik aylara geçer; kırpılmış ilk ay tarih aralığıyla yazılır', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/stats?days=30': { body: stats() },
      'GET /api/stats?days=365': { body: stats({ periodDays: 365, from: '2025-12-22', activityUnit: 'MONTH', activity: months }) },
    });
    renderPage(<StatisticsPage />);

    await screen.findAllByTestId('activity-bar');
    await userEvent.click(screen.getByTestId('period-365'));

    expect(await screen.findByText('Aylık bakım')).toBeInTheDocument();
    const bars = screen.getAllByTestId('activity-bar');
    expect(bars).toHaveLength(13);
    expect(bars[0]).toHaveAccessibleName('22 Ara – 31 Ara: 1 sulama, 0 gübreleme');
    expect(bars[2]).toHaveAccessibleName('Şubat 2026: 4 sulama, 1 gübreleme');
    expect(bars[12]).toHaveAccessibleName('1 Ara – 21 Ara: 5 sulama, 0 gübreleme');
  });

  it('sütun adları birime göre yazılır', () => {
    expect(bucketLabel('DAY', { start: '2026-12-14', end: '2026-12-14', watered: 0, fertilized: 0 })).toBe('14 Ara');
    expect(bucketLabel('WEEK', { start: '2026-12-07', end: '2026-12-13', watered: 0, fertilized: 0 })).toBe('7 Ara – 13 Ara');
    expect(bucketLabel('MONTH', { start: '2026-02-01', end: '2026-02-28', watered: 0, fertilized: 0 })).toBe('Şubat 2026');
    // Eksen: geçen yılın ayı yılıyla yazılır, bu yılınki yalnızca ay adıyla.
    expect(axisLabel('MONTH', months[0], '2026-12-21')).toBe('Ara 2025');
    expect(axisLabel('MONTH', months[12], '2026-12-21')).toBe('Ara');
    expect(axisLabel('DAY', days[29], '2026-12-21')).toBe('21 Ara');
  });

  it('grafik üst sınırı çift sayıya yuvarlanır, en az 2 olur', () => {
    expect(chartMax([])).toBe(2);
    expect(chartMax([{ start: '2026-12-14', end: '2026-12-14', watered: 4, fertilized: 1 }])).toBe(6);
    expect(chartMax([{ start: '2026-12-14', end: '2026-12-20', watered: 6, fertilized: 0 }])).toBe(6);
  });
});
