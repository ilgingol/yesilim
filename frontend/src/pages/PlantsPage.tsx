import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Armchair, Plus, Search, Sprout, Trees } from 'lucide-react';
import { api } from '../api';
import { CareButton } from '../components/CareButton';
import { ErrorState } from '../components/ErrorState';
import { Spinner } from '../components/Spinner';
import { formatShortDate, relativeDay, todayIso } from '../format';
import type { PlantWithPlan } from '../types';
import { useAsync } from '../useAsync';

export function PlantsPage() {
  const { data, error, loading, reload } = useAsync(api.plants);
  const [query, setQuery] = useState('');

  if (loading && !data) return <Spinner label="Bitkiler yükleniyor" />;
  if (error && !data) return <ErrorState message={error} onRetry={reload} />;
  if (!data) return null;

  const needle = query.trim().toLocaleLowerCase('tr-TR');
  const visible = needle
    ? data.filter(({ plant }) =>
        `${plant.name} ${plant.species ?? ''}`.toLocaleLowerCase('tr-TR').includes(needle))
    : data;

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
          {data.length > 3 && (
            <label className="search">
              <Search size={18} />
              <input type="search" placeholder="Bitki ara" value={query} onChange={(e) => setQuery(e.target.value)}
                     aria-label="Bitki ara" data-testid="plant-search" />
            </label>
          )}
          {visible.length === 0 && <p className="muted">"{query}" ile eşleşen bitki yok.</p>}
          <ul className="plant-grid" data-testid="plant-list">
            {visible.map((item) => <PlantCard key={item.plant.id} item={item} onChange={reload} />)}
          </ul>
        </>
      )}
    </div>
  );
}

function PlantCard({ item, onChange }: { item: PlantWithPlan; onChange: () => void }) {
  const { plant, plan, fertilizing } = item;
  const today = todayIso();
  const due = plan.nextWatering <= today;

  return (
    <li className="plant-card" data-testid="plant-card">
      <div className="plant-card-head">
        <div>
          <Link to={`/bitkiler/${plant.id}`} className="plant-name">{plant.name}</Link>
          {plant.species && <p className="plant-species">{plant.species}</p>}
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
