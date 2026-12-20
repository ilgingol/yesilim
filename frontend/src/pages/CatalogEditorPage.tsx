import { useState, type FormEvent } from 'react';
import { BookOpen, PawPrint, Pencil, Plus, Search, Trash2 } from 'lucide-react';
import { useAuth } from '../auth';
import { ApiError, api } from '../api';
import { lightLabel, difficultyLabel } from '../components/CareInfo';
import { categoryLabel } from '../components/PlantArt';
import { ErrorState } from '../components/ErrorState';
import { Spinner } from '../components/Spinner';
import { useToast } from '../components/Toast';
import type { Difficulty, LightLevel, PlantCategory, Species, SpeciesInput } from '../types';
import { useAsync } from '../useAsync';

const EMPTY: SpeciesInput = {
  commonName: '',
  scientificName: '',
  category: 'FOLIAGE',
  wateringIntervalDays: 7,
  fertilizingIntervalDays: 30,
  light: 'BRIGHT',
  difficulty: 'EASY',
  toxicToPets: false,
  outdoorFriendly: false,
  careTip: '',
};

type Editing = { id: number | null; input: SpeciesInput } | null;

/**
 * Bahçıvanın katalog sayfası: tür ekleme, düzenleme ve (hiçbir bitkinin kullanmadığı) türü silme.
 * Asıl yetki denetimi sunucudadır; burada bahçıvan olmayana anlaşılır bir mesaj gösterilir.
 */
export function CatalogEditorPage() {
  const { user, loading: authLoading } = useAuth();
  if (authLoading) return <Spinner label="Oturum kontrol ediliyor" />;
  if (user?.role !== 'GARDENER') {
    return (
      <div className="page">
        <section className="empty-state" data-testid="catalog-forbidden">
          <BookOpen size={40} />
          <h1>Bu sayfa bahçıvanlar içindir</h1>
          <p className="muted">Bitki kataloğunu bahçıvan rolündeki kullanıcılar düzenler. Yönetici bu rolü atayabilir.</p>
        </section>
      </div>
    );
  }
  return <CatalogEditor />;
}

function CatalogEditor() {
  const toast = useToast();
  const { data, error, loading, reload } = useAsync(api.species);
  const [query, setQuery] = useState('');
  const [editing, setEditing] = useState<Editing>(null);
  const [confirmId, setConfirmId] = useState<number | null>(null);

  if (loading && !data) return <Spinner label="Katalog yükleniyor" />;
  if (error && !data) return <ErrorState message={error} onRetry={reload} />;
  if (!data) return null;

  const q = query.trim().toLocaleLowerCase('tr-TR');
  const visible = q
    ? data.filter((s) => `${s.commonName} ${s.scientificName}`.toLocaleLowerCase('tr-TR').includes(q))
    : data;

  const remove = async (species: Species) => {
    try {
      await api.deleteSpecies(species.id);
      toast.success(`${species.commonName} katalogdan silindi`);
      setConfirmId(null);
      reload();
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Tür silinemedi');
      setConfirmId(null);
    }
  };

  const edit = ({ id, slug: _slug, ...input }: Species) => setEditing({ id, input });

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Bitki kataloğu</h1>
          <p className="muted">Kullanıcılar bitki eklerken bu türlerden seçer; sulama ve gübreleme aralıkları buradan dolar.</p>
        </div>
      </div>
      {editing && (
        <SpeciesForm editing={editing} onCancel={() => setEditing(null)}
          onSaved={(name) => { toast.success(`${name} kaydedildi`); setEditing(null); reload(); }} />
      )}
      <section className="card" data-testid="admin-catalog">
        <div className="chart-head">
          <h2 className="card-title">{data.length} tür</h2>
          <div className="toolbar">
            <label className="search">
              <Search size={16} aria-hidden="true" />
              <input type="search" placeholder="Tür ara" aria-label="Tür ara" value={query}
                onChange={(e) => setQuery(e.target.value)} data-testid="species-search" />
            </label>
            {!editing && (
              <button type="button" className="button button-primary button-small" onClick={() => setEditing({ id: null, input: EMPTY })}
                data-testid="add-species"><Plus size={16} /> Tür ekle</button>
            )}
          </div>
        </div>
        <div className="table-scroll">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Tür</th>
                <th scope="col">Kategori</th>
                <th scope="col" className="num">Sulama</th>
                <th scope="col" className="num">Gübreleme</th>
                <th scope="col"><span className="visually-hidden">İşlemler</span></th>
              </tr>
            </thead>
            <tbody>
              {visible.map((s) => (
                <tr key={s.id} data-testid="species-row">
                  <th scope="row">
                    <span className="user-cell">
                      {s.commonName}
                      {s.toxicToPets && <PawPrint size={14} className="toxic-icon" aria-label="Evcil hayvanlar için zehirli" />}
                    </span>
                    <em className="muted small">{s.scientificName}</em>
                  </th>
                  <td>{categoryLabel[s.category]}</td>
                  <td className="num">{s.wateringIntervalDays} gün</td>
                  <td className="num">{s.fertilizingIntervalDays ? `${s.fertilizingIntervalDays} gün` : '—'}</td>
                  <td>
                    {confirmId === s.id ? (
                      <span className="confirm" role="group" aria-label="Silme onayı">
                        <button type="button" className="button button-danger button-small" onClick={() => remove(s)}
                          data-testid="confirm-delete-species">Evet, sil</button>
                        <button type="button" className="button button-small" onClick={() => setConfirmId(null)}>Vazgeç</button>
                      </span>
                    ) : (
                      <span className="row-actions">
                        <button type="button" className="icon-button" onClick={() => edit(s)} aria-label={`${s.commonName} düzenle`}
                          data-testid={`edit-species-${s.id}`}><Pencil size={16} /></button>
                        <button type="button" className="icon-button icon-button-danger" onClick={() => setConfirmId(s.id)}
                          aria-label={`${s.commonName} sil`} data-testid={`delete-species-${s.id}`}><Trash2 size={16} /></button>
                      </span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {visible.length === 0 && <p className="muted">"{query}" ile eşleşen tür yok.</p>}
        <p className="hint">Bir bitkinin bağlı olduğu tür silinemez; bunun yerine bilgileri düzenlenebilir.</p>
      </section>
    </div>
  );
}

function SpeciesForm({ editing, onCancel, onSaved }: {
  editing: NonNullable<Editing>; onCancel: () => void; onSaved: (name: string) => void;
}) {
  const [form, setForm] = useState<SpeciesInput>(editing.input);
  const [trackFertilizing, setTrackFertilizing] = useState(editing.input.fertilizingIntervalDays != null);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [message, setMessage] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const set = <K extends keyof SpeciesInput>(key: K, value: SpeciesInput[K]) => setForm((f) => ({ ...f, [key]: value }));
  const fieldError = (name: string) => errors[name] && <small className="field-error" data-testid={`error-${name}`}>{errors[name]}</small>;

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setMessage(null);
    const input = { ...form, fertilizingIntervalDays: trackFertilizing ? form.fertilizingIntervalDays : null };
    try {
      const saved = editing.id == null ? await api.createSpecies(input) : await api.updateSpecies(editing.id, input);
      onSaved(saved.commonName);
    } catch (err) {
      if (err instanceof ApiError) {
        setErrors(err.fieldErrors);
        setMessage(Object.keys(err.fieldErrors).length > 0 ? 'Lütfen işaretli alanları düzeltin.' : err.message);
      } else {
        setMessage('Kaydedilemedi');
      }
    } finally {
      setBusy(false);
    }
  };

  return (
    <form className="card form" onSubmit={submit} noValidate data-testid="species-form">
      <h2 className="card-title">{editing.id == null ? 'Yeni tür' : `${editing.input.commonName} düzenle`}</h2>
      {message && <div className="alert alert-error" role="alert" data-testid="species-form-error">{message}</div>}
      <div className="field-row">
        <label className="field">
          <span>Tür adı</span>
          <input id="commonName" maxLength={100} value={form.commonName} onChange={(e) => set('commonName', e.target.value)} placeholder="ör. Çin gülü" />
          {fieldError('commonName')}
        </label>
        <label className="field">
          <span>Bilimsel ad</span>
          <input id="scientificName" maxLength={150} value={form.scientificName} onChange={(e) => set('scientificName', e.target.value)} placeholder="ör. Hibiscus rosa-sinensis" />
          {fieldError('scientificName')}
        </label>
      </div>
      <div className="field-row">
        <label className="field">
          <span>Kategori</span>
          <select id="category" value={form.category} onChange={(e) => set('category', e.target.value as PlantCategory)}>
            {Object.entries(categoryLabel).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select>
        </label>
        <label className="field">
          <span>Işık</span>
          <select id="light" value={form.light} onChange={(e) => set('light', e.target.value as LightLevel)}>
            {Object.entries(lightLabel).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select>
        </label>
        <label className="field">
          <span>Bakım zorluğu</span>
          <select id="difficulty" value={form.difficulty} onChange={(e) => set('difficulty', e.target.value as Difficulty)}>
            {Object.entries(difficultyLabel).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select>
        </label>
      </div>
      <div className="field-row">
        <label className="field">
          <span>Sulama aralığı (gün)</span>
          <input id="wateringIntervalDays" type="number" min={1} max={60} value={form.wateringIntervalDays}
            onChange={(e) => set('wateringIntervalDays', Number(e.target.value))} />
          {fieldError('wateringIntervalDays')}
        </label>
        <label className="field">
          <span>Gübreleme aralığı (gün)</span>
          <input id="fertilizingIntervalDays" type="number" min={7} max={180} disabled={!trackFertilizing}
            value={form.fertilizingIntervalDays ?? ''} onChange={(e) => set('fertilizingIntervalDays', Number(e.target.value))} />
          {fieldError('fertilizingIntervalDays')}
        </label>
      </div>
      <div className="switch-row">
        <label className="switch">
          <input type="checkbox" checked={trackFertilizing} onChange={(e) => {
            setTrackFertilizing(e.target.checked);
            if (e.target.checked && form.fertilizingIntervalDays == null) set('fertilizingIntervalDays', 30);
          }} />
          <span>Gübreleme önerilir</span>
        </label>
        <label className="switch">
          <input type="checkbox" checked={form.toxicToPets} onChange={(e) => set('toxicToPets', e.target.checked)} data-testid="toxic" />
          <span>Evcil hayvanlar için zehirli</span>
        </label>
        <label className="switch">
          <input type="checkbox" checked={form.outdoorFriendly} onChange={(e) => set('outdoorFriendly', e.target.checked)} />
          <span>Dış mekâna uygun</span>
        </label>
      </div>
      <label className="field">
        <span>Bakım ipucu</span>
        <textarea id="careTip" maxLength={300} rows={2} value={form.careTip} onChange={(e) => set('careTip', e.target.value)} />
        {fieldError('careTip')}
      </label>
      <div className="form-actions">
        <button type="submit" className="button button-primary" disabled={busy} data-testid="save-species">Kaydet</button>
        <button type="button" className="button" onClick={onCancel}>Vazgeç</button>
      </div>
    </form>
  );
}
