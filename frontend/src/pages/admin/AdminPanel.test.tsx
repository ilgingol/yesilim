import { describe, expect, it, vi } from 'vitest';
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { adminUser, demoUser, mockApi, renderApp, signIn } from '../../test/utils';
import type { AdminOverview, AdminUser } from '../../types';

const overview: AdminOverview = {
  periodDays: 30,
  userCount: 12,
  adminCount: 1,
  gardenerCount: 2,
  newUsers: 3,
  activeUsers: 7,
  plantCount: 41,
  speciesCount: 32,
  wateredCount: 120,
  fertilizedCount: 18,
  health: { HEALTHY: 35, NEEDS_ATTENTION: 4, SICK: 2 },
  topSpecies: [
    { speciesId: 1, commonName: 'Fesleğen', plantCount: 9 },
    { speciesId: 8, commonName: 'Deve tabanı', plantCount: 6 },
  ],
  openQuestions: 4,
  answeredQuestions: 10,
  averageAnswerHours: 3.5,
};

const users: AdminUser[] = [
  { id: 9, email: 'yonetici@ornek.com', displayName: 'Yönetici', role: 'ADMIN', cityName: 'Ankara',
    createdAt: '2026-12-01T10:00:00Z', plantCount: 0, lastCareOn: null },
  { id: 2, email: 'ayse@ornek.com', displayName: 'Ayşe', role: 'USER', cityName: 'İzmir',
    createdAt: '2026-12-10T10:00:00Z', plantCount: 3, lastCareOn: '2026-12-20' },
];

const page = renderApp;

describe('Yönetim paneli', () => {
  it('yönetici olmayan kullanıcıya yetki mesajı gösterir ve yönetici verisi istemez', async () => {
    signIn();
    const fetchMock = mockApi({ 'GET /api/auth/me': { body: demoUser } });
    page('/yonetim');

    expect(await screen.findByTestId('panel-forbidden')).toHaveTextContent('Bu sayfa yöneticiler içindir');
    expect(fetchMock.mock.calls.map(([url]) => String(url))).toEqual(['/api/auth/me']);
  });

  it('genel bakışta uygulama geneli sayıları ve en çok yetiştirilen türleri gösterir', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: adminUser }, 'GET /api/admin/overview': { body: overview } });
    page('/yonetim');

    expect(await screen.findByTestId('admin-users-count')).toHaveTextContent('12');
    expect(screen.getByTestId('admin-users-count')).toHaveTextContent('1 yönetici · 2 bahçıvan');
    expect(screen.getByTestId('admin-active')).toHaveTextContent('7');
    expect(screen.getByTestId('admin-open-questions')).toHaveTextContent('4');
    expect(screen.getByTestId('admin-answer-time')).toHaveTextContent('3,5 saat');
    const top = within(screen.getByTestId('admin-top-species')).getAllByRole('listitem');
    expect(top[0]).toHaveTextContent('Fesleğen9');
  });

  it('kullanıcıyı bahçıvan yapar; kendi satırında rol seçimi yoktur', async () => {
    signIn();
    let appointed = false;
    const fetchMock = mockApi({
      'GET /api/auth/me': { body: adminUser },
      'GET /api/admin/users': () => ({ body: appointed ? [users[0], { ...users[1], role: 'GARDENER' }] : users }),
      'PUT /api/admin/users/2/role': () => {
        appointed = true;
        return { body: { ...demoUser, id: 2, role: 'GARDENER' } };
      },
    });
    page('/yonetim/kullanicilar');

    const rows = await screen.findAllByTestId('user-row');
    // Alt sayfadayken sekme bağlantıları doğru adrese gider ve etkin sekme işaretlenir
    expect(screen.getByTestId('panel-users')).toHaveAttribute('aria-current', 'page');
    expect(screen.getByTestId('panel-overview')).toHaveAttribute('href', '/yonetim');
    expect(screen.getByTestId('panel-overview')).not.toHaveAttribute('aria-current');
    expect(rows[0]).toHaveTextContent('(siz)');
    expect(within(rows[0]).queryByRole('combobox')).not.toBeInTheDocument();
    expect(screen.getByTestId('role-select-2')).toHaveValue('USER');

    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(true);
    await userEvent.selectOptions(screen.getByTestId('role-select-2'), 'Bahçıvan');

    // Ayşe'nin 3 bitkisi var: roller ayrı olduğundan bahçıvan olunca bitkilerini göremeyeceği sorulur
    expect(confirm).toHaveBeenCalledWith(expect.stringContaining('3 bitkisi var'));
    expect(await screen.findByText('Ayşe artık bahçıvan')).toBeInTheDocument();
    const put = fetchMock.mock.calls.find(([, init]) => init?.method === 'PUT');
    expect(JSON.parse(String(put?.[1]?.body))).toEqual({ role: 'GARDENER' });
    await waitFor(() => expect(screen.getByTestId('role-select-2')).toHaveValue('GARDENER'));
  });

  it('bitkisi olan kullanıcının rolü onay verilmezse değişmez', async () => {
    signIn();
    const fetchMock = mockApi({ 'GET /api/auth/me': { body: adminUser }, 'GET /api/admin/users': { body: users } });
    page('/yonetim/kullanicilar');
    vi.spyOn(window, 'confirm').mockReturnValue(false);

    await userEvent.selectOptions(await screen.findByTestId('role-select-2'), 'Bahçıvan');

    expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'PUT')).toBe(false);
  });

  it('kullanıcılar ada veya e-postaya göre aranır', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: adminUser }, 'GET /api/admin/users': { body: users } });
    page('/yonetim/kullanicilar');

    await userEvent.type(await screen.findByTestId('user-search'), 'AYŞE');

    expect(screen.getAllByTestId('user-row')).toHaveLength(1);
  });

  it('şehir yalnızca Kullanıcı rolündeki hesaplarda görünür; diğer rollerde konum kullanılmaz', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: adminUser }, 'GET /api/admin/users': { body: users } });
    page('/yonetim/kullanicilar');

    const [admin, user] = await screen.findAllByTestId('user-row');
    const cityOf = (row: HTMLElement) => within(row).getAllByRole('cell')[0];
    expect(cityOf(admin)).toHaveTextContent('—');
    expect(admin).not.toHaveTextContent('Ankara');
    expect(cityOf(user)).toHaveTextContent('İzmir');
  });

});
