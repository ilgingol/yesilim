import { describe, expect, it } from 'vitest';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { StatisticsPage, chartMax } from './StatisticsPage';
import { demoUser, mockApi, renderPage, signIn } from '../test/utils';
import type { Statistics } from '../types';

const weeks = Array.from({ length: 12 }, (_, i) => ({
  weekStart: new Date(Date.UTC(2026, 8, 28 + i * 7)).toISOString().slice(0, 10),
  watered: i === 11 ? 3 : 1,
  fertilized: i === 10 ? 1 : 0,
}));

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
  weekly: weeks,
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

  it('haftalık grafik erişilebilir etiketler taşır ve tabloya çevrilebilir', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: demoUser }, 'GET /api/stats?days=30': { body: stats() } });
    renderPage(<StatisticsPage />);

    const bars = await screen.findAllByTestId('week-bar');
    expect(bars).toHaveLength(12);
    expect(bars[11]).toHaveAccessibleName('14 Ara haftası: 3 sulama, 0 gübreleme');

    await userEvent.hover(bars[10]);
    expect(screen.getByRole('tooltip')).toHaveTextContent('7 Ara haftası');

    await userEvent.click(screen.getByTestId('chart-table-toggle'));
    const table = screen.getByTestId('weekly-table');
    expect(within(table).getAllByRole('row')).toHaveLength(13);
    expect(within(table).getByText('14 Ara haftası').closest('tr')).toHaveTextContent('30');
  });

  it('grafik üst sınırı çift sayıya yuvarlanır, en az 2 olur', () => {
    expect(chartMax([])).toBe(2);
    expect(chartMax([{ weekStart: '2026-12-14', watered: 4, fertilized: 1 }])).toBe(6);
    expect(chartMax([{ weekStart: '2026-12-14', watered: 6, fertilized: 0 }])).toBe(6);
  });
});
