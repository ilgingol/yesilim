import { CloudRainWind, Flame, Snowflake, Wind } from 'lucide-react';
import { formatShortDate } from '../lib/format';
import type { AlertType, WeatherAlert } from '../types';

const icons: Record<AlertType, typeof Snowflake> = {
  FROST: Snowflake,
  HEAT: Flame,
  STORM: Wind,
  HEAVY_RAIN: CloudRainWind,
};

/** Dış mekân bitkilerini etkileyecek hava olayları; tehlike seviyesindekiler kırmızı, uyarılar sarı gösterilir. */
export function WeatherAlerts({ alerts }: { alerts: WeatherAlert[] }) {
  if (alerts.length === 0) return null;
  return (
    <section className="alerts" data-testid="weather-alerts" aria-label="Hava uyarıları">
      {alerts.map((alert) => {
        const Icon = icons[alert.type];
        return (
          <article
            key={alert.type}
            className={`alert alert-${alert.severity.toLowerCase()}`}
            data-testid={`alert-${alert.type.toLowerCase()}`}
            role={alert.severity === 'DANGER' ? 'alert' : 'status'}
          >
            <span className="alert-icon"><Icon size={22} /></span>
            <div className="alert-body">
              <h2>
                {alert.title}
                <span className="alert-date">{formatShortDate(alert.date)}</span>
              </h2>
              <p>{alert.message}</p>
              <ul className="alert-plants" aria-label="Etkilenen bitkiler">
                {alert.plantNames.map((name) => <li key={name}>{name}</li>)}
              </ul>
            </div>
          </article>
        );
      })}
    </section>
  );
}
