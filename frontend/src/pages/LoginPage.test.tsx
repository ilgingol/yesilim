import { describe, expect, it } from 'vitest';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { LoginPage } from './LoginPage';
import { adminUser, demoUser, gardenerUser, mockApi, renderApp, renderPage } from '../test/utils';
import { tokenStore } from '../api';

const token = { body: { accessToken: 'yeni-token', tokenType: 'Bearer', expiresAt: '2099-01-01T00:00:00Z' } };

async function signInAs(role: 'user' | 'gardener') {
  await userEvent.click(await screen.findByTestId(`login-role-${role}`));
  await userEvent.type(screen.getByLabelText('E-posta'), 'demo@ornek.com');
  await userEvent.type(screen.getByLabelText('Şifre'), 'gizli-sifre-123');
  await userEvent.click(screen.getByTestId('login-submit'));
}

describe('LoginPage', () => {
  it('Kullanıcı seçili gelir; rol seçimi düğmeyi ve açıklamayı değiştirir', async () => {
    renderPage(<LoginPage />, { path: '/giris', route: '/giris' });

    expect(await screen.findByTestId('login-role-user')).toBeChecked();
    await userEvent.click(screen.getByTestId('login-role-gardener'));
    expect(screen.getByTestId('login-submit')).toHaveTextContent('Bahçıvan olarak giriş yap');
    expect(screen.getByText('Gelen soruları yanıtlamak ve kataloğu düzenlemek için giriş yapın.')).toBeInTheDocument();
  });

  it('ziyaretçiye yönetici seçeneği gösterilmez: yalnızca Kullanıcı ve Bahçıvan sekmeleri vardır', async () => {
    renderPage(<LoginPage />, { path: '/giris', route: '/giris' });

    const tabs = within(await screen.findByRole('group', { name: 'Hangi rolle giriyorsunuz?' })).getAllByRole('radio');
    expect(tabs.map((tab) => tab.closest('label')?.textContent)).toEqual(['Kullanıcı', 'Bahçıvan']);
    expect(screen.queryByTestId('login-role-admin')).not.toBeInTheDocument();
    expect(within(screen.getByTestId('auth-roles')).queryByText('Yönetici')).not.toBeInTheDocument();
  });

  it('yönetici paneline gitmek isteyen ziyaretçi girişe alınır; sekme yine Kullanıcı gelir', async () => {
    mockApi({});
    renderApp('/yonetim');

    expect(await screen.findByTestId('login-role-user')).toBeChecked();
  });

  it('yönetici sekme seçmeden giriş yapar ve uyarı almadan kendi paneline alınır', async () => {
    mockApi({
      'POST /api/auth/login': token, 'GET /api/auth/me': { body: adminUser },
      'GET /api/admin/overview': { status: 503, body: { status: 503, detail: 'Geçici sorun' } },
    });
    renderApp('/giris');
    await signInAs('user');

    expect(await screen.findByTestId('panel-admin')).toBeInTheDocument();
    expect(screen.queryByText(/hesabı değil/)).not.toBeInTheDocument();
  });

  it('roller ayrıdır: bahçıvan "Kullanıcı"yı seçse de kendi panelinde başlar ve uyarılır', async () => {
    mockApi({
      'POST /api/auth/login': token, 'GET /api/auth/me': { body: gardenerUser },
      'GET /api/gardener/questions': { body: [] },
    });
    renderApp('/giris');
    await signInAs('user');

    expect(await screen.findByTestId('panel-gardener')).toBeInTheDocument();
    expect(screen.queryByTestId('to-my-plants')).not.toBeInTheDocument();
    expect(await screen.findByText(/kullanıcı hesabı değil/)).toBeInTheDocument();
  });

  it('bahçıvan kullanıcı sayfasına giderse kendi paneline yönlendirilir', async () => {
    tokenStore.set({ accessToken: 'eski', tokenType: 'Bearer', expiresAt: '2099-01-01T00:00:00Z' });
    mockApi({ 'GET /api/auth/me': { body: gardenerUser }, 'GET /api/gardener/questions': { body: [] } });
    renderApp('/bitkiler');

    expect(await screen.findByTestId('panel-gardener')).toBeInTheDocument();
  });

  it('başarılı girişte token saklanır ve ana sayfaya gidilir', async () => {
    mockApi({
      'POST /api/auth/login': (init) => {
        expect(JSON.parse(String(init?.body))).toEqual({ email: 'demo@ornek.com', password: 'gizli-sifre-123' });
        return { body: { accessToken: 'yeni-token', tokenType: 'Bearer', expiresAt: '2099-01-01T00:00:00Z' } };
      },
      'GET /api/auth/me': { body: demoUser },
    });
    renderPage(<LoginPage />, { path: '/giris', route: '/giris' });

    await userEvent.type(screen.getByLabelText('E-posta'), 'demo@ornek.com');
    await userEvent.type(screen.getByLabelText('Şifre'), 'gizli-sifre-123');
    await userEvent.click(screen.getByTestId('login-submit'));

    expect(await screen.findByTestId('navigated')).toBeInTheDocument();
    expect(localStorage.getItem('yesilim.token')).toContain('yeni-token');
  });

  it('hatalı bilgide sunucunun mesajı gösterilir', async () => {
    mockApi({
      'POST /api/auth/login': { status: 401, body: { title: 'Giriş başarısız', detail: 'E-posta veya şifre hatalı' } },
    });
    renderPage(<LoginPage />, { path: '/giris', route: '/giris' });

    await userEvent.type(screen.getByLabelText('E-posta'), 'demo@ornek.com');
    await userEvent.type(screen.getByLabelText('Şifre'), 'yanlis-sifre');
    await userEvent.click(screen.getByTestId('login-submit'));

    expect(await screen.findByTestId('login-error')).toHaveTextContent('E-posta veya şifre hatalı');
    expect(localStorage.getItem('yesilim.token')).toBeNull();
  });
});
