import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { api, ApiError } from '../api';
import { ErrorState } from '../components/ErrorState';
import { SpeciesPicker } from '../components/SpeciesPicker';
import { Spinner } from '../components/Spinner';
import { useToast } from '../components/Toast';
import { todayIso } from '../lib/format';
import type { PlantInput, Species } from '../types';
import { useCatalog } from '../hooks/useCatalog';

interface FormState {
  speciesId: number | null;
  name: string;
  species: string;
  wateringIntervalDays: string;
  outdoor: boolean;
  lastWatered: string;
  trackFertilizing: boolean;
  fertilizingIntervalDays: string;
  lastFertilized: string;
}

const emptyForm = (): FormState => ({
  speciesId: null,
  name: '',
  species: '',
  wateringIntervalDays: '3',
  outdoor: false,
  lastWatered: todayIso(),
  trackFertilizing: false,
  fertilizingIntervalDays: '30',
  lastFertilized: '',
});

/** Form değerlerini API isteğine çevirir. Gübreleme takibi kapalıysa ilgili alanlar boş gönderilir. */
export function toPlantInput(form: FormState): PlantInput {
  return {
    name: form.name.trim(),
    species: form.species.trim() || null,
    wateringIntervalDays: Number(form.wateringIntervalDays),
    outdoor: form.outdoor,
    lastWatered: form.lastWatered,
    fertilizingIntervalDays: form.trackFertilizing ? Number(form.fertilizingIntervalDays) : null,
    lastFertilized: form.trackFertilizing && form.lastFertilized ? form.lastFertilized : null,
    speciesId: form.speciesId,
  };
}

/** Yeni bitki ekleme ve düzenleme formu (adres /bitkiler/yeni veya /bitkiler/:id/duzenle). */
export function PlantFormPage() {
  const params = useParams();
  const editingId = params.id ? Number(params.id) : null;
  const navigate = useNavigate();
  const toast = useToast();
  const [form, setForm] = useState<FormState>(emptyForm);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [loading, setLoading] = useState(editingId !== null);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);
  const catalog = useCatalog();
  const selectedSpecies = form.speciesId === null ? null : catalog.byId.get(form.speciesId) ?? null;

  useEffect(() => {
    if (editingId === null) return;
    api.plant(editingId)
      .then((plant) => setForm({
        speciesId: plant.speciesId,
        name: plant.name,
        species: plant.species ?? '',
        wateringIntervalDays: String(plant.wateringIntervalDays),
        outdoor: plant.outdoor,
        lastWatered: plant.lastWatered,
        trackFertilizing: plant.fertilizingIntervalDays !== null,
        fertilizingIntervalDays: String(plant.fertilizingIntervalDays ?? 30),
        lastFertilized: plant.lastFertilized ?? '',
      }))
      .catch((e) => setLoadError(e instanceof ApiError ? e.message : 'Bitki yüklenemedi'))
      .finally(() => setLoading(false));
  }, [editingId]);

  const set = <K extends keyof FormState>(field: K, value: FormState[K]) =>
    setForm((current) => ({ ...current, [field]: value }));

  /** Katalogdan seçilen türün önerilen değerlerini forma uygular. Kullanıcının kendi yazdığı ad korunur. */
  function selectSpecies(species: Species | null) {
    setForm((current) => {
      if (species === null) return { ...current, speciesId: null };
      const nameIsDefault = current.name.trim() === '' || current.name === selectedSpecies?.commonName;
      return {
        ...current,
        speciesId: species.id,
        name: nameIsDefault ? species.commonName : current.name,
        species: species.scientificName,
        wateringIntervalDays: String(species.wateringIntervalDays),
        trackFertilizing: species.fertilizingIntervalDays !== null || current.trackFertilizing,
        fertilizingIntervalDays: String(species.fertilizingIntervalDays ?? current.fertilizingIntervalDays),
      };
    });
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      const input = toPlantInput(form);
      const saved = editingId === null ? await api.createPlant(input) : await api.updatePlant(editingId, input);
      toast.success(editingId === null ? `${saved.name} eklendi` : `${saved.name} güncellendi`);
      navigate(`/bitkiler/${saved.id}`, { replace: true });
    } catch (e) {
      if (e instanceof ApiError) {
        setError(Object.keys(e.fieldErrors).length > 0 ? 'Lütfen işaretli alanları düzeltin.' : e.message);
        setFieldErrors(e.fieldErrors);
      } else {
        setError('Bitki kaydedilemedi');
      }
      setBusy(false);
    }
  }

  if (loading) return <Spinner label="Bitki yükleniyor" />;
  if (loadError) return <ErrorState message={loadError} />;

  const today = todayIso();
  const fieldError = (name: string) =>
    fieldErrors[name] && <small className="field-error" data-testid={`error-${name}`}>{fieldErrors[name]}</small>;

  return (
    <div className="page page-narrow">
      <Link to={editingId === null ? '/bitkiler' : `/bitkiler/${editingId}`} className="back-link">
        <ArrowLeft size={16} /> Vazgeç
      </Link>
      <h1>{editingId === null ? 'Yeni bitki' : 'Bitkiyi düzenle'}</h1>

      {error && <div className="alert alert-error" role="alert" data-testid="form-error">{error}</div>}

      <form onSubmit={handleSubmit} className="card form" data-testid="plant-form" noValidate>
        {catalog.species.length > 0 && (
          <div className="field">
            <span>Tür <em className="optional">katalogdan seçerseniz bakım değerleri otomatik dolar</em></span>
            <SpeciesPicker species={catalog.species} selected={selectedSpecies} onSelect={selectSpecies} />
            {fieldError('speciesId')}
          </div>
        )}

        <label className="field">
          <span>Bitki adı</span>
          <input id="name" required maxLength={100} value={form.name} onChange={(e) => set('name', e.target.value)}
                 placeholder="ör. Salondaki fesleğen" />
          {fieldError('name')}
        </label>

        <label className="field">
          <span>Bilimsel ad <em className="optional">isteğe bağlı</em></span>
          <input id="species" maxLength={150} value={form.species} onChange={(e) => set('species', e.target.value)}
                 placeholder="ör. Ocimum basilicum" />
          {fieldError('species')}
        </label>

        <div className="field-row">
          <label className="field">
            <span>Sulama aralığı (gün)</span>
            <input id="wateringIntervalDays" type="number" min={1} max={60} required value={form.wateringIntervalDays}
                   onChange={(e) => set('wateringIntervalDays', e.target.value)} />
            {fieldError('wateringIntervalDays')}
          </label>
          <label className="field">
            <span>Son sulama</span>
            <input id="lastWatered" type="date" max={today} required value={form.lastWatered}
                   onChange={(e) => set('lastWatered', e.target.value)} />
            {fieldError('lastWatered')}
          </label>
        </div>

        <fieldset className="segmented" aria-label="Bitkinin yeri">
          <legend>Yeri</legend>
          <label className={!form.outdoor ? 'active' : ''}>
            <input type="radio" name="outdoor" checked={!form.outdoor} onChange={() => set('outdoor', false)} data-testid="indoor" />
            İç mekân
          </label>
          <label className={form.outdoor ? 'active' : ''}>
            <input type="radio" name="outdoor" checked={form.outdoor} onChange={() => set('outdoor', true)} data-testid="outdoor" />
            Dış mekân
          </label>
        </fieldset>
        <p className="hint">Dış mekândaki bitkilerde yağmurlu günlerde sulama ve gübreleme ertelenir.</p>

        <label className="switch">
          <input type="checkbox" checked={form.trackFertilizing} onChange={(e) => set('trackFertilizing', e.target.checked)}
                 data-testid="track-fertilizing" />
          <span>Gübreleme takvimi tut</span>
        </label>

        {form.trackFertilizing && (
          <div className="field-row">
            <label className="field">
              <span>Gübreleme aralığı (gün)</span>
              <input id="fertilizingIntervalDays" type="number" min={7} max={180} value={form.fertilizingIntervalDays}
                     onChange={(e) => set('fertilizingIntervalDays', e.target.value)} />
              {fieldError('fertilizingIntervalDays')}
            </label>
            <label className="field">
              <span>Son gübreleme <em className="optional">isteğe bağlı</em></span>
              <input id="lastFertilized" type="date" max={today} value={form.lastFertilized}
                     onChange={(e) => set('lastFertilized', e.target.value)} />
              {fieldError('lastFertilized')}
            </label>
          </div>
        )}

        <button type="submit" className="button button-primary" disabled={busy} data-testid="save-plant">
          {busy ? 'Kaydediliyor…' : 'Kaydet'}
        </button>
      </form>
    </div>
  );
}
