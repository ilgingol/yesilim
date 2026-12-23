import { MapPin } from 'lucide-react';
import { api, ApiError } from '../api';
import { useAuth } from '../auth';
import { AccountSettings } from '../components/AccountSettings';
import { CitySearch } from '../components/CitySearch';
import { LocateButton } from '../components/LocateButton';
import { useToast } from '../components/Toast';
import type { City } from '../types';

/** Kullanıcının ayarları: hesap (ad, şifre) ve hava tahmininin alınacağı şehir. Geniş ekranda iki sütun. */
export function SettingsPage() {
  const { user, refreshUser } = useAuth();
  const toast = useToast();
  async function select(city: City) {
    try {
      await api.changeLocation({ cityName: city.name, latitude: city.latitude, longitude: city.longitude });
      await refreshUser();
      toast.success(`Konum ${city.name} olarak kaydedildi`);
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Konum kaydedilemedi');
    }
  }

  if (!user) return null;

  return (
    <div className="page">
      <h1>Ayarlar</h1>
      <div className="settings-grid">
        <div className="settings-column">
          <AccountSettings />
        </div>
        <div className="settings-column">
          <section className="card">
            <h2 className="card-title"><MapPin size={18} aria-hidden="true" /> Konum</h2>
            <p className="muted">Hava tahmini ve bakım planları bu şehre göre hesaplanır.</p>
            <p className="current-location" data-testid="settings-city">
              <MapPin size={18} /> <strong>{user.location.cityName}</strong>
              <span className="muted small">{user.location.latitude.toFixed(2)}, {user.location.longitude.toFixed(2)}</span>
            </p>
            {!user.locationChosen && (
              <p className="muted small" data-testid="settings-city-default">
                Bu varsayılan şehir; henüz siz seçmediniz. Konumunuzu bulun veya şehrinizi arayın.
              </p>
            )}

            <div className="locate-row">
              <LocateButton onFound={select} />
              <span className="muted small">veya şehrinizi arayın</span>
            </div>
            <CitySearch onSelect={select} />
          </section>
        </div>
      </div>
    </div>
  );
}
