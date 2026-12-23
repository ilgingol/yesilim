import { describe, expect, it } from 'vitest';
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { RegisterPage } from './RegisterPage';
import { demoUser, feslegen, mockApi, monstera, renderPage } from '../test/utils';

const token = { accessToken: 'yeni-token', tokenType: 'Bearer', expiresAt: new Date(Date.now() + 3_600_000).toISOString() };
const izmir = { name: 'İzmir', region: 'İzmir', country: 'Türkiye', latitude: 38.42, longitude: 27.14 };
const page = () => renderPage(<RegisterPage />, { path: '/kayit', route: '/kayit' });

async function fillAccount() {
  await userEvent.type(screen.getByLabelText('Adınız'), 'Ayşe Yılmaz');
  await userEvent.type(screen.getByLabelText('E-posta'), 'ayse@ornek.com');
  await userEvent.type(screen.getByLabelText(/^Şifre/), 'gizli-sifre-1');
  await userEvent.click(screen.getByTestId('register-submit'));
}

const step = () => within(screen.getByTestId('register-steps')).getByRole('listitem', { current: 'step' });

describe('RegisterPage', () => {
  it('üç adımda hesap, şehir ve ilk bitkiyi oluşturur', async () => {
    const fetchMock = mockApi({
      'POST /api/auth/register': { status: 201, body: { ...demoUser, id: 7 } },
      'POST /api/auth/login': { body: token },
      'GET /api/auth/me': { body: demoUser },
      'GET /api/cities?query=izm': { body: [izmir] },
      'PUT /api/me/location': { body: { ...demoUser, location: { cityName: 'İzmir', latitude: 38.42, longitude: 27.14 } } },
      'GET /api/species': { body: [feslegen, monstera] },
      'POST /api/plants': { status: 201, body: { id: 1 } },
    });
    page();
    expect(step()).toHaveTextContent('Hesap');

    await fillAccount();

    // 2. adım: varsayılan şehir gösterilir, yenisi seçilir
    expect(await screen.findByTestId('register-city')).toHaveTextContent('Ankara');
    expect(step()).toHaveTextContent('Konum');
    await userEvent.type(screen.getByLabelText('Şehir ara'), 'izm');
    await userEvent.click(screen.getByTestId('city-search-button'));
    await userEvent.click(await screen.findByRole('button', { name: 'Seç' }));
    expect(await screen.findByTestId('location-next')).toHaveTextContent('İzmir ile devam');
    await userEvent.click(screen.getByTestId('location-next'));

    // 3. adım: katalogdan tür seçilince ad ve sulama aralığı dolar
    expect(step()).toHaveTextContent('İlk bitki');
    expect(screen.getByTestId('first-plant-save')).toBeDisabled();
    await userEvent.click(await screen.findByRole('button', { name: /Fesleğen/ }));
    expect(screen.getByLabelText('Bitkinin adı')).toHaveValue('Fesleğen');
    await userEvent.click(screen.getByTestId('first-plant-save'));

    await waitFor(() => expect(fetchMock.mock.calls.filter(([url]) => url === '/api/auth/me').length).toBe(2));
    const created = JSON.parse(String(fetchMock.mock.calls.find(([url, i]) => url === '/api/plants' && i?.method === 'POST')?.[1]?.body));
    expect(created).toMatchObject({ name: 'Fesleğen', speciesId: feslegen.id, wateringIntervalDays: feslegen.wateringIntervalDays, outdoor: false });
    expect(localStorage.getItem('yesilim.token')).toContain('yeni-token');
  });

  it('e-posta kayıtlıysa ilk adımda kalır ve hatayı gösterir', async () => {
    const fetchMock = mockApi({
      'POST /api/auth/register': { status: 409, body: { status: 409, detail: 'ayse@ornek.com adresi zaten kayıtlı' } },
    });
    page();

    await fillAccount();

    expect(await screen.findByTestId('register-error')).toHaveTextContent('zaten kayıtlı');
    expect(step()).toHaveTextContent('Hesap');
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('şehir ve ilk bitki adımları atlanabilir', async () => {
    const fetchMock = mockApi({
      'POST /api/auth/register': { status: 201, body: demoUser },
      'POST /api/auth/login': { body: token },
      'GET /api/auth/me': { body: { ...demoUser, location: { cityName: 'İstanbul', latitude: 41.01, longitude: 28.98 }, locationChosen: false } },
      'GET /api/species': { body: [feslegen] },
    });
    page();

    await fillAccount();
    expect(await screen.findByTestId('location-default-note')).toHaveTextContent('şimdilik İstanbul için');
    expect(screen.getByTestId('location-next')).toHaveTextContent('Şimdilik atla');
    await userEvent.click(screen.getByTestId('location-next'));
    await userEvent.click(await screen.findByTestId('first-plant-skip'));

    await waitFor(() => expect(fetchMock.mock.calls.filter(([url]) => url === '/api/auth/me').length).toBe(2));
    expect(fetchMock.mock.calls.some(([url]) => url === '/api/plants')).toBe(false);
  });
});
