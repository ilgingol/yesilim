import { CalendarRange, CloudRain, Info, MapPin, Sun } from 'lucide-react';
import { currentWeatherKind, seasonInfo, weatherKind, weatherText } from '../lib/format';
import type { CurrentWeather, DailyWeather, PlantWithPlan, Season, WeatherAlert } from '../types';
import { LocationBanner } from './LocationBanner';
import { CurrentWeatherIcon, WeatherIcon } from './Weather';
import { WeatherAlerts } from './WeatherAlerts';

/** Yuvarlanmış sıcaklık; "-0" yerine "0" yazar. */
function degrees(value: number): string {
  const rounded = Math.round(value);
  return `${rounded === 0 ? 0 : rounded}°`;
}

/**
 * "Hava ve bitkileriniz": hava ile ilgili her şey tek yerde. Şu anki hava, şehir seçilmediyse konum satırı,
 * hava uyarıları, havanın hangi bitkinin planını nasıl değiştirdiği ve kuralların kısa açıklaması.
 * Amaç, kullanıcının "hava var ama ne işe yarıyor?" sorusuna sayfanın kendisinin cevap vermesi.
 */
export function WeatherPanel({ city, current, weather, season, alerts, plants, onLocationChanged }: {
  city: string;
  current: CurrentWeather | null;
  weather: DailyWeather | null;
  season: Season;
  alerts: WeatherAlert[];
  plants: PlantWithPlan[];
  onLocationChanged: () => void;
}) {
  const weatherChanged = plants.filter(({ plan }) => plan.cause === 'RAIN' || plan.cause === 'HEAT');
  const seasonChangesIntervals = season === 'WINTER' || season === 'SUMMER';
  const nothingChanged = alerts.length === 0 && weatherChanged.length === 0 && !seasonChangesIntervals;

  return (
    <section className="card weather-panel" data-testid="weather-panel" aria-labelledby="weather-panel-title">
      <div className="weather-panel-head">
        <h2 className="card-title" id="weather-panel-title"><CloudRain size={18} aria-hidden="true" /> Hava ve bitkileriniz</h2>
        <TodayWeather current={current} weather={weather} city={city} />
      </div>

      <LocationBanner onChanged={onLocationChanged} />

      <WeatherAlerts alerts={alerts} />

      <ul className="weather-effects" data-testid="weather-effects">
        {weatherChanged.map(({ plant, plan }) => (
          <li key={plant.id} data-testid="weather-effect">
            <span className={`effect-chip ${plan.cause === 'RAIN' ? 'effect-rain' : 'effect-heat'}`}>
              {plan.cause === 'RAIN' ? <CloudRain size={14} aria-hidden="true" /> : <Sun size={14} aria-hidden="true" />}
              {plan.cause === 'RAIN' ? 'Yağmur' : 'Sıcak'}
            </span>
            <span><b>{plant.name}</b> · {plan.reason}</span>
          </li>
        ))}
        <li data-testid="season-badge">
          <span className="effect-chip effect-season"><CalendarRange size={14} aria-hidden="true" /> {seasonInfo[season].label}</span>
          <span>{seasonChangesIntervals ? `Tüm bitkiler · ${seasonInfo[season].note}` : seasonInfo[season].note}</span>
        </li>
        {nothingChanged && (
          <li className="muted" data-testid="weather-no-change">Bu hafta hava, bitkilerinizin planını değiştirmiyor.</li>
        )}
      </ul>

      <p className="weather-rules" data-testid="weather-rules">
        <Info size={15} aria-hidden="true" />
        <span>
          Günde 5 mm ve üstü yağmur beklenirse yalnızca <b>dış mekân</b> bitkilerinin sulaması ertelenir; daha hafif
          yağmur planı değiştirmez. 30°C ve üstü sıcakta <b>tüm bitkiler</b> bir gün erken sulanır. Kışın sulama aralıkları uzar, yazın kısalır. Don ve fırtına uyarıları dış mekân bitkileri içindir.
        </span>
      </p>
    </section>
  );
}

/**
 * Şu anki hava: büyük rakam şu anki sıcaklık; yanında hissedilen ve günün en yüksek/en düşüğü.
 * Anlık veri yoksa günün en yüksek sıcaklığı gösterilir.
 */
function TodayWeather({ current, weather, city }: { current: CurrentWeather | null; weather: DailyWeather | null; city: string }) {
  if (!current && !weather) {
    return (
      <div className="weather-now" data-testid="today-weather">
        <span className="weather-now-city"><MapPin size={15} aria-hidden="true" /> {city}</span>
        <span className="muted">Bugünün tahmini yok</span>
      </div>
    );
  }
  const nowKind = current && currentWeatherKind(current);
  return (
    <div className="weather-now" data-testid="today-weather">
      {current ? <CurrentWeatherIcon current={current} /> : weather && <WeatherIcon day={weather} size={36} />}
      <strong className="weather-now-temp" data-testid="today-temperature">
        {degrees(current ? current.temperature : weather!.maxTemperature)}
      </strong>
      <div className="weather-now-text">
        <span className="weather-now-city">
          <MapPin size={14} aria-hidden="true" /> {city}{current && <span className="muted"> · şu an</span>}
        </span>
        <span className="weather-now-details">
          {current?.feelsLike != null && <span>Hissedilen {degrees(current.feelsLike)}</span>}
          {current && nowKind && <span>{weatherText[nowKind]}</span>}
          {!current && weather && <span>{weatherText[weatherKind(weather)]} · {weather.precipitationMm.toLocaleString('tr-TR')} mm</span>}
          {weather && current && <span data-testid="today-outlook">Gün içinde: {weatherText[weatherKind(weather)].toLocaleLowerCase('tr-TR')}</span>}
          {weather && (
            <span data-testid="today-range">
              En yüksek {degrees(weather.maxTemperature)}
              {weather.minTemperature != null && <> · en düşük {degrees(weather.minTemperature)}</>}
            </span>
          )}
          {weather && current && <span>Yağış {weather.precipitationMm.toLocaleString('tr-TR', { maximumFractionDigits: 1 })} mm</span>}
          {current?.windKmh != null && <span>Rüzgâr {Math.round(current.windKmh)} km/s</span>}
        </span>
      </div>
    </div>
  );
}
