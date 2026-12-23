import { api, ApiError } from './api';
import type { City } from './types';

/** Tarayıcı konum bulabiliyor mu? (Eski tarayıcılarda ve güvenli olmayan bağlantılarda `geolocation` yoktur.) */
export const canLocate = () => typeof navigator !== 'undefined' && 'geolocation' in navigator;

const messages: Record<number, string> = {
  1: 'Konum izni verilmedi. Şehrinizi arayarak seçebilirsiniz.',
  2: 'Konumunuz bulunamadı. Şehrinizi arayarak seçebilirsiniz.',
  3: 'Konum bulma çok uzun sürdü. Tekrar deneyin veya şehrinizi arayın.',
};

/** Koordinat ~1 km'ye yuvarlanır: hava tahmini için yeterli, kullanıcının tam yeri sunucuya gitmez. */
const round = (value: number) => Math.round(value * 100) / 100;

function currentPosition(): Promise<{ latitude: number; longitude: number }> {
  return new Promise((resolve, reject) => {
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => resolve({ latitude: round(coords.latitude), longitude: round(coords.longitude) }),
      (error) => reject(new Error(messages[error.code] ?? messages[2])),
      { enableHighAccuracy: false, timeout: 10_000, maximumAge: 10 * 60_000 },
    );
  });
}

/**
 * Tarayıcıdan konumu alır ve en yakın ili bulur. Yakında il yoksa (ör. yurt dışı) konum "Konumum" adıyla kullanılır;
 * hava tahmini yine bulunulan yer için alınır.
 */
export async function locateCity(): Promise<City> {
  const { latitude, longitude } = await currentPosition();
  try {
    return await api.nearestCity(latitude, longitude);
  } catch (e) {
    if (e instanceof ApiError && e.status === 404) return { name: 'Konumum', region: null, country: null, latitude, longitude };
    throw e;
  }
}
