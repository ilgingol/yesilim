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
  precipitationMm: number;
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
  weather: DailyWeather | null;
  forecast: DailyWeather[];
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
