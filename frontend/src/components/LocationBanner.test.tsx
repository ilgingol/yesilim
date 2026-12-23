import { afterEach, describe, expect, it, vi } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { LocationBanner } from './LocationBanner';
import { demoUser, mockApi, renderPage, signIn } from '../test/utils';
import type { User } from '../types';

const istanbul = { cityName: 'İstanbul', latitude: 41.01, longitude: 28.98 };

/** Tarayıcının konum servisini taklit eder: koordinat verir veya hata koduyla reddeder. */
function fakeGeolocation(result: { latitude: number; longitude: number } | { code: number }) {
  Object.defineProperty(navigator, 'geolocation', {
    configurable: true,
    value: {
      getCurrentPosition: (ok: PositionCallback, fail: PositionErrorCallback) =>
        'code' in result ? fail(result as GeolocationPositionError) : ok({ coords: result } as GeolocationPosition),
    },
  });
}

/** Şehri seçilmemiş kullanıcı; PUT /api/me/location sonrası /me güncel konumu döner. */
function apiWith(extra: Parameters<typeof mockApi>[0] = {}) {
  let me: User = { ...demoUser, location: istanbul, locationChosen: false };
  return mockApi({
    'GET /api/auth/me': () => ({ body: me }),
    'PUT /api/me/location': (init) => {
      me = { ...me, location: JSON.parse(String(init?.body)), locationChosen: true };
      return { body: me };
    },
    ...extra,
  });
}

const putBodies = (fetchMock: ReturnType<typeof mockApi>) =>
  fetchMock.mock.calls.filter(([, init]) => init?.method === 'PUT').map(([, init]) => JSON.parse(String(init?.body)));

describe('LocationBanner', () => {
  afterEach(() => {
    delete (navigator as { geolocation?: unknown }).geolocation;
  });

  it('şehrini seçmiş kullanıcıya görünmez', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: demoUser } });
    renderPage(<><LocationBanner onChanged={() => {}} /><p>sayfa</p></>);

    await screen.findByText('sayfa');
    await waitFor(() => expect(screen.queryByTestId('location-banner')).not.toBeInTheDocument());
  });

  it('varsayılan şehri onaylayınca kaybolur ve sayfayı yeniler', async () => {
    signIn();
    const onChanged = vi.fn();
    const fetchMock = apiWith();
    renderPage(<LocationBanner onChanged={onChanged} />);

    expect(await screen.findByTestId('location-banner')).toHaveTextContent('Şehrinizi henüz seçmediniz; hava İstanbul için hesaplanıyor.');
    expect(screen.getByTestId('location-confirm')).toHaveTextContent("Evet, İstanbul'dayım");
    expect(screen.getByTestId('location-search')).toHaveAttribute('href', '/ayarlar');
    await userEvent.click(screen.getByTestId('location-confirm'));

    await waitFor(() => expect(screen.queryByTestId('location-banner')).not.toBeInTheDocument());
    expect(putBodies(fetchMock)).toEqual([istanbul]);
    expect(onChanged).toHaveBeenCalledOnce();
  });

  it('"Konumumu bul" en yakın ili bulur; sunucuya yalnızca ~1 km\'ye yuvarlanmış koordinat gider', async () => {
    signIn();
    fakeGeolocation({ latitude: 39.923456, longitude: 32.856789 });
    const fetchMock = apiWith({
      'GET /api/cities/nearest?latitude=39.92&longitude=32.86': {
        body: { name: 'Ankara', region: null, country: 'Türkiye', latitude: 39.92, longitude: 32.86 },
      },
    });
    renderPage(<LocationBanner onChanged={() => {}} />);

    await userEvent.click(await screen.findByTestId('locate-button'));

    await waitFor(() => expect(screen.queryByTestId('location-banner')).not.toBeInTheDocument());
    expect(putBodies(fetchMock)).toEqual([{ cityName: 'Ankara', latitude: 39.92, longitude: 32.86 }]);
  });

  it('yakında il yoksa konum "Konumum" adıyla kaydedilir', async () => {
    signIn();
    fakeGeolocation({ latitude: 51.5074, longitude: -0.1278 });
    const fetchMock = apiWith({
      'GET /api/cities/nearest?latitude=51.51&longitude=-0.13': { status: 404, body: { status: 404, detail: 'yok' } },
    });
    renderPage(<LocationBanner onChanged={() => {}} />);

    await userEvent.click(await screen.findByTestId('locate-button'));

    await waitFor(() => expect(putBodies(fetchMock)).toEqual([{ cityName: 'Konumum', latitude: 51.51, longitude: -0.13 }]));
  });

  it('konum izni verilmezse nedenini söyler, konumu değiştirmez', async () => {
    signIn();
    fakeGeolocation({ code: 1 });
    const fetchMock = apiWith();
    renderPage(<LocationBanner onChanged={() => {}} />);

    await userEvent.click(await screen.findByTestId('locate-button'));

    expect(await screen.findByTestId('locate-error')).toHaveTextContent('Tarayıcınız konum iznini engelledi. Adres çubuğundaki site ayarlarından');
    expect(screen.getByTestId('location-banner')).toBeInTheDocument();
    expect(putBodies(fetchMock)).toEqual([]);
  });

  it('tarayıcı konum bulamıyorsa düğme gösterilmez', async () => {
    signIn();
    apiWith();
    renderPage(<LocationBanner onChanged={() => {}} />);

    expect(await screen.findByTestId('location-confirm')).toBeInTheDocument();
    expect(screen.queryByTestId('locate-button')).not.toBeInTheDocument();
  });
});
