import { useState } from 'react';
import { Link } from 'react-router-dom';
import { CalendarRange, CheckCheck, CircleCheck, Droplet, MapPin, Plus, Sprout } from 'lucide-react';
import { api } from '../api';
import { useAuth } from '../auth';
import { CareButton } from '../components/CareButton';
import { ErrorState } from '../components/ErrorState';
import { LocationBanner } from '../components/LocationBanner';
import { Spinner } from '../components/Spinner';
import { categoryClass } from '../components/PlantArt';
import { PlantShelf } from '../components/PlantShelf';
import { PlantVisual } from '../components/PlantVisual';
import { WaterBar } from '../components/WaterBar';
import { CurrentWeatherIcon, WeatherIcon } from '../components/Weather';
import { WeatherAlerts } from '../components/WeatherAlerts';
import { HealthBadge } from '../components/HealthBadge';
import { useToast } from '../components/Toast';
import { WeekPlan } from '../components/WeekPlan';
import { careLabel, currentWeatherKind, formatLongDate, relativeDay, seasonInfo, weatherKind, weatherText } from '../format';
import { sortPlants } from '../plantFilters';
import { todayHeadline } from '../today';
import type { CareTask, CurrentWeather, DailyWeather, Plant, PlantWithPlan, Species } from '../types';
import { useAsync } from '../useAsync';
import { useCatalog } from '../useCatalog';

function greeting(hour: number): string {
  if (hour < 6) return 'İyi geceler';
  if (hour < 12) return 'Günaydın';
  if (hour < 18) return 'İyi günler';
  return 'İyi akşamlar';
}

/** "Bugün" paneli: günün havası, bugün yapılacak bakım işleri, bitkilerin durumu ve haftalık plan. */
export function TodayPage() {
  const { user } = useAuth();
  const { data, error, loading, reload } = useAsync(api.today);
  const plants = useAsync(api.plants);
  const catalog = useCatalog();
  const [refreshKey, setRefreshKey] = useState(0);

  if (loading && !data) return <Spinner label="Bugünün planı hazırlanıyor" />;
  if (error && !data) return <ErrorState message={error} onRetry={reload} />;
  if (!data) return null;

  const plantList = plants.data ?? [];
  const byId = new Map(plantList.map(({ plant }) => [plant.id, plant]));
  const speciesOf = (plant: Plant | undefined) => catalog.byId.get(plant?.speciesId ?? -1);
  const reloadAll = () => {
    reload();
    plants.reload();
    setRefreshKey((k) => k + 1);
  };

  const firstName = user?.displayName.split(' ')[0] ?? '';

  const plantSection = (
    <section data-testid="today-plants">
      <h2 className="card-title">Bitkileriniz</h2>
      {plants.error && !plants.data ? (
        <p className="muted">Bitkiler gösterilemiyor. <button type="button" className="link-button" onClick={plants.reload}>Yeniden yükle</button></p>
      ) : (
        <ul className="plant-tiles">
          {sortPlants(plantList, 'need', data.date).map((item) => (
            <PlantTile key={item.plant.id} item={item} today={data.date} species={speciesOf(item.plant)} />
          ))}
        </ul>
      )}
    </section>
  );

  const taskSection = (
    <section className="card">
      <div className="card-head">
        <h2 className="card-title">Bugün yapılacaklar</h2>
        {data.tasks.length > 1 && <CompleteAllButton tasks={data.tasks} onDone={reloadAll} />}
      </div>
      {data.tasks.length === 0 ? (
        <div className="all-done" data-testid="all-done">
          <CircleCheck size={32} />
          <p>Bugün sulama veya gübreleme yok.</p>
        </div>
      ) : (
        <ul className="task-list" data-testid="today-tasks">
          {data.tasks.map((task) => (
            <TaskItem key={`${task.plantId}-${task.type}`} task={task} onDone={reloadAll}
              plant={byId.get(task.plantId)} species={speciesOf(byId.get(task.plantId))} />
          ))}
        </ul>
      )}
    </section>
  );

  return (
    <div className="page">
      <LocationBanner onChanged={reloadAll} />
      <section className="hero" data-testid="today-hero">
        <div>
          <p className="hero-date">{formatLongDate(data.date)}</p>
          <h1>{greeting(new Date().getHours())}, {firstName}</h1>
          <p className="hero-summary" data-testid="today-summary">{todayHeadline(data)}</p>
          <p className="season-badge" data-testid="season-badge">
            <CalendarRange size={15} /> {seasonInfo[data.season].label} · {seasonInfo[data.season].note}
          </p>
        </div>
        <PlantShelf plants={plantList.slice(0, 4).map(({ plant }) => ({ category: speciesOf(plant)?.category ?? null, slug: speciesOf(plant)?.slug }))} size={92} />
        <TodayWeather current={data.current} weather={data.weather} city={data.location.cityName} />
      </section>

      <WeatherAlerts alerts={data.alerts} />

      {data.plantCount === 0 ? (
        <section className="empty-state" data-testid="no-plants">
          <Sprout size={40} />
          <h2>Henüz bitki eklemediniz</h2>
          <p>İlk bitkinizi ekleyin; sulama ve gübreleme takvimini hava durumuna göre biz hesaplayalım.</p>
          <Link to="/bitkiler/yeni" className="button button-primary"><Plus size={18} /> İlk bitkini ekle</Link>
        </section>
      ) : (
        <>
          {/* Yapılacak iş varsa önce o görünür; yoksa bitkiler öne geçer. */}
          {data.tasks.length > 0 ? <>{taskSection}{plantSection}</> : <>{plantSection}{taskSection}</>}
        </>
      )}

      <WeekPlan today={data.date} city={data.location.cityName} forecast={data.forecast} plants={plantList}
        speciesOf={(id) => speciesOf(byId.get(id))} refreshKey={refreshKey} />
    </div>
  );
}

/** Bitkinin resmi, sağlığı ve sulamaya kalan süre; ayrıntı sayfasına götürür. Sulama düğmesi yalnızca zamanı gelen işlerde vardır. */
function PlantTile({ item: { plant, plan }, today, species }: { item: PlantWithPlan; today: string; species?: Species }) {
  const category = species?.category ?? null;
  const due = plan.nextWatering <= today;
  return (
    <li>
      <Link to={`/bitkiler/${plant.id}`} className="plant-tile" data-testid="plant-tile">
        <span className={`plant-tile-art ${categoryClass(category)}`}>
          <PlantVisual plantId={plant.id} plantName={plant.name} photoVersion={plant.photoUpdatedAt} category={category} slug={species?.slug} size={96} />
          {plant.health !== 'HEALTHY' && <HealthBadge health={plant.health} />}
        </span>
        <span className="plant-tile-body">
          <strong>{plant.name}</strong>
          <WaterBar today={today} lastWatered={plant.lastWatered} nextWatering={plan.nextWatering} />
          <span className={due ? 'plant-tile-due' : 'muted small'}>
            {due ? 'Bugün sulanacak' : `Sulama ${relativeDay(today, plan.nextWatering).toLocaleLowerCase('tr-TR')}`}
          </span>
        </span>
      </Link>
    </li>
  );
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
  const nowKind = current && currentWeatherKind(current);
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
        {current ? <CurrentWeatherIcon current={current} /> : weather && <WeatherIcon day={weather} size={40} />}
        <div>
          <strong data-testid="today-temperature">{degrees(current ? current.temperature : weather!.maxTemperature)}</strong>
          {current ? (
            <span>
              {current.feelsLike != null && <>Hissedilen {degrees(current.feelsLike)}</>}
              {current.feelsLike != null && nowKind && ' · '}
              {nowKind && weatherText[nowKind]}
            </span>
          ) : (
            weather && <span>{weatherText[weatherKind(weather)]} · {weather.precipitationMm.toLocaleString('tr-TR')} mm</span>
          )}
        </div>
      </div>
      <div className="hero-weather-details">
        {weather && current && <span data-testid="today-outlook">Gün içinde: {weatherText[weatherKind(weather)].toLocaleLowerCase('tr-TR')}</span>}
        {range}
        {weather && current && <span>Yağış {weather.precipitationMm.toLocaleString('tr-TR', { maximumFractionDigits: 1 })} mm</span>}
        {current?.windKmh != null && <span>Rüzgâr {Math.round(current.windKmh)} km/s</span>}
      </div>
    </div>
  );
}

/** Bugünkü bütün işleri sırayla kaydeder. Biri kaydedilemezse diğerleri korunur ve kaçının kaldığı söylenir. */
function CompleteAllButton({ tasks, onDone }: { tasks: CareTask[]; onDone: () => void }) {
  const [busy, setBusy] = useState(false);
  const toast = useToast();

  async function completeAll() {
    setBusy(true);
    let failed = 0;
    for (const task of tasks) {
      try {
        await (task.type === 'WATERED' ? api.water(task.plantId) : api.fertilize(task.plantId));
      } catch {
        failed++;
      }
    }
    if (failed === 0) toast.success(`${tasks.length} bakım işi kaydedildi`);
    else toast.error(`${failed} bakım işi kaydedilemedi; listede kalanları tekrar deneyin`);
    setBusy(false);
    onDone();
  }

  return (
    <button type="button" className="button button-small button-primary" onClick={completeAll} disabled={busy} data-testid="complete-all">
      <CheckCheck size={16} /> {busy ? 'Kaydediliyor…' : 'Hepsini yaptım'}
    </button>
  );
}

function TaskItem({ task, onDone, plant, species }: {
  task: CareTask;
  onDone: () => void;
  plant: Plant | undefined;
  species?: Species;
}) {
  const watering = task.type === 'WATERED';
  const Icon = watering ? Droplet : Sprout;
  return (
    <li className="task" data-testid="task">
      <span className={`task-visual ${categoryClass(species?.category ?? null)}`}>
        <span className="task-photo">
          <PlantVisual plantId={task.plantId} plantName={task.plantName} photoVersion={plant?.photoUpdatedAt ?? null} category={species?.category ?? null} slug={species?.slug} size={44} />
        </span>
        <span className={`task-icon ${watering ? 'task-water' : 'task-fertilize'}`}><Icon size={13} /></span>
      </span>
      <div className="task-body">
        <div className="task-title">
          <Link to={`/bitkiler/${task.plantId}`}>{task.plantName}</Link>
          <span className="task-type">{careLabel[task.type]}</span>
          {task.overdue && <span className="badge badge-danger">Gecikti</span>}
        </div>
        <p className="task-reason">{task.reason}</p>
      </div>
      <CareButton plantId={task.plantId} plantName={task.plantName} type={task.type} onDone={onDone} compact />
    </li>
  );
}
