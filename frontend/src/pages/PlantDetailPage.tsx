import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, Droplet, History, MessageCircleQuestion, Pencil, Sprout, Trash2 } from 'lucide-react';
import { api, ApiError } from '../api';
import { CareButton } from '../components/CareButton';
import { CareInfo } from '../components/CareInfo';
import { categoryClass } from '../components/PlantArt';
import { HealthBadge } from '../components/HealthBadge';
import { PhotoControls } from '../components/PhotoControls';
import { PlantJournal } from '../components/PlantJournal';
import { PlantVisual } from '../components/PlantVisual';
import { ErrorState } from '../components/ErrorState';
import { Spinner } from '../components/Spinner';
import { useToast } from '../components/Toast';
import { careDoneLabel, formatLongDate, formatShortDate, relativeDay, speciesSubtitle, todayIso } from '../lib/format';
import { useAsync } from '../hooks/useAsync';
import { useCatalog } from '../hooks/useCatalog';

/** Bitki ayrıntısı: fotoğraf, bakım planları, bilgiler, sağlık ve notlar, bakım geçmişi. */
export function PlantDetailPage() {
  const id = Number(useParams().id);
  const navigate = useNavigate();
  const toast = useToast();
  const [confirmDelete, setConfirmDelete] = useState(false);
  const catalog = useCatalog();

  const { data, error, loading, reload } = useAsync(async () => {
    const [plants, history] = await Promise.all([api.plants(), api.history(id)]);
    const item = plants.find((p) => p.plant.id === id);
    if (!item) throw new ApiError({ status: 404, detail: 'Bitki bulunamadı' });
    return { item, history };
  }, [id]);

  if (loading && !data) return <Spinner label="Bitki yükleniyor" />;
  if (error && !data) return <ErrorState message={error} />;
  if (!data) return null;

  const { plant, plan, fertilizing } = data.item;
  const today = todayIso();
  const species = plant.speciesId === null ? null : catalog.byId.get(plant.speciesId) ?? null;

  async function handleDelete() {
    try {
      await api.deletePlant(plant.id);
      toast.success(`${plant.name} silindi`);
      navigate('/bitkiler', { replace: true });
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Bitki silinemedi');
    }
  }

  return (
    <div className="page">
      <Link to="/bitkiler" className="back-link"><ArrowLeft size={16} /> Bitkilerim</Link>

      <div className="page-header detail-header">
        <div className="detail-identity">
          <span className={`detail-art ${categoryClass(species?.category ?? null)}`}>
            <PlantVisual plantId={plant.id} plantName={plant.name} photoVersion={plant.photoUpdatedAt}
              category={species?.category ?? null} slug={species?.slug} size={84} />
          </span>
          <div>
            <h1 data-testid="plant-title">{plant.name}</h1>
            <p className="muted">
              {speciesSubtitle(plant.name, species?.commonName, plant.species) ?? 'Tür belirtilmedi'} · {plant.outdoor ? 'Dış mekân' : 'İç mekân'}
            </p>
            {plant.health !== 'HEALTHY' && <HealthBadge health={plant.health} />}
            <PhotoControls plant={plant} onChange={reload} />
          </div>
        </div>
        <div className="actions">
          <Link to={`/sorular?bitki=${plant.id}`} className="button button-primary" data-testid="ask-gardener"><MessageCircleQuestion size={16} /> Bahçıvana sor</Link>
          <Link to={`/bitkiler/${plant.id}/duzenle`} className="button button-ghost" data-testid="edit-plant"><Pencil size={16} /> Düzenle</Link>
          {confirmDelete ? (
            <span className="confirm" role="group" aria-label="Silme onayı">
              <span>Silinsin mi?</span>
              <button type="button" className="button button-danger button-small" onClick={handleDelete} data-testid="confirm-delete">Evet, sil</button>
              <button type="button" className="button button-ghost button-small" onClick={() => setConfirmDelete(false)}>Vazgeç</button>
            </span>
          ) : (
            <button type="button" className="button button-ghost button-danger-text" onClick={() => setConfirmDelete(true)} data-testid="delete-plant">
              <Trash2 size={16} /> Sil
            </button>
          )}
        </div>
      </div>

      <div className="detail-grid">
        <section className="card plan-card">
          <span className="plan-icon task-water" aria-hidden="true"><Droplet size={20} /></span>
          <h2 className="card-title">Sulama</h2>
          <p className="plan-big">{relativeDay(today, plan.nextWatering)}</p>
          <p className="muted">{formatLongDate(plan.nextWatering)}</p>
          <p className="plan-reason">{plan.reason}</p>
          <p className="small muted">Her {plant.wateringIntervalDays} günde bir · son: {formatShortDate(plant.lastWatered)}</p>
          <CareButton plantId={plant.id} plantName={plant.name} type="WATERED" onDone={reload} />
        </section>

        <section className="card plan-card">
          <span className="plan-icon task-fertilize" aria-hidden="true"><Sprout size={20} /></span>
          <h2 className="card-title">Gübreleme</h2>
          {fertilizing ? (
            <>
              <p className="plan-big">{relativeDay(today, fertilizing.nextFertilizing)}</p>
              <p className="muted">{formatLongDate(fertilizing.nextFertilizing)}</p>
              <p className="plan-reason">{fertilizing.reason}</p>
              <p className="small muted">
                Her {plant.fertilizingIntervalDays} günde bir
                {plant.lastFertilized && <> · son: {formatShortDate(plant.lastFertilized)}</>}
              </p>
              <CareButton plantId={plant.id} plantName={plant.name} type="FERTILIZED" onDone={reload} />
            </>
          ) : (
            <>
              <p className="muted">Bu bitki için gübreleme takibi kapalı.</p>
              <Link to={`/bitkiler/${plant.id}/duzenle`}>Gübreleme aralığı ekle</Link>
            </>
          )}
        </section>
      </div>

      {species && <CareInfo species={species} />}

      <PlantJournal plant={plant} onPlantChange={reload} />

      <section className="card">
        <h2 className="card-title"><History size={18} /> Bakım geçmişi</h2>
        {data.history.length === 0 ? (
          <p className="muted" data-testid="history-empty">Henüz kayıtlı bakım yok. "Suladım" veya "Gübreledim" dediğinizde burada görünür.</p>
        ) : (
          <ol className="timeline" data-testid="history">
            {data.history.map((event) => (
              <li key={event.id} className={`timeline-item timeline-${event.type === 'WATERED' ? 'water' : 'fertilize'}`}>
                {event.type === 'WATERED' ? <Droplet size={16} /> : <Sprout size={16} />}
                <span className="timeline-label">{careDoneLabel[event.type]}</span>
                <span className="muted">{formatLongDate(event.date)} · {relativeDay(today, event.date)}</span>
              </li>
            ))}
          </ol>
        )}
      </section>
    </div>
  );
}
