import { describe, expect, it } from 'vitest';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { CalendarPage } from './CalendarPage';
import { demoUser, mockApi, renderPage, signIn } from '../test/utils';
import type { CalendarMonth } from '../types';

const december: CalendarMonth = {
  month: '2026-12',
  today: '2026-12-21',
  entries: [
    { date: '2026-12-18', plantId: 1, plantName: 'Fesleğen', type: 'WATERED', status: 'DONE' },
    { date: '2026-12-21', plantId: 2, plantName: 'Domates', type: 'WATERED', status: 'OVERDUE' },
    { date: '2026-12-24', plantId: 1, plantName: 'Fesleğen', type: 'WATERED', status: 'PLANNED' },
    { date: '2026-12-24', plantId: 2, plantName: 'Domates', type: 'WATERED', status: 'PLANNED' },
    { date: '2026-12-24', plantId: 2, plantName: 'Domates', type: 'FERTILIZED', status: 'PLANNED' },
  ],
};

describe('CalendarPage', () => {
  it('ayı pazartesiden başlayan ızgarada gösterir; bugün seçili gelir', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: demoUser }, 'GET /api/calendar': { body: december } });
    renderPage(<CalendarPage />);

    expect(await screen.findByTestId('calendar-month')).toHaveTextContent('Aralık 2026');
    // 1 Aralık 2026 salı: ilk hücre (pazartesi) boş
    const cells = within(screen.getByTestId('calendar-grid')).getAllByRole('gridcell');
    expect(cells[0]).toBeEmptyDOMElement();
    expect(cells[1]).toHaveAttribute('data-testid', 'calendar-day-2026-12-01');
    expect(screen.getByTestId('calendar-day-2026-12-24')).toHaveAccessibleName(
      '24 Aralık Perşembe: 2 sulama planlandı, 1 gübreleme planlandı');
    expect(screen.getByTestId('calendar-summary')).toHaveTextContent('Bu ay 1 sulama ve 0 gübreleme yapıldı; 3 sulama ve 1 gübreleme planlı.');

    const details = screen.getByTestId('day-details');
    expect(within(details).getByText('Domates')).toBeInTheDocument();
    expect(within(details).getByText('gecikti')).toBeInTheDocument();
    expect(screen.queryByTestId('calendar-today')).not.toBeInTheDocument();
  });

  it('bir güne tıklayınca o günün bakımları listelenir', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: demoUser }, 'GET /api/calendar': { body: december } });
    renderPage(<CalendarPage />);

    await userEvent.click(await screen.findByTestId('calendar-day-2026-12-24'));

    const details = screen.getByTestId('day-details');
    expect(within(details).getAllByTestId('day-entry')).toHaveLength(3);
    expect(details).toHaveTextContent('tahmin');
    await userEvent.click(screen.getByTestId('calendar-day-2026-12-02'));
    expect(within(screen.getByTestId('day-details')).getByText('Bu gün için bakım yok.')).toBeInTheDocument();
  });

  it('aylar arasında gezinir ve bugüne döner', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/calendar': { body: december },
      'GET /api/calendar?month=2027-01': { body: { month: '2027-01', today: '2026-12-21', entries: [] } },
      'GET /api/calendar?month=2026-12': { body: december },
    });
    renderPage(<CalendarPage />);

    await userEvent.click(await screen.findByTestId('calendar-next'));
    expect(await screen.findByText('Ocak 2027')).toBeInTheDocument();
    expect(screen.queryByTestId('day-details')).not.toBeInTheDocument();

    await userEvent.click(screen.getByTestId('calendar-today'));
    expect(await screen.findByText('Aralık 2026')).toBeInTheDocument();
  });

  it('12 ay ötesine gidilemez', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/calendar': { body: { month: '2027-12', today: '2026-12-21', entries: [] } },
    });
    renderPage(<CalendarPage />);

    expect(await screen.findByTestId('calendar-next')).toBeDisabled();
    expect(screen.getByTestId('calendar-prev')).toBeEnabled();
  });
});
