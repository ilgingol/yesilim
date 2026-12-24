import { CloudDrizzle, CloudRain, Flame, Snowflake, Sun, Thermometer, Wind } from 'lucide-react';
import { currentWeatherKind, weatherKind, weatherText, type WeatherKind } from '../lib/format';
import type { CurrentWeather, DailyWeather } from '../types';

const icons: Record<WeatherKind, typeof Sun> = {
  rain: CloudRain,
  drizzle: CloudDrizzle,
  frost: Snowflake,
  windy: Wind,
  hot: Flame,
  sunny: Sun,
};

export function WeatherIcon({ day, size = 28 }: { day: DailyWeather; size?: number }) {
  const kind = weatherKind(day);
  const Icon = icons[kind];
  return <Icon size={size} className={`weather-icon weather-${kind}`} aria-label={weatherText[kind]} />;
}

/** Anlık ölçümün simgesi; belirgin bir durum yoksa termometre. */
export function CurrentWeatherIcon({ current, size = 40 }: { current: CurrentWeather; size?: number }) {
  const kind = currentWeatherKind(current);
  const Icon = kind ? icons[kind] : Thermometer;
  return <Icon size={size} className="weather-icon" aria-label={kind ? weatherText[kind] : 'Sıcaklık'} />;
}
