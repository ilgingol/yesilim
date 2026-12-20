import { Link } from 'react-router-dom';
import { CalendarRange, CircleCheck, Droplet, HeartPulse, MapPin, Plus, Sprout } from 'lucide-react';
import { api } from '../api';
import { useAuth } from '../auth';
import { CareButton } from '../components/CareButton';
import { ErrorState } from '../components/ErrorState';
import { Spinner } from '../components/Spinner';
import { ForecastStrip, WeatherIcon } from '../components/Weather';
import { WeatherAlerts } from '../components/WeatherAlerts';
import { HealthBadge } from '../components/HealthBadge';
import { careLabel, formatLongDate, relativeDay, seasonInfo, weatherKind, weatherText } from '../format';
import type { CareTask, CurrentWeather, DailyWeather } from '../types';
import { useAsync } from '../useAsync';

function greeting(hour: number): string {
  if (hour < 6) return 'İyi geceler';
  if (hour < 12) return 'Günaydın';
  if (hour < 18) return 'İyi günler';
  return 'İyi akşamlar';
}

/** "Bugün" paneli: günün havası, bugün yapılacak bakım işleri ve önümüzdeki günlerde yaklaşanlar. */
export function TodayPage() {
  const { user } = useAuth();
  const { data, error, loading, reload } = useAsync(api.today);

  if (loading && !data) return <Spinner label="Bugünün planı hazırlanıyor" />;
  if (error && !data) return <ErrorState message={error} onRetry={reload} />;
  if (!data) return null;

  const firstName = user?.displayName.split(' ')[0] ?? '';

  return (
    <div className="page">
      <section className="hero" data-testid="today-hero">
        <div>
          <p className="hero-date">{formatLongDate(data.date)}</p>
          <h1>{greeting(new Date().getHours())}, {firstName}</h1>
          <p className="hero-summary" data-testid="today-summary">{summaryText(data.tasks.length, data.plantCount)}</p>
          <p className="season-badge" data-testid="season-badge">
            <CalendarRange size={15} /> {seasonInfo[data.season].label} · {seasonInfo[data.season].note}
          </p>
        </div>
        <TodayWeather current={data.current} weather={data.weather} city={data.location.cityName} />
      </section>

      <WeatherAlerts alerts={data.alerts} />

      {data.needsAttention.length > 0 && (
        <section className="card attention" data-testid="needs-attention">
          <h2 className="card-title"><HeartPulse size={18} /> İlgi bekleyen bitkiler</h2>
          <ul className="attention-list">
            {data.needsAttention.map((item) => (
              <li key={item.plantId}>
                <Link to={`/bitkiler/${item.plantId}`}>{item.plantName}</Link>
                <HealthBadge health={item.health} />
              </li>
            ))}
          </ul>
        </section>
      )}

      {data.plantCount === 0 ? (
        <section className="empty-state" data-testid="no-plants">
          <Sprout size={40} />
          <h2>Henüz bitki eklemediniz</h2>
          <p>İlk bitkinizi ekleyin; sulama ve gübreleme takvimini hava durumuna göre biz hesaplayalım.</p>
          <Link to="/bitkiler/yeni" className="button button-primary"><Plus size={18} /> İlk bitkini ekle</Link>
        </section>
      ) : (
        <div className="today-grid">
          <section className="card">
            <h2 className="card-title">Bugün yapılacaklar</h2>
            {data.tasks.length === 0 ? (
              <div className="all-done" data-testid="all-done">
                <CircleCheck size={32} />
                <p>Bugün yapılacak bakım yok. Bitkileriniz iyi durumda.</p>
              </div>
            ) : (
              <ul className="task-list" data-testid="today-tasks">
                {data.tasks.map((task) => (
                  <TaskItem key={`${task.plantId}-${task.type}`} task={task} today={data.date} onDone={reload} />
                ))}
              </ul>
            )}
          </section>

          <section className="card">
            <h2 className="card-title">Yaklaşanlar</h2>
            {data.upcoming.length === 0 ? (
              <p className="muted">Önümüzdeki 3 günde planlanmış bakım yok.</p>
            ) : (
              <ul className="task-list" data-testid="upcoming-tasks">
                {data.upcoming.map((task) => (
                  <TaskItem key={`${task.plantId}-${task.type}`} task={task} today={data.date} />
                ))}
              </ul>
            )}
          </section>
        </div>
      )}

      <section className="card">
        <h2 className="card-title">Hava tahmini · {data.location.cityName}</h2>
        <ForecastStrip forecast={data.forecast} />
      </section>
    </div>
  );
}

function summaryText(taskCount: number, plantCount: number): string {
  if (plantCount === 0) return 'Bakım takvimini oluşturmak için bir bitki ekleyin.';
  if (taskCount === 0) return 'Bugün için her şey yolunda.';
  return `Bugün ${taskCount} bakım işi var.`;
}

/** Yuvarlanmış sıcaklık; "-0" yerine "0" yazar. */
function degrees(value: number): string {
  const rounded = Math.round(value);
  return `${rounded === 0 ? 0 : rounded}°`;
}

/**
 * Hero'daki hava kutusu: büyük rakam telefonlardaki gibi şu anki sıcaklık; altında hissedilen sıcaklık ve
 * bakım kurallarının kullandığı günlük en yüksek/en düşük. Anlık veri yoksa günlük en yüksek gösterilir.
 */
function TodayWeather({ current, weather, city }: { current: CurrentWeather | null; weather: DailyWeather | null; city: string }) {
  if (!current && !weather) {
    return (
      <div className="hero-weather" data-testid="today-weather">
        <span className="hero-city"><MapPin size={15} /> {city}</span>
        <span className="hero-weather-missing">Bugünün tahmini yok</span>
      </div>
    );
  }
  const range = weather && (
    <span data-testid="today-range">
      En yüksek {degrees(weather.maxTemperature)}
      {weather.minTemperature != null && <> · en düşük {degrees(weather.minTemperature)}</>}
    </span>
  );
  return (
    <div className="hero-weather" data-testid="today-weather">
      <span className="hero-city"><MapPin size={15} /> {city}{current && <span className="hero-now-label">· şu an</span>}</span>
      <div className="hero-weather-main">
        {weather && <WeatherIcon day={weather} size={40} />}
        <div>
          <strong data-testid="today-temperature">{degrees(current ? current.temperature : weather!.maxTemperature)}</strong>
          {current ? (
            <span>
              {current.feelsLike != null && <>Hissedilen {degrees(current.feelsLike)}</>}
              {current.feelsLike != null && weather && ' · '}
              {weather && weatherText[weatherKind(weather)]}
            </span>
          ) : (
            weather && <span>{weatherText[weatherKind(weather)]} · {weather.precipitationMm.toLocaleString('tr-TR')} mm</span>
          )}
        </div>
      </div>
      <div className="hero-weather-details">
        {range}
        {weather && current && <span>Yağış {weather.precipitationMm.toLocaleString('tr-TR', { maximumFractionDigits: 1 })} mm</span>}
        {current?.windKmh != null && <span>Rüzgâr {Math.round(current.windKmh)} km/s</span>}
      </div>
    </div>
  );
}

function TaskItem({ task, today, onDone }: { task: CareTask; today: string; onDone?: () => void }) {
  const watering = task.type === 'WATERED';
  const Icon = watering ? Droplet : Sprout;
  return (
    <li className="task" data-testid="task">
      <span className={`task-icon ${watering ? 'task-water' : 'task-fertilize'}`}><Icon size={20} /></span>
      <div className="task-body">
        <div className="task-title">
          <Link to={`/bitkiler/${task.plantId}`}>{task.plantName}</Link>
          <span className="task-type">{careLabel[task.type]}</span>
          {task.overdue && <span className="badge badge-danger">Gecikti</span>}
          {!onDone && <span className="badge">{relativeDay(today, task.dueDate)}</span>}
        </div>
        <p className="task-reason">{task.reason}</p>
      </div>
      {onDone && <CareButton plantId={task.plantId} plantName={task.plantName} type={task.type} onDone={onDone} compact />}
    </li>
  );
}
