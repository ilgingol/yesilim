import type { ReactElement } from 'react';
import { render } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { vi } from 'vitest';
import { AuthProvider } from '../auth';
import { ToastProvider } from '../components/Toast';
import type { User } from '../types';

export const demoUser: User = {
  id: 1,
  email: 'demo@ornek.com',
  displayName: 'Ilgın Demo',
  location: { cityName: 'Ankara', latitude: 39.92, longitude: 32.85 },
};

type Handler = (init: RequestInit | undefined, url: string) => { status?: number; body?: unknown };

/**
 * fetch'i sahte bir API ile değiştirir. Anahtar "GET /api/today" biçimindedir.
 * Tanımsız bir istek testi başarısız kılar; böylece beklenmeyen çağrılar fark edilir.
 */
export function mockApi(routes: Record<string, Handler | { status?: number; body?: unknown }>) {
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    const key = `${init?.method ?? 'GET'} ${url}`;
    const route = routes[key];
    if (!route) throw new Error(`Beklenmeyen istek: ${key}`);
    const { status = 200, body } = typeof route === 'function' ? route(init, url) : route;
    return new Response(body === undefined ? null : JSON.stringify(body), {
      status,
      headers: { 'Content-Type': 'application/json' },
    });
  });
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

/** Geçerli bir oturum token'ı saklar (AuthProvider açılışta /api/auth/me ile doğrular). */
export function signIn() {
  localStorage.setItem('yesilim.token', JSON.stringify({
    value: 'test-token',
    expiresAt: new Date(Date.now() + 3_600_000).toISOString(),
  }));
}

/** Sayfayı uygulamadaki sağlayıcılar ve yönlendirici ile birlikte çizer. */
export function renderPage(ui: ReactElement, { path = '/', route = '/' } = {}) {
  return render(
    <MemoryRouter initialEntries={[route]}>
      <AuthProvider>
        <ToastProvider>
          <Routes>
            <Route path={path} element={ui} />
            <Route path="*" element={<div data-testid="navigated" />} />
          </Routes>
        </ToastProvider>
      </AuthProvider>
    </MemoryRouter>,
  );
}
