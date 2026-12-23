import { describe, expect, it } from 'vitest';
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { TodayPage } from './TodayPage';
import { demoUser, mockApi, renderPage, signIn } from '../test/utils';
import type { Plant, PlantWithPlan, TodaySummary } from '../types';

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

const planted = (overrides: Partial<Plant>, nextWatering: string): PlantWithPlan => ({
  plant: {
    id: 1, name: 'Fesleğen', species: null, wateringIntervalDays: 10, outdoor: false, lastWatered: '2026-12-16',
    fertilizingIntervalDays: null, lastFertilized: null, speciesId: null, health: 'HEALTHY', photoUpdatedAt: null, ...overrides,
  },
  plan: { nextWatering, reason: 'Normal sulama takvimi', cause: 'NORMAL' },
  fertilizing: null,
});

describe('TodayPage', () => {
  it('bugünkü işleri gösterir', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/plants': { body: [] },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } },
      'GET /api/today': {
        body: summary({
          tasks: [{ plantId: 1, plantName: 'Fesleğen', type: 'WATERED', dueDate: '2026-12-21', reason: 'Sulama gecikti', overdue: true }],
        }),
      },
    });
    renderPage(<TodayPage />);

    const tasks = await screen.findByTestId('today-tasks');
    expect(within(tasks).getByText('Fesleğen')).toBeInTheDocument();
    expect(within(tasks).getByText('Gecikti')).toBeInTheDocument();
    expect(screen.getByTestId('today-summary')).toHaveTextContent('Bugün 1 bakım işi var.');
  });

  it('"Suladım" işlemi kaydeder ve paneli yeniler', async () => {
    signIn();
    let todayCalls = 0;
    const fetchMock = mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/plants': { body: [] },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } },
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
      'GET /api/plants': { body: [] },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } },
      'GET /api/today': { body: summary({ plantCount: 0 }) },
    });
    renderPage(<TodayPage />);

    expect(await screen.findByTestId('no-plants')).toHaveTextContent('Henüz bitki eklemediniz');
  });

  it('hava tahmini yoksa bunu açıkça söyler', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/plants': { body: [] },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } },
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
      'GET /api/plants': { body: [] },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } },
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
      'GET /api/plants': { body: [] },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } },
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
    expect(screen.getByTestId('season-badge')).toHaveTextContent('KışTüm bitkiler · Sulama aralıkları %50 uzatıldı');
    expect(screen.getByTestId('weather-rules')).toHaveTextContent('Günde 5 mm ve üstü yağmur beklenirse yalnızca dış mekân bitkilerinin sulaması ertelenir; daha hafif yağmur planı değiştirmez');
    await userEvent.click(screen.getByTestId('week-day-2026-12-22'));
    expect(screen.getByTestId('week-detail')).toHaveTextContent('64 km/s');
  });

  it('havanın hangi bitkiyi nasıl etkilediğini hem hava bölümünde hem bitki kartında gösterir', async () => {
    signIn();
    const tomato = planted({ id: 2, name: 'Domates', outdoor: true }, '2026-12-23');
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } },
      'GET /api/plants': { body: [
        { ...tomato, plan: { nextWatering: '2026-12-23', reason: 'Yağmur bekleniyor, sulama 1 gün ertelendi', cause: 'RAIN' } },
        planted({ id: 1, name: 'Fesleğen' }, '2026-12-24'),
      ] },
      'GET /api/today': { body: summary() },
    });
    renderPage(<TodayPage />);

    const effect = await screen.findByTestId('weather-effect');
    expect(effect).toHaveTextContent('Domates · Yağmur bekleniyor, sulama 1 gün ertelendi');
    const tiles = screen.getAllByTestId('plant-tile');
    const chips = tiles.map((t) => within(t).getByTestId('tile-weather').textContent?.trim());
    expect(chips).toEqual(expect.arrayContaining(['Yağmur: ertelendi', 'İç mekân']));
  });

  it('ilkbaharda ve havanın planı değiştirmediği haftada bunu açıkça söyler', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: demoUser },
      'GET /api/plants': { body: [planted({}, '2026-12-24')] },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } },
      'GET /api/today': { body: summary({ season: 'SPRING' }) } });
    renderPage(<TodayPage />);

    expect(await screen.findByTestId('weather-no-change')).toHaveTextContent('Bu hafta hava, bitkilerinizin planını değiştirmiyor.');
    expect(screen.queryByTestId('weather-effect')).not.toBeInTheDocument();
  });

  it('uyarı yoksa uyarı alanı hiç görünmez', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: demoUser },
      'GET /api/plants': { body: [] },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } }, 'GET /api/today': { body: summary() } });
    renderPage(<TodayPage />);

    await screen.findByTestId('today-hero');
    expect(screen.queryByTestId('weather-alerts')).not.toBeInTheDocument();
  });

  it('büyük rakamda şu anki sıcaklığı, altında hissedileni ve günün en yüksek/en düşüğünü gösterir', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/plants': { body: [] },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } },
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
    expect(screen.getByTestId('today-outlook')).toHaveTextContent('Gün içinde: don');
  });

  it('anlık hava alınamazsa günün en yüksek sıcaklığını gösterir', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: demoUser },
      'GET /api/plants': { body: [] },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } }, 'GET /api/today': { body: summary() } });
    renderPage(<TodayPage />);

    await screen.findByTestId('today-weather');
    expect(screen.getByTestId('today-temperature')).toHaveTextContent('8°');
    expect(screen.getByTestId('today-weather')).not.toHaveTextContent('şu an');
  });

  it('gece beklenen donu şu anki hava gibi göstermez', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/plants': { body: [] },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } },
      'GET /api/today': {
        body: summary({
          current: { temperature: 9, feelsLike: 7, windKmh: 3, source: 'Open-Meteo' },
          weather: { date: '2026-12-21', maxTemperature: 9, minTemperature: -1, precipitationMm: 0 },
        }),
      },
    });
    renderPage(<TodayPage />);

    const weather = await screen.findByTestId('today-weather');
    expect(within(weather).queryByLabelText('Don')).not.toBeInTheDocument();
    expect(within(weather).getByLabelText('Sıcaklık')).toBeInTheDocument();
  });

  it('bitkileri resimli gösterir; ilgi isteyen önce, sonra suyu en az kalan gelir', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } },
      'GET /api/plants': {
        body: [
          planted({ id: 1, name: 'Aloe' }, '2026-12-26'),
          planted({ id: 2, name: 'Nane', lastWatered: '2026-12-11' }, '2026-12-21'),
          planted({ id: 3, name: 'Kaktüs', health: 'SICK' }, '2026-12-26'),
        ],
      },
      'GET /api/today': { body: summary({ needsAttention: [{ plantId: 3, plantName: 'Kaktüs', health: 'SICK' }] }) },
    });
    renderPage(<TodayPage />);

    const tiles = await screen.findAllByTestId('plant-tile');
    expect(tiles.map((t) => t.querySelector('strong')?.textContent)).toEqual(['Kaktüs', 'Nane', 'Aloe']);
    expect(tiles[0]).toHaveAttribute('href', '/bitkiler/3');
    expect(tiles[0]).toHaveTextContent('Hasta');
    expect(tiles[1]).toHaveTextContent('Bugün sulanacak');
    expect(within(tiles[1]).getByRole('meter')).toHaveAttribute('aria-valuenow', '0');
    expect(within(tiles[2]).getByRole('meter')).toHaveAttribute('aria-valuenow', '50');
    expect(screen.getByTestId('today-summary')).toHaveTextContent('Kaktüs ilgi bekliyor.');
  });

  it('yapılacak iş varsa işleri bitkilerin önüne alır', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/species': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } },
      'GET /api/plants': { body: [planted({}, '2026-12-21')] },
      'GET /api/today': {
        body: summary({ tasks: [{ plantId: 1, plantName: 'Fesleğen', type: 'WATERED', dueDate: '2026-12-21', reason: 'Normal sulama takvimi', overdue: false }] }),
      },
    });
    renderPage(<TodayPage />);

    const tile = await screen.findByTestId('plant-tile');
    const tasks = screen.getByTestId('today-tasks');
    expect(tasks.compareDocumentPosition(tile) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });

  it('haftalık planda güne tıklayınca o günün bakımını ve nedenini gösterir; ay sonunu aşan haftada iki ayı da ister', async () => {
    signIn();
    const entry = (date: string, plantName: string) => ({ date, plantId: 1, plantName, type: 'WATERED', status: 'PLANNED' });
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/species': { body: [] },
      'GET /api/plants': { body: [{ ...planted({}, '2026-12-30'), plan: { nextWatering: '2026-12-30', reason: 'Yağmur nedeniyle ertelendi', cause: 'RAIN' } }] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-29', entries: [entry('2026-12-02', 'Eski'), entry('2026-12-30', 'Fesleğen')] } },
      'GET /api/calendar?month=2027-01': { body: { month: '2027-01', today: '2026-12-29', entries: [entry('2027-01-02', 'Fesleğen'), entry('2027-01-20', 'Uzak')] } },
      'GET /api/today': { body: summary({ date: '2026-12-29', forecast: [] }) },
    });
    renderPage(<TodayPage />);

    await userEvent.click(await screen.findByTestId('week-day-2026-12-30'));
    expect(await screen.findByTestId('week-entry')).toHaveTextContent('Fesleğen Sulama · Yağmur nedeniyle ertelendi');
    await userEvent.click(screen.getByTestId('week-day-2027-01-02'));
    expect(screen.getByTestId('week-entry')).toHaveTextContent('Fesleğen');
    await userEvent.click(screen.getByTestId('week-day-2027-01-01'));
    expect(screen.getByTestId('week-detail')).toHaveTextContent('Bu gün bakım yok');
  });

  it('"Hepsini yaptım" bütün işleri kaydeder; kaydedilemeyeni söyler', async () => {
    signIn();
    const task = (plantId: number, type: 'WATERED' | 'FERTILIZED') =>
      ({ plantId, plantName: `Bitki ${plantId}`, type, dueDate: '2026-12-21', reason: '', overdue: false });
    const fetchMock = mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/species': { body: [] },
      'GET /api/plants': { body: [] },
      'GET /api/calendar?month=2026-12': { body: { month: '2026-12', today: '2026-12-21', entries: [] } },
      'GET /api/today': { body: summary({ tasks: [task(1, 'WATERED'), task(2, 'FERTILIZED')] }) },
      'POST /api/plants/1/water': { status: 500, body: { detail: 'Hata' } },
      'POST /api/plants/2/fertilize': { body: { id: 2 } },
    });
    renderPage(<TodayPage />);

    await userEvent.click(await screen.findByTestId('complete-all'));

    expect(await screen.findByTestId('toast')).toHaveTextContent('1 bakım işi kaydedilemedi');
    expect(fetchMock).toHaveBeenCalledWith('/api/plants/2/fertilize', expect.objectContaining({ method: 'POST' }));
  });
});
