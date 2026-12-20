import { describe, expect, it } from 'vitest';
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { TodayPage } from './TodayPage';
import { demoUser, mockApi, renderPage, signIn } from '../test/utils';
import type { TodaySummary } from '../types';

const summary = (overrides: Partial<TodaySummary> = {}): TodaySummary => ({
  date: '2026-12-21',
  location: demoUser.location,
  season: 'WINTER',
  alerts: [],
  current: null,
  needsAttention: [],
  weather: { date: '2026-12-21', maxTemperature: 8, precipitationMm: 0 },
  forecast: [{ date: '2026-12-21', maxTemperature: 8, precipitationMm: 0 }],
  tasks: [],
  upcoming: [],
  plantCount: 2,
  ...overrides,
});

describe('TodayPage', () => {
  it('bugünkü işleri ve yaklaşanları gösterir', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/today': {
        body: summary({
          tasks: [{ plantId: 1, plantName: 'Fesleğen', type: 'WATERED', dueDate: '2026-12-21', reason: 'Sulama gecikti', overdue: true }],
          upcoming: [{ plantId: 2, plantName: 'Aloe', type: 'FERTILIZED', dueDate: '2026-12-23', reason: 'Normal gübreleme takvimi', overdue: false }],
        }),
      },
    });
    renderPage(<TodayPage />);

    const tasks = await screen.findByTestId('today-tasks');
    expect(within(tasks).getByText('Fesleğen')).toBeInTheDocument();
    expect(within(tasks).getByText('Gecikti')).toBeInTheDocument();
    expect(within(screen.getByTestId('upcoming-tasks')).getByText('2 gün sonra')).toBeInTheDocument();
    expect(screen.getByTestId('today-summary')).toHaveTextContent('Bugün 1 bakım işi var.');
  });

  it('"Suladım" işlemi kaydeder ve paneli yeniler', async () => {
    signIn();
    let todayCalls = 0;
    const fetchMock = mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/today': () => {
        todayCalls++;
        return {
          body: summary({
            tasks: todayCalls === 1
              ? [{ plantId: 1, plantName: 'Fesleğen', type: 'WATERED', dueDate: '2026-12-21', reason: 'Normal sulama takvimi', overdue: false }]
              : [],
          }),
        };
      },
      'POST /api/plants/1/water': { body: { id: 1 } },
    });
    renderPage(<TodayPage />);

    await userEvent.click(await screen.findByTestId('water-1'));

    expect(await screen.findByTestId('all-done')).toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledWith('/api/plants/1/water', expect.objectContaining({ method: 'POST' }));
    expect(await screen.findByTestId('toast')).toHaveTextContent('Fesleğen: sulandı olarak kaydedildi');
  });

  it('bitkisi olmayan kullanıcıya ilk bitkiyi eklemeyi önerir', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/today': { body: summary({ plantCount: 0 }) },
    });
    renderPage(<TodayPage />);

    expect(await screen.findByTestId('no-plants')).toHaveTextContent('Henüz bitki eklemediniz');
  });

  it('hava tahmini yoksa bunu açıkça söyler', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/today': { body: summary({ weather: null, forecast: [] }) },
    });
    renderPage(<TodayPage />);

    expect(await screen.findByTestId('forecast-unavailable')).toBeInTheDocument();
    expect(screen.getByTestId('today-weather')).toHaveTextContent('Bugünün tahmini yok');
  });

  it('sunucu hatasında tekrar deneme imkânı verir', async () => {
    signIn();
    let fail = true;
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/today': () => (fail ? { status: 503, body: { detail: 'Servis geçici olarak kullanılamıyor' } } : { body: summary() }),
    });
    renderPage(<TodayPage />);

    expect(await screen.findByRole('alert')).toHaveTextContent('Servis geçici olarak kullanılamıyor');
    fail = false;
    await userEvent.click(screen.getByText('Tekrar dene'));
    await waitFor(() => expect(screen.getByTestId('all-done')).toBeInTheDocument());
  });

  it('hava uyarılarını, etkilenen bitkileri ve mevsimi gösterir', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/today': {
        body: summary({
          forecast: [
            { date: '2026-12-21', maxTemperature: 8, minTemperature: 1, precipitationMm: 0, maxWindKmh: 12 },
            { date: '2026-12-22', maxTemperature: 4, minTemperature: -3, precipitationMm: 0, maxWindKmh: 64 },
          ],
          alerts: [
            { type: 'FROST', severity: 'DANGER', date: '2026-12-22', title: 'Don uyarısı',
              message: 'Yarın en düşük -3°C bekleniyor (genellikle sabaha karşı).', plantNames: ['Biberiye', 'Domates'] },
            { type: 'STORM', severity: 'WARNING', date: '2026-12-22', title: 'Fırtına',
              message: 'Yarın rüzgâr 64 km/s hıza ulaşabilir.', plantNames: ['Biberiye', 'Domates'] },
          ],
        }),
      },
    });
    renderPage(<TodayPage />);

    const frost = await screen.findByTestId('alert-frost');
    expect(frost).toHaveAttribute('role', 'alert');
    expect(frost).toHaveTextContent('Don uyarısı');
    expect(within(frost).getByText('Domates')).toBeInTheDocument();
    expect(screen.getByTestId('alert-storm')).toHaveAttribute('role', 'status');
    expect(screen.getByTestId('season-badge')).toHaveTextContent('Kış · Sulama aralıkları %50 uzatıldı');
    expect(within(screen.getByTestId('forecast')).getByText('64 km/s')).toBeInTheDocument();
  });

  it('uyarı yoksa uyarı alanı hiç görünmez', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: demoUser }, 'GET /api/today': { body: summary() } });
    renderPage(<TodayPage />);

    await screen.findByTestId('today-hero');
    expect(screen.queryByTestId('weather-alerts')).not.toBeInTheDocument();
  });

  it('büyük rakamda şu anki sıcaklığı, altında hissedileni ve günün en yüksek/en düşüğünü gösterir', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/today': {
        body: summary({
          current: { temperature: -0.4, feelsLike: -3.3, windKmh: 4.6, source: 'Open-Meteo' },
          weather: { date: '2026-12-21', maxTemperature: 8, minTemperature: -1.6, precipitationMm: 0 },
        }),
      },
    });
    renderPage(<TodayPage />);

    const weather = await screen.findByTestId('today-weather');
    expect(screen.getByTestId('today-temperature')).toHaveTextContent(/^0°$/);
    expect(weather).toHaveTextContent('şu an');
    expect(weather).toHaveTextContent('Hissedilen -3°');
    expect(screen.getByTestId('today-range')).toHaveTextContent('En yüksek 8° · en düşük -2°');
    expect(weather).toHaveTextContent('Rüzgâr 5 km/s');
  });

  it('anlık hava alınamazsa günün en yüksek sıcaklığını gösterir', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: demoUser }, 'GET /api/today': { body: summary() } });
    renderPage(<TodayPage />);

    await screen.findByTestId('today-weather');
    expect(screen.getByTestId('today-temperature')).toHaveTextContent('8°');
    expect(screen.getByTestId('today-weather')).not.toHaveTextContent('şu an');
  });

  it('ilgi bekleyen bitkileri listeler', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/today': {
        body: summary({
          needsAttention: [
            { plantId: 3, plantName: 'Kaktüs', health: 'SICK' },
            { plantId: 1, plantName: 'Fesleğen', health: 'NEEDS_ATTENTION' },
          ],
        }),
      },
    });
    renderPage(<TodayPage />);

    const section = await screen.findByTestId('needs-attention');
    expect(within(section).getByRole('link', { name: 'Kaktüs' })).toHaveAttribute('href', '/bitkiler/3');
    expect(within(section).getAllByTestId('health-badge').map((b) => b.textContent?.trim()))
      .toEqual(['Hasta', 'İlgi istiyor']);
  });
});
