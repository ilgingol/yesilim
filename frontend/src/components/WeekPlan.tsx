import { useState } from 'react';
import { Link } from 'react-router-dom';
import { CalendarRange, Check, CloudRain, Droplet, Sprout, Wind } from 'lucide-react';
import { api } from '../api';
import { addDays, careLabel, formatLongDate, formatWeekday, shiftMonth, weatherKind, weatherText } from '../lib/format';
import type { CalendarEntry, DailyWeather, PlantWithPlan, Species } from '../types';
import { useAsync } from '../hooks/useAsync';
import { categoryClass, PlantArt } from './PlantArt';
import { WeatherIcon } from './Weather';

const DAYS = 7;
const MAX_AVATARS = 3;

/** Bugünden başlayan 7 günün takvim kayıtları; hafta ay sonunu aşıyorsa sonraki ay da istenir. */
async function loadWeek(today: string): Promise<CalendarEntry[]> {
  const last = addDays(today, DAYS - 1);
  const month = today.slice(0, 7);
  const months = last.startsWith(month) ? [month] : [month, shiftMonth(month, 1)];
  const loaded = await Promise.all(months.map((m) => api.calendar(m)));
  return loaded.flatMap((m) => m.entries).filter((e) => e.date >= today && e.date <= last);
}

/** Bakımın neden o güne konduğu; yalnızca planlayıcının hesapladığı ilk tarih için bilinir. */
function reasonFor(entry: CalendarEntry, item: PlantWithPlan | undefined): string | null {
  if (!item || entry.status === 'DONE') return null;
  if (entry.type === 'WATERED') return item.plan.nextWatering === entry.date ? item.plan.reason : null;
  return item.fertilizing?.nextFertilizing === entry.date ? item.fertilizing.reason : null;
}

/** Haftalık plan: her günün havası ve o gün bakım isteyen bitkiler yan yana; güne tıklayınca ayrıntısı. */
export function WeekPlan({ today, city, forecast, plants, speciesOf, refreshKey }: {
  today: string;
  city: string;
  forecast: DailyWeather[];
  plants: PlantWithPlan[];
  speciesOf: (plantId: number) => Species | undefined;
  /** Bir bakım kaydedilince değişir; plan yeniden yüklenir. */
  refreshKey: number;
}) {
  const [selected, setSelected] = useState(today);
  const { data, error, reload } = useAsync(() => loadWeek(today), [today, refreshKey]);
  const entries = data ?? [];
  const days = Array.from({ length: DAYS }, (_, i) => addDays(today, i));
  const weatherByDay = new Map(forecast.map((d) => [d.date, d]));
  const itemById = new Map(plants.map((p) => [p.plant.id, p]));
  const day = days.includes(selected) ? selected : today;
  const dayEntries = entries.filter((e) => e.date === day);
  const dayWeather = weatherByDay.get(day);

  return (
    <section className="card week" data-testid="week-plan">
      <h2 className="card-title"><CalendarRange size={18} /> Haftalık plan · {city}</h2>
      {forecast.length === 0 && (
        <p className="muted week-note" data-testid="forecast-unavailable">
          Hava tahmini şu anda alınamıyor; bakım planı yalnızca takvime göre hesaplandı.
        </p>
      )}
      <p className="week-legend" data-testid="week-legend">
        <span><i className="legend-selected" aria-hidden="true" /> Seçili gün (ayrıntısı aşağıda)</span>
        <span><i className="legend-ring legend-water" aria-hidden="true" /> Sulanacak bitki</span>
        <span><i className="legend-ring legend-fertilize" aria-hidden="true" /> Gübrelenecek bitki</span>
        <span><i className="legend-ring legend-done" aria-hidden="true" /> Soluk: yapıldı</span>
      </p>
      <div className="week-days" role="group" aria-label="Haftanın günleri">
        {days.map((date) => {
          const weather = weatherByDay.get(date);
          const due = entries.filter((e) => e.date === date);
          return (
            <button key={date} type="button" className={date === day ? 'week-day selected' : 'week-day'} aria-pressed={date === day}
              aria-label={`${formatLongDate(date)}${weather ? `, ${weatherText[weatherKind(weather)]}` : ''}, ${due.length} bakım`}
              onClick={() => setSelected(date)} data-testid={`week-day-${date}`}>
              <span className="week-name">{date === today ? 'Bugün' : formatWeekday(date)}</span>
              <span className="week-weather">
                {weather ? (
                  <>
                    <WeatherIcon day={weather} size={24} />
                    <strong>{Math.round(weather.maxTemperature)}°</strong>
                  </>
                ) : <span className="muted">–</span>}
              </span>
              <span className="week-plants">
                {due.slice(0, MAX_AVATARS).map((e) => (
                  <span key={`${e.plantId}-${e.type}-${e.status}`}
                    className={`week-avatar ${categoryClass(speciesOf(e.plantId)?.category ?? null)} ${e.type === 'WATERED' ? 'avatar-water' : 'avatar-fertilize'} ${e.status === 'DONE' ? 'avatar-done' : ''}`}>
                    <PlantArt category={speciesOf(e.plantId)?.category ?? null} slug={speciesOf(e.plantId)?.slug} size={24} />
                  </span>
                ))}
                {due.length > MAX_AVATARS && <span className="week-more">+{due.length - MAX_AVATARS}</span>}
              </span>
            </button>
          );
        })}
      </div>

      <div className="week-detail" aria-live="polite" data-testid="week-detail">
        <div className="week-detail-head">
          <strong>{formatLongDate(day)}</strong>
          {dayWeather && (
            <span className="week-facts">
              <span>{weatherText[weatherKind(dayWeather)]}, {Math.round(dayWeather.maxTemperature)}°
                {dayWeather.minTemperature != null && ` / ${Math.round(dayWeather.minTemperature)}°`}</span>
              <span><CloudRain size={14} /> {dayWeather.precipitationMm.toLocaleString('tr-TR', { maximumFractionDigits: 1 })} mm</span>
              {dayWeather.maxWindKmh != null && <span><Wind size={14} /> {Math.round(dayWeather.maxWindKmh)} km/s</span>}
            </span>
          )}
        </div>
        {error && !data ? (
          <p className="muted">Bakım planı yüklenemedi. <button type="button" className="link-button" onClick={reload}>Yeniden dene</button></p>
        ) : dayEntries.length === 0 ? (
          <p className="muted">{data ? 'Bu gün bakım yok, bitkileriniz dinleniyor.' : 'Plan yükleniyor…'}</p>
        ) : (
          <ul className="week-entries">
            {dayEntries.map((e) => {
              const Icon = e.type === 'WATERED' ? Droplet : Sprout;
              const reason = reasonFor(e, itemById.get(e.plantId));
              return (
                <li key={`${e.plantId}-${e.type}-${e.status}`} data-testid="week-entry">
                  <span className={`week-entry-icon ${e.type === 'WATERED' ? 'task-water' : 'task-fertilize'}`}><Icon size={16} /></span>
                  <span>
                    <Link to={`/bitkiler/${e.plantId}`} className="plant-name">{e.plantName}</Link>
                    <span className="muted small"> {careLabel[e.type]}{reason && ` · ${reason}`}</span>
                  </span>
                  {e.status === 'DONE' && <span className="status-pill status-done"><Check size={12} /> yapıldı</span>}
                  {e.status === 'OVERDUE' && <span className="status-pill status-overdue">gecikti</span>}
                </li>
              );
            })}
          </ul>
        )}
      </div>
    </section>
  );
}
