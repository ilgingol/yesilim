import { CloudDrizzle, CloudRain, Flame, Snowflake, Sun, Wind } from 'lucide-react';
import { formatShortDate, formatWeekday, weatherKind, weatherText, type WeatherKind } from '../format';
import type { DailyWeather } from '../types';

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

/** Önümüzdeki günlerin hava tahmini; bakım kurallarını etkileyen günler (yağmur, sıcak, don, rüzgâr) renkle vurgulanır. */
export function ForecastStrip({ forecast, days = 5 }: { forecast: DailyWeather[]; days?: number }) {
  if (forecast.length === 0) {
    return (
      <p className="muted" data-testid="forecast-unavailable">
        Hava tahmini şu anda alınamıyor; bakım planı yalnızca takvime göre hesaplandı.
      </p>
    );
  }
  return (
    <ol className="forecast" data-testid="forecast">
      {forecast.slice(0, days).map((day) => (
        <li key={day.date} className={`forecast-day forecast-${weatherKind(day)}`}>
          <span className="forecast-weekday">{formatWeekday(day.date)}</span>
          <span className="forecast-date">{formatShortDate(day.date)}</span>
          <WeatherIcon day={day} />
          <strong>
            {Math.round(day.maxTemperature)}°
            {day.minTemperature != null && <span className="forecast-min"> / {Math.round(day.minTemperature)}°</span>}
          </strong>
          <span className="forecast-mm">{day.precipitationMm.toLocaleString('tr-TR', { maximumFractionDigits: 1 })} mm</span>
          {day.maxWindKmh != null && (
            <span className="forecast-wind"><Wind size={12} /> {Math.round(day.maxWindKmh)} km/s</span>
          )}
        </li>
      ))}
    </ol>
  );
}
