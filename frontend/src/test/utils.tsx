import type { ReactElement } from 'react';
import { render } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { vi } from 'vitest';
import { App } from '../App';
import { AuthProvider } from '../auth';
import { ToastProvider } from '../components/Toast';
import type { Species, User } from '../types';

export const demoUser: User = {
  id: 1,
  email: 'demo@ornek.com',
  displayName: 'Ilgın Demo',
  location: { cityName: 'Ankara', latitude: 39.92, longitude: 32.85 },
  role: 'USER',
  locationChosen: true,
};

export const adminUser: User = { ...demoUser, id: 9, email: 'yonetici@ornek.com', displayName: 'Yönetici', role: 'ADMIN' };

export const gardenerUser: User = { ...demoUser, id: 5, email: 'bahcivan@ornek.com', displayName: 'Bahçıvan Ali', role: 'GARDENER' };

export const feslegen: Species = {
  id: 1, slug: 'feslegen', commonName: 'Fesleğen', scientificName: 'Ocimum basilicum', category: 'HERB',
  wateringIntervalDays: 2, fertilizingIntervalDays: 21, light: 'DIRECT', difficulty: 'EASY',
  toxicToPets: false, outdoorFriendly: true, careTip: 'Çiçek tomurcuklarını koparın.',
};

export const monstera: Species = {
  id: 8, slug: 'monstera', commonName: 'Deve tabanı', scientificName: 'Monstera deliciosa', category: 'FOLIAGE',
  wateringIntervalDays: 7, fertilizingIntervalDays: 30, light: 'BRIGHT', difficulty: 'EASY',
  toxicToPets: true, outdoorFriendly: false, careTip: 'Yapraklarını nemli bezle silin.',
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
    // İkili yanıt (ör. fotoğraf). jsdom'un Blob'u Node'un Response'uyla uyumlu olmadığından bayt dizisi kullanılır.
    if (body instanceof Uint8Array) {
      return new Response(body as Uint8Array<ArrayBuffer>, { status, headers: { 'Content-Type': 'image/png' } });
    }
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

/** Uygulamanın tamamını (yönlendirme, roller, paneller) verilen adreste açar. */
export function renderApp(route = '/') {
  return render(
    <MemoryRouter initialEntries={[route]}>
      <AuthProvider>
        <ToastProvider><App /></ToastProvider>
      </AuthProvider>
    </MemoryRouter>,
  );
}
