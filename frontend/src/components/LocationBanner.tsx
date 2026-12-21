import { useState } from 'react';
import { Link } from 'react-router-dom';
import { MapPin, Search } from 'lucide-react';
import { api, ApiError } from '../api';
import { useAuth } from '../auth';
import { LocateButton } from './LocateButton';
import { useToast } from './Toast';
import type { City } from '../types';

/**
 * Şehrini hiç seçmemiş kullanıcıya (varsayılan İstanbul) hava durumunun hangi şehre göre olduğunu söyler.
 * Kullanıcı konumunu bulunca, şehrini arayınca veya varsayılanı onaylayınca bir daha görünmez.
 */
export function LocationBanner({ onChanged }: { onChanged: () => void }) {
  const { user, refreshUser } = useAuth();
  const toast = useToast();
  const [busy, setBusy] = useState(false);

  if (!user || user.locationChosen) return null;
  const { location } = user;

  async function save(city: Pick<City, 'name' | 'latitude' | 'longitude'>) {
    setBusy(true);
    try {
      await api.changeLocation({ cityName: city.name, latitude: city.latitude, longitude: city.longitude });
      await refreshUser();
      toast.success(`Hava durumu artık ${city.name} için gösteriliyor`);
      onChanged();
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Konum kaydedilemedi');
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="location-banner" data-testid="location-banner" aria-labelledby="location-banner-title">
      <span className="location-banner-icon"><MapPin size={22} aria-hidden="true" /></span>
      <div className="location-banner-text">
        <strong id="location-banner-title">Hava durumu şu an {location.cityName} için gösteriliyor</strong>
        <p>Sulama önerilerinin doğru olması için bulunduğunuz şehri seçin.</p>
      </div>
      <div className="location-banner-actions">
        <LocateButton onFound={save} className="button button-primary button-small" />
        <Link to="/ayarlar" className="button button-ghost button-small" data-testid="location-search">
          <Search size={16} aria-hidden="true" /> Şehir ara
        </Link>
        <button type="button" className="button button-ghost button-small" disabled={busy}
          onClick={() => save({ name: location.cityName, latitude: location.latitude, longitude: location.longitude })}
          data-testid="location-confirm">
          {location.cityName} doğru
        </button>
      </div>
    </section>
  );
}
