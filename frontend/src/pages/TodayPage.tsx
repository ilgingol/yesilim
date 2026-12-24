import { useState } from 'react';
import { Link } from 'react-router-dom';
import { CheckCheck, CircleCheck, CloudRain, Droplet, House, Plus, Sprout, Sun, Trees } from 'lucide-react';
import { api } from '../api';
import { useAuth } from '../auth';
import { CareButton } from '../components/CareButton';
import { ErrorState } from '../components/ErrorState';
import { Spinner } from '../components/Spinner';
import { categoryClass } from '../components/PlantArt';
import { PlantShelf } from '../components/PlantShelf';
import { PlantVisual } from '../components/PlantVisual';
import { WaterBar } from '../components/WaterBar';
import { WeatherPanel } from '../components/WeatherPanel';
import { HealthBadge } from '../components/HealthBadge';
import { useToast } from '../components/Toast';
import { WeekPlan } from '../components/WeekPlan';
import { careLabel, formatLongDate, relativeDay } from '../lib/format';
import { sortPlants } from '../lib/plantFilters';
import { todayHeadline } from '../lib/today';
import type { CareTask, Plant, PlantWithPlan, Species } from '../types';
import { useAsync } from '../hooks/useAsync';
import { useCatalog } from '../hooks/useCatalog';

function greeting(hour: number): string {
  if (hour < 6) return 'İyi geceler';
  if (hour < 12) return 'Günaydın';
  if (hour < 18) return 'İyi günler';
  return 'İyi akşamlar';
}

/**
 * "Bugün" paneli. Sıra, kullanıcının en çok ihtiyaç duyduğuna göre: kısa karşılama, bugün yapılacaklar (telefonda da
 * ilk ekranda), havanın bitkileri nasıl etkilediği, bitkilerin durumu ve haftalık plan.
 */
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
      <section className="hero hero-compact" data-testid="today-hero">
        <div>
          <p className="hero-date">{formatLongDate(data.date)}</p>
          <h1>{greeting(new Date().getHours())}, {firstName}</h1>
          <p className="hero-summary" data-testid="today-summary">{todayHeadline(data)}</p>
        </div>
        <PlantShelf plants={plantList.slice(0, 4).map(({ plant }) => ({ category: speciesOf(plant)?.category ?? null, slug: speciesOf(plant)?.slug }))} size={64} />
      </section>

      {data.plantCount > 0 && taskSection}

      <WeatherPanel city={data.location.cityName} current={data.current} weather={data.weather} season={data.season}
        alerts={data.alerts} plants={plantList} onLocationChanged={reloadAll} />

      {data.plantCount === 0 ? (
        <section className="empty-state" data-testid="no-plants">
          <Sprout size={40} />
          <h2>Henüz bitki eklemediniz</h2>
          <p>İlk bitkinizi ekleyin; sulama ve gübreleme takvimini hava durumuna göre biz hesaplayalım.</p>
          <Link to="/bitkiler/yeni" className="button button-primary"><Plus size={18} /> İlk bitkini ekle</Link>
        </section>
      ) : (
        plantSection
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
          <PlantWeatherChip plan={plan} outdoor={plant.outdoor} />
        </span>
      </Link>
    </li>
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

/**
 * Havanın bu bitkiye etkisi: yağmur ertelediyse veya sıcak öne aldıysa bunu söyler; yoksa bitkinin yerini
 * (iç / dış mekân) gösterir, böylece kullanıcı hangi bitkinin havadan etkilendiğini kartın üstünde görür.
 */
function PlantWeatherChip({ plan, outdoor }: { plan: PlantWithPlan['plan']; outdoor: boolean }) {
  if (plan.cause === 'RAIN') {
    return <span className="effect-chip effect-rain" data-testid="tile-weather"><CloudRain size={13} aria-hidden="true" /> Yağmur: ertelendi</span>;
  }
  if (plan.cause === 'HEAT') {
    return <span className="effect-chip effect-heat" data-testid="tile-weather"><Sun size={13} aria-hidden="true" /> Sıcak: erken sulama</span>;
  }
  return (
    <span className="effect-chip effect-place" data-testid="tile-weather">
      {outdoor ? <Trees size={13} aria-hidden="true" /> : <House size={13} aria-hidden="true" />} {outdoor ? 'Dış mekân' : 'İç mekân'}
    </span>
  );
}
