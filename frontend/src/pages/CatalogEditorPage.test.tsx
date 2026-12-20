import { describe, expect, it } from 'vitest';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { CatalogEditorPage } from './CatalogEditorPage';
import { adminUser, demoUser, feslegen, mockApi, monstera, renderPage, signIn } from '../test/utils';
import type { User } from '../types';

const gardenerUser: User = { ...demoUser, id: 5, email: 'bahcivan@ornek.com', displayName: 'Bahçıvan', role: 'GARDENER' };
const page = () => renderPage(<CatalogEditorPage />, { path: '/katalog', route: '/katalog' });

describe('CatalogEditorPage', () => {
  it.each([
    ['standart kullanıcı', demoUser],
    ['yönetici', adminUser],
  ])('%s kataloğu düzenleyemez ve katalog isteği yapılmaz', async (_, user) => {
    signIn();
    const fetchMock = mockApi({ 'GET /api/auth/me': { body: user } });
    page();

    expect(await screen.findByTestId('catalog-forbidden')).toHaveTextContent('Bu sayfa bahçıvanlar içindir');
    expect(fetchMock.mock.calls.map(([url]) => String(url))).toEqual(['/api/auth/me']);
  });

  it('yeni tür ekler; sunucunun alan hatalarını formda gösterir', async () => {
    signIn();
    let attempts = 0;
    const fetchMock = mockApi({
      'GET /api/auth/me': { body: gardenerUser },
      'GET /api/species': { body: [feslegen, monstera] },
      'POST /api/catalog/species': () => {
        attempts++;
        return attempts === 1
          ? { status: 400, body: { status: 400, detail: 'Bazı alanlar hatalı', errors: { commonName: 'Bu adda bir tür zaten var' } } }
          : { status: 201, body: { ...feslegen, id: 1000, slug: 'cin-gulu', commonName: 'Çin gülü' } };
      },
    });
    page();

    await userEvent.click(await screen.findByTestId('add-species'));
    const form = screen.getByTestId('species-form');
    // Alan hatası etikete eklendiğinde etiket metni değişir; alan baştan alınır.
    const name = within(form).getByLabelText('Tür adı');
    await userEvent.type(name, 'Fesleğen');
    await userEvent.type(within(form).getByLabelText('Bilimsel ad'), 'Ocimum');
    await userEvent.type(within(form).getByLabelText('Bakım ipucu'), 'İpucu');
    await userEvent.click(within(form).getByTestId('toxic'));
    await userEvent.click(screen.getByTestId('save-species'));

    expect(await screen.findByTestId('error-commonName')).toHaveTextContent('Bu adda bir tür zaten var');

    await userEvent.clear(name);
    await userEvent.type(name, 'Çin gülü');
    await userEvent.click(screen.getByTestId('save-species'));

    expect(await screen.findByText('Çin gülü kaydedildi')).toBeInTheDocument();
    expect(screen.queryByTestId('species-form')).not.toBeInTheDocument();
    const posted = JSON.parse(String(fetchMock.mock.calls.filter(([, i]) => i?.method === 'POST').at(-1)?.[1]?.body));
    expect(posted).toMatchObject({ commonName: 'Çin gülü', toxicToPets: true, fertilizingIntervalDays: 30 });
    expect(posted).not.toHaveProperty('slug');
  });

  it('kullanılan türün silinmesi reddedilince sunucunun açıklamasını gösterir', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: gardenerUser },
      'GET /api/species': { body: [feslegen] },
      [`DELETE /api/catalog/species/${feslegen.id}`]: {
        status: 409, body: { status: 409, detail: 'Bu türe bağlı 4 bitki var; silmek yerine bilgilerini düzenleyin' },
      },
    });
    page();

    await userEvent.click(await screen.findByTestId(`delete-species-${feslegen.id}`));
    await userEvent.click(screen.getByTestId('confirm-delete-species'));

    expect(await screen.findByText('Bu türe bağlı 4 bitki var; silmek yerine bilgilerini düzenleyin')).toBeInTheDocument();
    expect(screen.getAllByTestId('species-row')).toHaveLength(1);
  });
});
