import { describe, expect, it } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { LoginPage } from './LoginPage';
import { demoUser, mockApi, renderPage } from '../test/utils';

describe('LoginPage', () => {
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
