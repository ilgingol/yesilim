import { describe, expect, it } from 'vitest';
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { SettingsPage } from './SettingsPage';
import { demoUser, gardenerUser, mockApi, renderApp, renderPage, signIn } from '../test/utils';

describe('SettingsPage', () => {
  it('adı değiştirince sunucuya kaydeder ve yeni adı gösterir; ad aynıyken düğme kapalıdır', async () => {
    signIn();
    let me = demoUser;
    const fetchMock = mockApi({
      'GET /api/auth/me': () => ({ body: me }),
      'PUT /api/me/name': (init) => {
        me = { ...demoUser, displayName: JSON.parse(String(init?.body)).displayName.trim() };
        return { body: me };
      },
    });
    renderPage(<SettingsPage />);

    const input = await screen.findByTestId('name-input');
    expect(screen.getByTestId('name-save')).toBeDisabled();
    expect(screen.getByTestId('account-email')).toHaveTextContent('demo@ornek.com');
    await userEvent.clear(input);
    await userEvent.type(input, 'Ilgın Yılmaz');
    await userEvent.click(screen.getByTestId('name-save'));

    expect(await screen.findByText('Adınız güncellendi')).toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledWith('/api/me/name', expect.objectContaining({ method: 'PUT' }));
    await waitFor(() => expect(screen.getByTestId('name-save')).toBeDisabled());
  });

  it('yeni şifreler eşleşmezse sunucuya hiç gitmeden uyarır', async () => {
    signIn();
    const fetchMock = mockApi({ 'GET /api/auth/me': { body: demoUser } });
    renderPage(<SettingsPage />);

    await userEvent.type(await screen.findByTestId('current-password'), 'gizli-sifre-123');
    await userEvent.type(screen.getByTestId('new-password'), 'yepyeni-sifre-1');
    await userEvent.type(screen.getByTestId('confirm-password'), 'yepyeni-sifre-2');
    await userEvent.click(screen.getByTestId('password-save'));

    expect(screen.getByText('Yeni şifreler eşleşmiyor')).toBeInTheDocument();
    expect(fetchMock).not.toHaveBeenCalledWith('/api/me/password', expect.anything());
  });

  it('mevcut şifre yanlışsa sunucunun mesajını alanın altında gösterir', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'PUT /api/me/password': { status: 400, body: { title: 'Geçersiz istek', detail: 'Bazı alanlar hatalı', errors: { currentPassword: 'Mevcut şifre yanlış' } } },
    });
    renderPage(<SettingsPage />);

    await userEvent.type(await screen.findByTestId('current-password'), 'yanlis-sifre');
    await userEvent.type(screen.getByTestId('new-password'), 'yepyeni-sifre-1');
    await userEvent.type(screen.getByTestId('confirm-password'), 'yepyeni-sifre-1');
    await userEvent.click(screen.getByTestId('password-save'));

    expect(await screen.findByText('Mevcut şifre yanlış')).toBeInTheDocument();
    expect(screen.getByTestId('current-password')).toHaveAttribute('aria-invalid', 'true');
  });

  it('şifre değişince formu temizler ve haber verir', async () => {
    signIn();
    let sent: unknown;
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'PUT /api/me/password': (init) => {
        sent = JSON.parse(String(init?.body));
        return { status: 204 };
      },
    });
    renderPage(<SettingsPage />);

    await userEvent.type(await screen.findByTestId('current-password'), 'gizli-sifre-123');
    await userEvent.type(screen.getByTestId('new-password'), 'yepyeni-sifre-1');
    await userEvent.type(screen.getByTestId('confirm-password'), 'yepyeni-sifre-1');
    await userEvent.click(screen.getByTestId('password-save'));

    expect(await screen.findByText(/Şifreniz değiştirildi/)).toBeInTheDocument();
    expect(sent).toEqual({ currentPassword: 'gizli-sifre-123', newPassword: 'yepyeni-sifre-1' });
    expect(screen.getByTestId('current-password')).toHaveValue('');
    expect(screen.getByTestId('confirm-password')).toHaveValue('');
  });

  it('şehir hiç seçilmediyse gösterilen şehrin varsayılan olduğunu söyler; seçildiyse söylemez', async () => {
    signIn();
    let me = { ...demoUser, locationChosen: false };
    mockApi({
      'GET /api/auth/me': () => ({ body: me }),
      'GET /api/cities?query=izmir': { body: [{ name: 'İzmir', region: 'İzmir', country: 'TR', latitude: 38.42, longitude: 27.14 }] },
      'PUT /api/me/location': () => {
        me = { ...demoUser, locationChosen: true, location: { cityName: 'İzmir', latitude: 38.42, longitude: 27.14 } };
        return { body: me };
      },
    });
    renderPage(<SettingsPage />);

    expect(await screen.findByTestId('settings-city-default')).toHaveTextContent('varsayılan şehir');
    await userEvent.type(screen.getByLabelText('Şehir ara'), 'izmir');
    await userEvent.click(screen.getByTestId('city-search-button'));
    await userEvent.click(within(await screen.findByTestId('city-results')).getByRole('button', { name: 'Seç' }));

    await waitFor(() => expect(screen.getByTestId('settings-city')).toHaveTextContent('İzmir'));
    expect(screen.queryByTestId('settings-city-default')).not.toBeInTheDocument();
  });

  it('bahçıvan panelinde "Hesabım" sayfası vardır; konum ayarı yalnızca kullanıcıdadır', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: gardenerUser } });
    renderApp('/bahcivan/hesap');

    const page = await screen.findByTestId('account-page');
    expect(screen.getByTestId('panel-account')).toHaveAttribute('aria-current', 'page');
    expect(within(page).getByTestId('name-input')).toHaveValue('Bahçıvan Ali');
    expect(within(page).getByText('Bahçıvan')).toBeInTheDocument();
    expect(within(page).getByTestId('password-form')).toBeInTheDocument();
    expect(screen.queryByTestId('settings-city')).not.toBeInTheDocument();
  });
});
