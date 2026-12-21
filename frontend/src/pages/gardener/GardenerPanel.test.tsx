import { describe, expect, it } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { adminUser, demoUser, feslegen, gardenerUser, mockApi, renderApp, signIn } from '../../test/utils';
import type { GardenerQuestion, User } from '../../types';

const item: GardenerQuestion = {
  question: {
    id: 7, plantId: 5, plantName: 'Balkon fesleğeni', body: 'Yaprakları sarardı', createdAt: '2026-12-20T10:00:00Z', gardenerName: null,
    diagnosis: null, answer: null, suggestedIntervalDays: null, currentIntervalDays: 1, answeredAt: null, seenAt: null, appliedAt: null,
  },
  askerName: 'Ayşe', cityName: 'İzmir',
  plant: {
    speciesId: 1, species: null, outdoor: true, health: 'SICK', wateringIntervalDays: 1, lastWatered: '2026-12-20',
    fertilizingIntervalDays: null, lastFertilized: null, photoUpdatedAt: '2026-12-20T10:00:00Z',
  },
};

const routes = {
  'GET /api/auth/me': { body: gardenerUser },
  'GET /api/species': { body: [feslegen] },
  'GET /api/gardener/questions?answered=false': { body: [item] },
  'GET /api/gardener/questions?answered=true': { body: [] },
  'GET /api/gardener/questions/7': {
    body: { summary: item, recentCare: [{ type: 'WATERED', date: '2026-12-20' }, { type: 'WATERED', date: '2026-12-19' }], forecast: [] },
  },
  'GET /api/gardener/questions/7/photo': { body: new Uint8Array([0x89, 0x50, 0x4e, 0x47]) },
};

describe('Bahçıvan paneli', () => {
  it('soruyu bitkinin dosyasıyla gösterir ve sulama önerili yanıtı gönderir', async () => {
    signIn();
    const fetchMock = mockApi({ ...routes, 'PUT /api/gardener/questions/7/answer': { body: item.question } });
    renderApp('/bahcivan');

    await userEvent.click(await screen.findByTestId('inbox-row'));

    const file = await screen.findByTestId('plant-file');
    expect(file).toHaveTextContent('Sulama planı1 günde bir');
    expect(file).toHaveTextContent('Katalog önerisi2 günde bir');
    expect(screen.getByTestId('recent-care').children).toHaveLength(2);
    expect(await screen.findByTestId('plant-photo')).toHaveAttribute('alt', 'Balkon fesleğeni fotoğrafı');

    await userEvent.click(screen.getByTestId('send-answer'));
    expect(screen.getByTestId('error-diagnosis')).toBeInTheDocument();
    expect(screen.getByTestId('error-answer')).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Fazla sulama' }));
    await userEvent.type(screen.getByTestId('answer-text'), 'Toprak kurumadan sulamayın.');
    await userEvent.click(screen.getByTestId('suggest-toggle'));
    await userEvent.clear(screen.getByTestId('suggest-days'));
    await userEvent.type(screen.getByTestId('suggest-days'), '4');
    await userEvent.click(screen.getByTestId('send-answer'));

    expect(await screen.findByText('Yanıtınız kullanıcıya iletildi')).toBeInTheDocument();
    const put = fetchMock.mock.calls.find(([, init]) => init?.method === 'PUT');
    expect(JSON.parse(String(put?.[1]?.body))).toEqual({
      diagnosis: 'Fazla sulama', answer: 'Toprak kurumadan sulamayın.', suggestedIntervalDays: 4,
    });
    expect(await screen.findByTestId('inbox')).toBeInTheDocument();
  });

  it('bekleyen soru yoksa bunu söyler', async () => {
    signIn();
    mockApi({ ...routes, 'GET /api/gardener/questions?answered=false': { body: [] } });
    renderApp('/bahcivan');
    expect(await screen.findByTestId('inbox-empty')).toHaveTextContent('Bütün sorular yanıtlandı');
  });

  it.each<[string, User]>([['kullanıcı', demoUser], ['yönetici', adminUser]])('%s bahçıvan panelini açamaz ve veri istenmez', async (_, user) => {
    signIn();
    const fetchMock = mockApi({ 'GET /api/auth/me': { body: user } });
    renderApp('/bahcivan');
    expect(await screen.findByTestId('panel-forbidden')).toHaveTextContent('Bu sayfa bahçıvanlar içindir');
    expect(fetchMock.mock.calls.map(([url]) => String(url))).toEqual(['/api/auth/me']);
  });

  it('bahçıvan girişte kendi paneline gelir', async () => {
    mockApi({ ...routes, 'POST /api/auth/login': { body: { accessToken: 't', tokenType: 'Bearer', expiresAt: '2099-01-01T00:00:00Z' } } });
    renderApp('/giris');
    await userEvent.click(await screen.findByTestId('login-role-gardener'));
    await userEvent.type(await screen.findByLabelText('E-posta'), 'bahcivan@ornek.com');
    await userEvent.type(screen.getByLabelText('Şifre'), 'gizli-sifre-123');
    await userEvent.click(screen.getByTestId('login-submit'));
    expect(await screen.findByTestId('panel-gardener')).toBeInTheDocument();
    expect(await screen.findByTestId('inbox')).toBeInTheDocument();
  });

  it('çıkıştan sonra giren kişi önceki sayfadan değil kendi panelinden başlar', async () => {
    signIn();
    let me: User = demoUser;
    mockApi({
      ...routes,
      'GET /api/auth/me': () => ({ body: me }),
      'GET /api/plants': { body: [] },
      'GET /api/questions': { body: [] },
      'POST /api/auth/login': { body: { accessToken: 't', tokenType: 'Bearer', expiresAt: '2099-01-01T00:00:00Z' } },
    });
    renderApp('/sorular');
    await screen.findByTestId('ask-no-plants');
    await userEvent.click(screen.getByTestId('logout'));
    me = gardenerUser;
    await userEvent.click(await screen.findByTestId('login-role-gardener'));
    await userEvent.type(await screen.findByLabelText('E-posta'), 'bahcivan@ornek.com');
    await userEvent.type(screen.getByLabelText('Şifre'), 'gizli-sifre-123');
    await userEvent.click(screen.getByTestId('login-submit'));
    expect(await screen.findByTestId('inbox')).toBeInTheDocument();
  });

  it('girişe yönlendirilen bahçıvan girişten sonra açmak istediği sayfaya döner', async () => {
    mockApi({ ...routes, 'POST /api/auth/login': { body: { accessToken: 't', tokenType: 'Bearer', expiresAt: '2099-01-01T00:00:00Z' } } });
    renderApp('/bahcivan/katalog');
    expect(await screen.findByTestId('login-role-gardener')).toBeChecked();
    await userEvent.type(await screen.findByLabelText('E-posta'), 'bahcivan@ornek.com');
    await userEvent.type(screen.getByLabelText('Şifre'), 'gizli-sifre-123');
    await userEvent.click(screen.getByTestId('login-submit'));
    expect(await screen.findByTestId('admin-catalog')).toBeInTheDocument();
  });
});
