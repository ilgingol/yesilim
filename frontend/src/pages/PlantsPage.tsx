import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Armchair, LayoutGrid, List, PawPrint, Plus, Search, Sprout, Trees } from 'lucide-react';
import { api } from '../api';
import { CareButton } from '../components/CareButton';
import { lightIcon, lightLabel } from '../components/CareInfo';
import { categoryClass } from '../components/PlantArt';
import { HealthBadge } from '../components/HealthBadge';
import { PlantVisual } from '../components/PlantVisual';
import { WaterBar } from '../components/WaterBar';
import { ErrorState } from '../components/ErrorState';
import { Spinner } from '../components/Spinner';
import { filterLabel, matchesFilter, sortLabel, sortPlants, type PlantFilter, type PlantSort } from '../lib/plantFilters';
import { formatShortDate, relativeDay, speciesSubtitle, todayIso } from '../lib/format';
import type { PlantWithPlan, Species } from '../types';
import { useAsync } from '../hooks/useAsync';
import { useCatalog } from '../hooks/useCatalog';

type View = 'cards' | 'list';
const VIEW_KEY = 'yesilim.plantView';

export function PlantsPage() {
  const { data, error, loading, reload } = useAsync(api.plants);
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState<PlantFilter>('all');
  const [sort, setSort] = useState<PlantSort>('need');
  const [view, setView] = useState<View>(() => (localStorage.getItem(VIEW_KEY) === 'list' ? 'list' : 'cards'));
  const catalog = useCatalog();

  if (loading && !data) return <Spinner label="Bitkiler yükleniyor" />;
  if (error && !data) return <ErrorState message={error} onRetry={reload} />;
  if (!data) return null;

  const needle = query.trim().toLocaleLowerCase('tr-TR');
  const today = todayIso();
  const visible = sortPlants(
    data.filter((item) => matchesFilter(item, filter, today)
      && `${item.plant.name} ${item.plant.species ?? ''}`.toLocaleLowerCase('tr-TR').includes(needle)),
    sort, today);
  const speciesOf = (item: PlantWithPlan) => catalog.byId.get(item.plant.speciesId ?? -1) ?? null;
  const changeView = (next: View) => {
    localStorage.setItem(VIEW_KEY, next);
    setView(next);
  };

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Bitkilerim</h1>
          <p className="muted">{data.length} bitki</p>
        </div>
        <Link to="/bitkiler/yeni" className="button button-primary" data-testid="add-plant"><Plus size={18} /> Bitki ekle</Link>
      </div>

      {data.length === 0 ? (
        <section className="empty-state" data-testid="no-plants">
          <Sprout size={40} />
          <h2>Henüz bitki eklemediniz</h2>
          <p>Bitki ekledikçe sulama ve gübreleme planları burada görünür.</p>
        </section>
      ) : (
        <>
          <div className="plant-toolbar">
            <label className="search">
              <Search size={18} />
              <input type="search" placeholder="Bitki ara" value={query} onChange={(e) => setQuery(e.target.value)}
                     aria-label="Bitki ara" data-testid="plant-search" />
            </label>
            <select className="sort-select" value={sort} onChange={(e) => setSort(e.target.value as PlantSort)}
              aria-label="Sıralama" data-testid="plant-sort">
              {(Object.keys(sortLabel) as PlantSort[]).map((key) => <option key={key} value={key}>{sortLabel[key]}</option>)}
            </select>
            <div className="view-toggle" role="group" aria-label="Görünüm">
              <button type="button" aria-pressed={view === 'cards'} aria-label="Kart görünümü" title="Kart görünümü"
                onClick={() => changeView('cards')} data-testid="view-cards"><LayoutGrid size={18} /></button>
              <button type="button" aria-pressed={view === 'list'} aria-label="Liste görünümü" title="Liste görünümü"
                onClick={() => changeView('list')} data-testid="view-list"><List size={18} /></button>
            </div>
          </div>
          <div className="filter-chips" role="group" aria-label="Filtre">
            {(Object.keys(filterLabel) as PlantFilter[]).map((key) => (
              <button key={key} type="button" className="filter-chip" aria-pressed={filter === key}
                onClick={() => setFilter(key)} data-testid={`filter-${key}`}>
                {filterLabel[key]} <b>{data.filter((item) => matchesFilter(item, key, today)).length}</b>
              </button>
            ))}
          </div>
          {visible.length === 0 ? (
            <p className="muted" data-testid="no-match">Bu seçime uyan bitki yok.</p>
          ) : view === 'cards' ? (
            <ul className="plant-grid" data-testid="plant-list">
              {visible.map((item) => <PlantCard key={item.plant.id} item={item} species={speciesOf(item)} onChange={reload} />)}
            </ul>
          ) : (
            <ul className="plant-rows card" data-testid="plant-list">
              {visible.map((item) => <PlantRow key={item.plant.id} item={item} species={speciesOf(item)} onChange={reload} />)}
            </ul>
          )}
        </>
      )}
    </div>
  );
}

function PlantCard({ item, species, onChange }: { item: PlantWithPlan; species: Species | null; onChange: () => void }) {
  const { plant, plan, fertilizing } = item;
  const today = todayIso();
  const due = plan.nextWatering <= today;
  const subtitle = speciesSubtitle(plant.name, species?.commonName, plant.species);

  return (
    <li className="plant-card" data-testid="plant-card">
      <Link to={`/bitkiler/${plant.id}`} className={`plant-card-art ${categoryClass(species?.category ?? null)}`} tabIndex={-1} aria-hidden="true">
        <PlantVisual plantId={plant.id} plantName={plant.name} photoVersion={plant.photoUpdatedAt}
          category={species?.category ?? null} slug={species?.slug} size={92} />
        {plant.health !== 'HEALTHY' && <HealthBadge health={plant.health} />}
        <span className="art-badges">
          {species && <LightBadge species={species} />}
          {species?.toxicToPets && <span className="art-badge art-badge-warning" title="Evcil hayvanlar için zehirli"><PawPrint size={14} /></span>}
        </span>
      </Link>
      <div className="plant-card-head">
        <div>
          <Link to={`/bitkiler/${plant.id}`} className="plant-name">{plant.name}</Link>
          <p className="plant-species">{subtitle ?? '\u00a0'}</p>
        </div>
        <span className="badge">
          {plant.outdoor ? <><Trees size={14} /> Dış mekân</> : <><Armchair size={14} /> İç mekân</>}
        </span>
      </div>

      <dl className="plan-list">
        <div className={due ? 'plan plan-due' : 'plan'}>
          <dt>Sonraki sulama</dt>
          <dd>
            <strong data-testid="next-watering">{relativeDay(today, plan.nextWatering)}</strong>
            <span className="muted"> · {formatShortDate(plan.nextWatering)}</span>
          </dd>
          <dd><WaterBar today={today} lastWatered={plant.lastWatered} nextWatering={plan.nextWatering} /></dd>
          <dd className="plan-reason">{plan.reason}</dd>
        </div>
        <div className="plan">
          <dt>Sonraki gübreleme</dt>
          {fertilizing ? (
            <>
              <dd>
                <strong data-testid="next-fertilizing">{relativeDay(today, fertilizing.nextFertilizing)}</strong>
                <span className="muted"> · {formatShortDate(fertilizing.nextFertilizing)}</span>
              </dd>
              <dd className="plan-reason">{fertilizing.reason}</dd>
            </>
          ) : (
            <dd className="muted">Takip edilmiyor</dd>
          )}
        </div>
      </dl>

      <div className="plant-card-actions">
        <CareButton plantId={plant.id} plantName={plant.name} type="WATERED" onDone={onChange} compact />
        {fertilizing && <CareButton plantId={plant.id} plantName={plant.name} type="FERTILIZED" onDone={onChange} compact />}
      </div>
    </li>
  );
}

/** Liste görünümünün satırı: çok bitkisi olanlar için kısa ve taranabilir. */
function PlantRow({ item: { plant, plan }, species, onChange }: { item: PlantWithPlan; species: Species | null; onChange: () => void }) {
  const today = todayIso();
  const category = species?.category ?? null;
  return (
    <li className="plant-row" data-testid="plant-card">
      <span className={`task-visual ${categoryClass(category)}`}>
        <span className="task-photo">
          <PlantVisual plantId={plant.id} plantName={plant.name} photoVersion={plant.photoUpdatedAt} category={category} slug={species?.slug} size={44} />
        </span>
      </span>
      <div className="plant-row-name">
        <Link to={`/bitkiler/${plant.id}`} className="plant-name">{plant.name}</Link>
        <span className="muted small">{plant.outdoor ? 'Dış mekân' : 'İç mekân'}</span>
      </div>
      {plant.health !== 'HEALTHY' && <HealthBadge health={plant.health} />}
      <div className="plant-row-water">
        <WaterBar today={today} lastWatered={plant.lastWatered} nextWatering={plan.nextWatering} />
        <span className="small" data-testid="next-watering">{relativeDay(today, plan.nextWatering)}</span>
      </div>
      <CareButton plantId={plant.id} plantName={plant.name} type="WATERED" onDone={onChange} compact />
    </li>
  );
}

function LightBadge({ species }: { species: Species }) {
  const Icon = lightIcon[species.light];
  return <span className="art-badge" title={lightLabel[species.light]}><Icon size={14} /></span>;
}
