// Backend API'sinin veri modelleri (backend/src/main/java/com/yesilim/** ile eşleşir).

export type CareType = 'WATERED' | 'FERTILIZED';

export type PlantCategory =
  | 'HERB' | 'VEGETABLE' | 'SUCCULENT' | 'CACTUS' | 'FOLIAGE' | 'FLOWERING' | 'FERN' | 'HANGING' | 'TREE';
export type LightLevel = 'LOW' | 'MEDIUM' | 'BRIGHT' | 'DIRECT';
export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD';

/** Katalogdaki bir tür ve önerilen bakım profili. */
export interface Species {
  id: number;
  slug: string;
  commonName: string;
  scientificName: string;
  category: PlantCategory;
  wateringIntervalDays: number;
  fertilizingIntervalDays: number | null;
  light: LightLevel;
  difficulty: Difficulty;
  toxicToPets: boolean;
  outdoorFriendly: boolean;
  careTip: string;
}

export interface Location {
  cityName: string;
  latitude: number;
  longitude: number;
}

export interface User {
  id: number;
  email: string;
  displayName: string;
  location: Location;
  role: Role;
  /** Kullanıcı şehrini kendisi seçti mi? Seçmediyse varsayılan şehirdedir ve Bugün sayfası seçmesini hatırlatır. */
  locationChosen: boolean;
}

export type Role = 'USER' | 'GARDENER' | 'ADMIN';

/** Yönetici kullanıcı listesindeki satır; kullanıcının bitkileri değil yalnızca sayıları yer alır. */
export interface AdminUser {
  id: number;
  email: string;
  displayName: string;
  role: Role;
  cityName: string;
  createdAt: string;
  plantCount: number;
  lastCareOn: string | null;
}

export interface AdminOverview {
  periodDays: number;
  userCount: number;
  adminCount: number;
  gardenerCount: number;
  newUsers: number;
  activeUsers: number;
  plantCount: number;
  speciesCount: number;
  wateredCount: number;
  fertilizedCount: number;
  health: Record<HealthStatus, number>;
  topSpecies: { speciesId: number; commonName: string; plantCount: number }[];
  openQuestions: number;
  /** Dönem içinde yanıtlanan sorular ve ortalama yanıt süresi (yanıt yoksa boş). */
  answeredQuestions: number;
  averageAnswerHours: number | null;
}

/** Bahçıvana sorulan soru; yanıt gelene kadar yanıt alanları boştur. */
export interface Question {
  id: number;
  plantId: number;
  plantName: string;
  body: string;
  createdAt: string;
  gardenerName: string | null;
  diagnosis: string | null;
  answer: string | null;
  suggestedIntervalDays: number | null;
  currentIntervalDays: number;
  answeredAt: string | null;
  seenAt: string | null;
  appliedAt: string | null;
}

/** Bahçıvanın gördüğü soru: kullanıcının e-postası ve notları yer almaz. */
export interface GardenerQuestion {
  question: Question;
  askerName: string;
  cityName: string;
  plant: Pick<Plant, 'speciesId' | 'species' | 'outdoor' | 'health' | 'wateringIntervalDays' | 'lastWatered'
    | 'fertilizingIntervalDays' | 'lastFertilized' | 'photoUpdatedAt'>;
}

export interface GardenerQuestionDetail {
  summary: GardenerQuestion;
  recentCare: { type: CareType; date: string }[];
  forecast: DailyWeather[];
}

export interface AnswerInput {
  diagnosis: string;
  answer: string;
  suggestedIntervalDays: number | null;
}

export type SpeciesInput = Omit<Species, 'id' | 'slug'>;

export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
}

export interface DailyWeather {
  date: string;
  maxTemperature: number;
  /** En düşük sıcaklık; hava servisi vermezse boş. */
  minTemperature?: number | null;
  precipitationMm: number;
  /** En yüksek rüzgâr hızı (km/s); hava servisi vermezse boş. */
  maxWindKmh?: number | null;
}

/** Şu anki hava. */
export interface CurrentWeather {
  temperature: number;
  feelsLike: number | null;
  windKmh: number | null;
  source: string;
}

export type Season = 'WINTER' | 'SPRING' | 'SUMMER' | 'AUTUMN';
export type AlertType = 'FROST' | 'HEAT' | 'STORM' | 'HEAVY_RAIN';
export type AlertSeverity = 'WARNING' | 'DANGER';

export interface WeatherAlert {
  type: AlertType;
  severity: AlertSeverity;
  date: string;
  title: string;
  message: string;
  plantNames: string[];
}

export interface Plant {
  id: number;
  name: string;
  species: string | null;
  wateringIntervalDays: number;
  outdoor: boolean;
  lastWatered: string;
  fertilizingIntervalDays: number | null;
  lastFertilized: string | null;
  speciesId: number | null;
  /** Sunucu yönetir; bitki formundan değiştirilemez. */
  health: HealthStatus;
  /** Fotoğrafın son yüklenme zamanı; fotoğraf yoksa boş. */
  photoUpdatedAt: string | null;
}

export type HealthStatus = 'HEALTHY' | 'NEEDS_ATTENTION' | 'SICK';

export interface PlantNote {
  id: number;
  body: string;
  /** Not yazılırken bildirilen durum; boşsa durum değişmedi. */
  health: HealthStatus | null;
  createdAt: string;
}

export interface PlantAttention {
  plantId: number;
  plantName: string;
  health: HealthStatus;
}

/** Bitki oluşturma/güncelleme isteği; kimlik sunucu tarafından atanır. */
/** Bitki formunun gönderdiği alanlar; sağlık durumu ve fotoğraf ayrı uçlarla yönetilir. */
export type PlantInput = Omit<Plant, 'id' | 'health' | 'photoUpdatedAt'>;

/** Sulama tarihini belirleyen kural; bitki kartında "Yağmur: ertelendi" gibi kısa etiket olarak gösterilir. */
export type WateringCause = 'NORMAL' | 'OVERDUE' | 'HEAT' | 'RAIN' | 'SEASON';

export interface PlantWithPlan {
  plant: Plant;
  plan: { nextWatering: string; reason: string; cause: WateringCause };
  fertilizing: { nextFertilizing: string; reason: string } | null;
}

export interface CareTask {
  plantId: number;
  plantName: string;
  type: CareType;
  dueDate: string;
  reason: string;
  overdue: boolean;
}

export interface TodaySummary {
  date: string;
  location: Location;
  season: Season;
  /** Anlık hava; alınamazsa boş. */
  current: CurrentWeather | null;
  weather: DailyWeather | null;
  forecast: DailyWeather[];
  alerts: WeatherAlert[];
  tasks: CareTask[];
  upcoming: CareTask[];
  needsAttention: PlantAttention[];
  plantCount: number;
}

export type CalendarStatus = 'DONE' | 'PLANNED' | 'OVERDUE';

export interface CalendarEntry {
  date: string;
  plantId: number;
  plantName: string;
  type: CareType;
  status: CalendarStatus;
}

/** Bir ayın takvimi; `month` "2026-12" biçiminde. */
export interface CalendarMonth {
  month: string;
  today: string;
  entries: CalendarEntry[];
}

/** İstatistik grafiğinde bir sütunun süresi: 1 hafta/1 ay günlük, 3 ay haftalık, 1 yıl aylık. */
export type ActivityUnit = 'DAY' | 'WEEK' | 'MONTH';

/** Grafikte bir sütun: `start`–`end` (ikisi de dahil) arasındaki bakım sayıları. */
export interface ActivityBucket {
  start: string;
  end: string;
  watered: number;
  fertilized: number;
}

export interface PlantStats {
  plantId: number;
  plantName: string;
  watered: number;
  fertilized: number;
  onTimePercent: number | null;
  health: HealthStatus;
}

export interface Statistics {
  periodDays: number;
  from: string;
  to: string;
  plantCount: number;
  wateredCount: number;
  fertilizedCount: number;
  noteCount: number;
  /** Değerlendirilecek sulama yoksa boş. */
  onTimePercent: number | null;
  overdueNow: number;
  health: Record<HealthStatus, number>;
  activityUnit: ActivityUnit;
  activity: ActivityBucket[];
  plants: PlantStats[];
}

export interface CareEvent {
  id: number;
  type: CareType;
  date: string;
}

export interface City {
  name: string;
  region: string | null;
  country: string | null;
  latitude: number;
  longitude: number;
}

/** RFC 7807 hata yanıtı. */
export interface Problem {
  status: number;
  title?: string;
  detail?: string;
  errors?: Record<string, string>;
}
