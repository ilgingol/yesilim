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
}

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
}

/** Bitki oluşturma/güncelleme isteği; kimlik sunucu tarafından atanır. */
export type PlantInput = Omit<Plant, 'id'>;

export interface PlantWithPlan {
  plant: Plant;
  plan: { nextWatering: string; reason: string };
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
  plantCount: number;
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
