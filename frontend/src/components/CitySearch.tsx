import { useState, type FormEvent } from 'react';
import { Search } from 'lucide-react';
import { api, ApiError } from '../api';
import type { City } from '../types';

const MIN_QUERY_LENGTH = 2;

/** Şehir arama kutusu ve sonuç listesi; seçilen şehir `onSelect` ile bildirilir (Ayarlar ve kayıt sihirbazı). */
export function CitySearch({ onSelect, selectLabel = 'Seç' }: { onSelect: (city: City) => void; selectLabel?: string }) {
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

  function choose(city: City) {
    setResults(null);
    setQuery('');
    onSelect(city);
  }

  return (
    <>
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
              <button type="button" className="button button-ghost button-small" onClick={() => choose(city)}>{selectLabel}</button>
            </li>
          ))}
        </ul>
      )}
    </>
  );
}
