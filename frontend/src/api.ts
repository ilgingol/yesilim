import type {
  AdminOverview,
  AdminUser,
  AnswerInput,
  CalendarMonth,
  CareEvent,
  City,
  GardenerQuestion,
  GardenerQuestionDetail,
  HealthStatus,
  Location,
  Plant,
  PlantInput,
  PlantNote,
  PlantWithPlan,
  Problem,
  Question,
  Role,
  Species,
  SpeciesInput,
  Statistics,
  TodaySummary,
  TokenResponse,
  User,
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

/**
 * Tüm API çağrılarının ortak yolu: token ekler, 401'de oturumu kapatır, hataları {@link ApiError}'a çevirir.
 * Gövde FormData ise (dosya yükleme) içerik türünü tarayıcı belirler.
 */
async function send(method: string, path: string, body?: unknown, accept = 'application/json'): Promise<Response> {
  const headers: Record<string, string> = { Accept: accept };
  const token = tokenStore.get();
  if (token) headers.Authorization = `Bearer ${token}`;
  const isForm = body instanceof FormData;
  if (body !== undefined && !isForm) headers['Content-Type'] = 'application/json';

  let response: Response;
  try {
    response = await fetch(path, {
      method,
      headers,
      body: body === undefined ? undefined : isForm ? body : JSON.stringify(body),
    });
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
  return response;
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const response = await send(method, path, body);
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

  notes: (id: number) => request<PlantNote[]>('GET', `/api/plants/${id}/notes`),
  addNote: (id: number, body: string, health: HealthStatus | null) =>
    request<PlantNote>('POST', `/api/plants/${id}/notes`, { body, health }),
  deleteNote: (id: number, noteId: number) => request<void>('DELETE', `/api/plants/${id}/notes/${noteId}`),
  setHealth: (id: number, health: HealthStatus) => request<Plant>('PUT', `/api/plants/${id}/health`, { health }),

  uploadPhoto: (id: number, photo: Blob, filename: string) => {
    const form = new FormData();
    form.append('file', photo, filename);
    return request<Plant>('PUT', `/api/plants/${id}/photo`, form);
  },
  deletePhoto: (id: number) => request<void>('DELETE', `/api/plants/${id}/photo`),
  /** Fotoğraf token gerektirdiği için <img src> ile değil, fetch ile indirilip blob olarak gösterilir. */
  photo: async (id: number) => (await send('GET', `/api/plants/${id}/photo`, undefined, 'image/*')).blob(),

  /** Katalog oturum boyunca değişmez; tek kez yüklenir ve paylaşılır. */
  species: () => (speciesCache ??= request<Species[]>('GET', '/api/species').catch((e) => {
    speciesCache = null;
    throw e;
  })),

  calendar: (month?: string) => request<CalendarMonth>('GET', month ? `/api/calendar?month=${month}` : '/api/calendar'),
  statistics: (days: number) => request<Statistics>('GET', `/api/stats?days=${days}`),

  questions: () => request<Question[]>('GET', '/api/questions'),
  askQuestion: (plantId: number, body: string) => request<Question>('POST', `/api/plants/${plantId}/questions`, { body }),
  markQuestionsSeen: () => request<void>('POST', '/api/questions/seen'),
  applySuggestion: (id: number) => request<Question>('POST', `/api/questions/${id}/apply`),
  withdrawQuestion: (id: number) => request<void>('DELETE', `/api/questions/${id}`),

  gardenerQuestions: (answered: boolean) => request<GardenerQuestion[]>('GET', `/api/gardener/questions?answered=${answered}`),
  gardenerQuestion: (id: number) => request<GardenerQuestionDetail>('GET', `/api/gardener/questions/${id}`),
  questionPhoto: async (id: number) => (await send('GET', `/api/gardener/questions/${id}/photo`, undefined, 'image/*')).blob(),
  answerQuestion: (id: number, input: AnswerInput) => request<Question>('PUT', `/api/gardener/questions/${id}/answer`, input),

  adminOverview: () => request<AdminOverview>('GET', '/api/admin/overview'),
  adminUsers: () => request<AdminUser[]>('GET', '/api/admin/users'),
  changeRole: (userId: number, role: Role) => request<User>('PUT', `/api/admin/users/${userId}/role`, { role }),
  /** Katalog değişince oturumdaki katalog önbelleği temizlenir; bitki formu güncel listeyi görür. */
  createSpecies: (input: SpeciesInput) =>
    request<Species>('POST', '/api/catalog/species', input).finally(clearCaches),
  updateSpecies: (id: number, input: SpeciesInput) =>
    request<Species>('PUT', `/api/catalog/species/${id}`, input).finally(clearCaches),
  deleteSpecies: (id: number) => request<void>('DELETE', `/api/catalog/species/${id}`).finally(clearCaches),

  searchCities: (query: string) => request<City[]>('GET', `/api/cities?query=${encodeURIComponent(query)}`),
  nearestCity: (latitude: number, longitude: number) =>
    request<City>('GET', `/api/cities/nearest?latitude=${latitude}&longitude=${longitude}`),
  changeName: (displayName: string) => request<User>('PUT', '/api/me/name', { displayName }),
  changePassword: (currentPassword: string, newPassword: string) =>
    request<void>('PUT', '/api/me/password', { currentPassword, newPassword }),
  changeLocation: (location: Location) => request<User>('PUT', '/api/me/location', location),
};
