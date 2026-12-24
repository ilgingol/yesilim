import { useState } from 'react';
import { Link } from 'react-router-dom';
import { MapPin, Search } from 'lucide-react';
import { iAmIn } from '../lib/format';
import { api, ApiError } from '../api';
import { useAuth } from '../auth';
import { LocateButton } from './LocateButton';
import { useToast } from './Toast';
import type { City } from '../types';

/**
 * Şehrini hiç seçmemiş kullanıcıya (varsayılan İstanbul) hava durumunun hangi şehre göre olduğunu söyler.
 * "Hava ve bitkileriniz" bölümünün içinde küçük bir satırdır; sayfanın üstünü kaplamaz.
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
      <MapPin size={18} aria-hidden="true" className="location-banner-icon" />
      <p className="location-banner-text" id="location-banner-title">
        Şehrinizi henüz seçmediniz; hava <b>{location.cityName}</b> için hesaplanıyor.
      </p>
      <div className="location-banner-actions">
        <LocateButton onFound={save} className="button button-primary button-small" />
        <Link to="/ayarlar" className="button button-ghost button-small" data-testid="location-search">
          <Search size={16} aria-hidden="true" /> Şehir ara
        </Link>
        <button type="button" className="button button-ghost button-small" disabled={busy}
          onClick={() => save({ name: location.cityName, latitude: location.latitude, longitude: location.longitude })}
          data-testid="location-confirm">
          Evet, {iAmIn(location.cityName)}
        </button>
      </div>
    </section>
  );
}
