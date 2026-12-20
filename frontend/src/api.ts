import type {
  CareEvent, City, Location, Species, Plant, PlantInput, PlantWithPlan, Problem, TodaySummary, TokenResponse, User,
} from './types';

const TOKEN_KEY = 'yesilim.token';

interface StoredToken {
  value: string;
  expiresAt: string;
}

/**
 * Erişim token'ı tarayıcıda saklanır ve süresi dolmuşsa kullanılmaz.
 * Token 8 saat geçerlidir; uygulama sayfaya dışarıdan betik yüklemez (Content-Security-Policy ile de engellenir).
 */
export const tokenStore = {
  get(): string | null {
    const raw = localStorage.getItem(TOKEN_KEY);
    if (!raw) return null;
    try {
      const token = JSON.parse(raw) as StoredToken;
      if (new Date(token.expiresAt).getTime() <= Date.now()) {
        localStorage.removeItem(TOKEN_KEY);
        return null;
      }
      return token.value;
    } catch {
      localStorage.removeItem(TOKEN_KEY);
      return null;
    }
  },
  set(token: TokenResponse) {
    localStorage.setItem(TOKEN_KEY, JSON.stringify({ value: token.accessToken, expiresAt: token.expiresAt }));
  },
  clear() {
    localStorage.removeItem(TOKEN_KEY);
  },
};

/** API hatası; sunucunun RFC 7807 yanıtındaki ayrıntıları taşır. */
export class ApiError extends Error {
  readonly status: number;
  readonly fieldErrors: Record<string, string>;

  constructor(problem: Problem) {
    super(problem.detail ?? problem.title ?? 'Beklenmeyen bir hata oluştu');
    this.status = problem.status;
    this.fieldErrors = problem.errors ?? {};
  }
}

/** Oturum geçersizleştiğinde (401) çağrılır; uygulama kullanıcıyı giriş sayfasına yönlendirir. */
let onUnauthorized: () => void = () => {};
export function setUnauthorizedHandler(handler: () => void) {
  onUnauthorized = handler;
}

let speciesCache: Promise<Species[]> | null = null;

/** Testlerde her senaryonun temiz başlaması için önbellekleri sıfırlar. */
export function clearCaches() {
  speciesCache = null;
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' };
  const token = tokenStore.get();
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  let response: Response;
  try {
    response = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch {
    throw new ApiError({ status: 0, detail: 'Sunucuya ulaşılamıyor. İnternet bağlantınızı kontrol edin.' });
  }

  if (response.status === 401 && token) {
    tokenStore.clear();
    onUnauthorized();
  }
  if (!response.ok) {
    let problem: Problem = { status: response.status };
    try {
      problem = { ...(await response.json()), status: response.status };
    } catch {
      // Gövdesiz veya JSON olmayan hata yanıtı
    }
    throw new ApiError(problem);
  }
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

export const api = {
  register: (email: string, password: string, displayName: string) =>
    request<User>('POST', '/api/auth/register', { email, password, displayName }),
  login: (email: string, password: string) => request<TokenResponse>('POST', '/api/auth/login', { email, password }),
  me: () => request<User>('GET', '/api/auth/me'),

  today: () => request<TodaySummary>('GET', '/api/today'),

  plants: () => request<PlantWithPlan[]>('GET', '/api/plants'),
  plant: (id: number) => request<Plant>('GET', `/api/plants/${id}`),
  history: (id: number) => request<CareEvent[]>('GET', `/api/plants/${id}/history`),
  createPlant: (input: PlantInput) => request<Plant>('POST', '/api/plants', input),
  updatePlant: (id: number, input: PlantInput) => request<Plant>('PUT', `/api/plants/${id}`, input),
  deletePlant: (id: number) => request<void>('DELETE', `/api/plants/${id}`),
  water: (id: number) => request<Plant>('POST', `/api/plants/${id}/water`),
  fertilize: (id: number) => request<Plant>('POST', `/api/plants/${id}/fertilize`),

  /** Katalog oturum boyunca değişmez; tek kez yüklenir ve paylaşılır. */
  species: () => (speciesCache ??= request<Species[]>('GET', '/api/species').catch((e) => {
    speciesCache = null;
    throw e;
  })),

  searchCities: (query: string) => request<City[]>('GET', `/api/cities?query=${encodeURIComponent(query)}`),
  changeLocation: (location: Location) => request<User>('PUT', '/api/me/location', location),
};
