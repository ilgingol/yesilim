import { useState, type FormEvent } from 'react';
import { MapPin, Search } from 'lucide-react';
import { api, ApiError } from '../api';
import { useAuth } from '../auth';
import { useToast } from '../components/Toast';
import type { City } from '../types';

const MIN_QUERY_LENGTH = 2;

/** Hesap bilgileri ve hava tahmininin alınacağı şehrin seçimi. */
export function SettingsPage() {
  const { user, refreshUser } = useAuth();
  const toast = useToast();
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<City[] | null>(null);
  const [searchError, setSearchError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function handleSearch(event: FormEvent) {
    event.preventDefault();
    const trimmed = query.trim();
    if (trimmed.length < MIN_QUERY_LENGTH) {
      setSearchError(`En az ${MIN_QUERY_LENGTH} harf yazın.`);
      setResults(null);
      return;
    }
    setBusy(true);
    setSearchError(null);
    try {
      setResults(await api.searchCities(trimmed));
    } catch (e) {
      setSearchError(e instanceof ApiError ? e.message : 'Şehir aranamadı');
      setResults(null);
    } finally {
      setBusy(false);
    }
  }

  async function select(city: City) {
    try {
      await api.changeLocation({ cityName: city.name, latitude: city.latitude, longitude: city.longitude });
      await refreshUser();
      setResults(null);
      setQuery('');
      toast.success(`Konum ${city.name} olarak kaydedildi`);
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Konum kaydedilemedi');
    }
  }

  if (!user) return null;

  return (
    <div className="page page-narrow">
      <h1>Ayarlar</h1>

      <section className="card">
        <h2 className="card-title">Hesap</h2>
        <dl className="info-list">
          <div><dt>Ad</dt><dd>{user.displayName}</dd></div>
          <div><dt>E-posta</dt><dd>{user.email}</dd></div>
        </dl>
      </section>

      <section className="card">
        <h2 className="card-title">Konum</h2>
        <p className="muted">Hava tahmini ve bakım planları bu şehre göre hesaplanır.</p>
        <p className="current-location" data-testid="settings-city">
          <MapPin size={18} /> <strong>{user.location.cityName}</strong>
          <span className="muted small">{user.location.latitude.toFixed(2)}, {user.location.longitude.toFixed(2)}</span>
        </p>

        <form onSubmit={handleSearch} className="search-form" data-testid="city-search-form">
          <label className="search">
            <Search size={18} />
            <input id="query" type="search" placeholder="Şehir ara (ör. İzmir)" value={query} maxLength={100}
                   onChange={(e) => setQuery(e.target.value)} aria-label="Şehir ara" />
          </label>
          <button type="submit" className="button button-primary" disabled={busy} data-testid="city-search-button">
            {busy ? 'Aranıyor…' : 'Ara'}
          </button>
        </form>

        {searchError && <p className="field-error" role="alert" data-testid="search-error">{searchError}</p>}
        {results && results.length === 0 && <p className="muted" data-testid="no-results">Eşleşen şehir bulunamadı.</p>}
        {results && results.length > 0 && (
          <ul className="city-results" data-testid="city-results">
            {results.map((city) => (
              <li key={`${city.latitude},${city.longitude}`} className="city-result">
                <div>
                  <strong>{city.name}</strong>
                  <span className="muted small">{[city.region, city.country].filter(Boolean).join(', ')}</span>
                </div>
                <button type="button" className="button button-ghost button-small" onClick={() => select(city)}>Seç</button>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
