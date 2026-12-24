import { useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { Check, MapPin } from 'lucide-react';
import { api, ApiError, tokenStore } from '../api';
import { useAuth } from '../auth';
import { CitySearch } from '../components/CitySearch';
import { LocateButton } from '../components/LocateButton';
import { SpeciesPicker } from '../components/SpeciesPicker';
import { todayIso } from '../lib/format';
import type { City, Location, Species } from '../types';
import { AuthLayout } from '../components/AuthLayout';

const STEPS = ['Hesap', 'Konum', 'İlk bitki'] as const;

/**
 * Üç adımlı kayıt: 1) hesap bilgileri, 2) şehir, 3) ilk bitki.
 * Hesap ilk adımda oluşturulur ve token alınır; şehir arama ve katalog token gerektirdiği için sonraki adımlar
 * bu token'la çalışır. Kullanıcı oturuma ancak son adımda alınır (refreshUser); böylece "yalnızca misafir"
 * kuralı sihirbaz bitmeden kullanıcıyı ana sayfaya yönlendirmez. 2. ve 3. adım atlanabilir.
 */
export function RegisterPage() {
  const { refreshUser } = useAuth();
  const [step, setStep] = useState(0);
  const [displayName, setDisplayName] = useState('');

  const finish = () => refreshUser(); // Kullanıcı oturuma alınır; GuestOnly ana sayfaya yönlendirir.

  return (
    <AuthLayout title={['Hesap oluştur', 'Neredesiniz?', 'İlk bitkiniz'][step]}
      subtitle={[
        'Üç kısa adımda hazır olacaksınız.',
        'Hava tahmini ve sulama planı bu şehre göre hesaplanır.',
        'Katalogdan seçin; sulama aralığı otomatik dolsun.',
      ][step]}>
      <ol className="steps" aria-label="Kayıt adımları" data-testid="register-steps">
        {STEPS.map((label, i) => (
          <li key={label} className={i < step ? 'done' : i === step ? 'current' : undefined}
            aria-current={i === step ? 'step' : undefined}>
            <span className="step-dot">{i < step ? <Check size={14} aria-hidden="true" /> : i + 1}</span>
            {label}
          </li>
        ))}
      </ol>
      {step === 0 && <AccountStep onDone={(name) => { setDisplayName(name); setStep(1); }} />}
      {step === 1 && <LocationStep onDone={() => setStep(2)} />}
      {step === 2 && <FirstPlantStep displayName={displayName} onDone={finish} />}
      {step === 0 && <p className="auth-switch">Zaten hesabınız var mı? <Link to="/giris">Giriş yapın</Link></p>}
    </AuthLayout>
  );
}

function AccountStep({ onDone }: { onDone: (displayName: string) => void }) {
  const [form, setForm] = useState({ displayName: '', email: '', password: '' });
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);

  const update = (field: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) =>
    setForm((current) => ({ ...current, [field]: e.target.value }));

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      await api.register(form.email, form.password, form.displayName);
      tokenStore.set(await api.login(form.email, form.password));
      onDone(form.displayName.trim());
    } catch (e) {
      if (e instanceof ApiError) {
        setError(e.message);
        setFieldErrors(e.fieldErrors);
      } else {
        setError('Kayıt oluşturulamadı');
      }
      setBusy(false);
    }
  }

  return (
    <>
      {error && <div className="alert alert-error" role="alert" data-testid="register-error">{error}</div>}
      <form onSubmit={handleSubmit} className="form" data-testid="register-form">
        <label className="field">
          <span>Adınız</span>
          <input id="displayName" autoComplete="name" required maxLength={100} value={form.displayName} onChange={update('displayName')} />
          {fieldErrors.displayName && <small className="field-error">{fieldErrors.displayName}</small>}
        </label>
        <label className="field">
          <span>E-posta</span>
          <input id="email" type="email" autoComplete="email" required maxLength={254} value={form.email} onChange={update('email')} />
          {fieldErrors.email && <small className="field-error">{fieldErrors.email}</small>}
        </label>
        <label className="field">
          <span>Şifre</span>
          <input id="password" type="password" autoComplete="new-password" required minLength={8} maxLength={72}
                 value={form.password} onChange={update('password')} />
          <small className="hint">En az 8 karakter</small>
          {fieldErrors.password && <small className="field-error">{fieldErrors.password}</small>}
        </label>
        <button type="submit" className="button button-primary button-block" disabled={busy} data-testid="register-submit">
          {busy ? 'Hesap oluşturuluyor…' : 'Devam'}
        </button>
      </form>
    </>
  );
}

function LocationStep({ onDone }: { onDone: () => void }) {
  const [current, setCurrent] = useState<Location | null>(null);
  const [chosen, setChosen] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.me().then((u) => { setCurrent(u.location); setChosen(u.locationChosen); }).catch(() => setCurrent(null));
  }, []);

  async function select(city: City) {
    setError(null);
    try {
      const user = await api.changeLocation({ cityName: city.name, latitude: city.latitude, longitude: city.longitude });
      setCurrent(user.location);
      setChosen(true);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Konum kaydedilemedi');
    }
  }

  return (
    <div className="form" data-testid="location-step">
      {current && (
        <p className="current-location" data-testid="register-city">
          <MapPin size={18} /> <strong>{current.cityName}</strong>
        </p>
      )}
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      <div className="locate-row">
        <LocateButton onFound={select} />
        <span className="muted small">veya şehrinizi arayın</span>
      </div>
      <CitySearch onSelect={select} />
      {!chosen && current && (
        <p className="muted small" data-testid="location-default-note">Atlarsanız hava durumu şimdilik {current.cityName} için gösterilir; sonra değiştirebilirsiniz.</p>
      )}
      <button type="button" className={`button button-block ${chosen ? 'button-primary' : 'button-ghost'}`} onClick={onDone} data-testid="location-next">
        {chosen && current ? `${current.cityName} ile devam` : 'Şimdilik atla'}
      </button>
    </div>
  );
}

function FirstPlantStep({ displayName, onDone }: { displayName: string; onDone: () => void }) {
  const [catalog, setCatalog] = useState<Species[]>([]);
  const [species, setSpecies] = useState<Species | null>(null);
  const [name, setName] = useState('');
  const [outdoor, setOutdoor] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api.species().then(setCatalog).catch(() => setCatalog([]));
  }, []);

  const select = (s: Species | null) => {
    setSpecies(s);
    if (s) setName(s.commonName);
  };

  async function save(event: FormEvent) {
    event.preventDefault();
    if (!species) return;
    setBusy(true);
    setError(null);
    try {
      await api.createPlant({
        name: name.trim() || species.commonName,
        species: species.scientificName,
        speciesId: species.id,
        wateringIntervalDays: species.wateringIntervalDays,
        fertilizingIntervalDays: species.fertilizingIntervalDays,
        outdoor,
        lastWatered: todayIso(),
        lastFertilized: null,
      });
      await onDone();
    } catch (e) {
      setError(e instanceof ApiError ? Object.values(e.fieldErrors)[0] ?? e.message : 'Bitki eklenemedi');
      setBusy(false);
    }
  }

  return (
    <form className="form" onSubmit={save} data-testid="first-plant-step">
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      <p className="muted">Hoş geldiniz{displayName ? `, ${displayName.split(' ')[0]}` : ''}! Evinizdeki bir bitkiyle başlayın; bugün sulanmış sayılır.</p>
      <SpeciesPicker species={catalog} selected={species} onSelect={select} />
      {species && (
        <>
          <label className="field">
            <span>Bitkinin adı</span>
            <input id="plantName" maxLength={100} value={name} onChange={(e) => setName(e.target.value)} />
          </label>
          <label className="switch">
            <input type="checkbox" checked={outdoor} onChange={(e) => setOutdoor(e.target.checked)} data-testid="first-plant-outdoor" />
            <span>Dış mekânda (balkon, bahçe)</span>
          </label>
        </>
      )}
      <button type="submit" className="button button-primary button-block" disabled={!species || busy} data-testid="first-plant-save">
        {busy ? 'Ekleniyor…' : 'Ekle ve başla'}
      </button>
      <button type="button" className="button button-ghost button-block" disabled={busy} onClick={() => onDone()} data-testid="first-plant-skip">
        Şimdilik atla
      </button>
    </form>
  );
}
