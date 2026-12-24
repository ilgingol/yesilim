import { useCallback, useEffect, useState } from 'react';
import { api } from '../api';

/** Sunucunun kabul ettiği en büyük fotoğraf (2 MB). */
export const MAX_PHOTO_BYTES = 2 * 1024 * 1024;
export const ACCEPTED_PHOTO_TYPES = ['image/jpeg', 'image/png', 'image/webp'];

export class PhotoError extends Error {}

type Resize = (file: File) => Promise<Blob>;

/**
 * Yüklenecek fotoğrafı hazırlar. Telefon fotoğrafları çoğu zaman 2 MB'tan büyüktür; bu durumda fotoğraf tarayıcıda
 * uzun kenarı 1600 piksel olacak şekilde küçültülüp JPEG'e çevrilir. Sunucu biçimi ve boyutu ayrıca denetler.
 */
export async function preparePhoto(file: File, resize: Resize = downscale): Promise<{ blob: Blob; filename: string }> {
  if (!ACCEPTED_PHOTO_TYPES.includes(file.type)) {
    throw new PhotoError('Yalnızca JPEG, PNG veya WebP fotoğraf seçebilirsiniz');
  }
  if (file.size <= MAX_PHOTO_BYTES) {
    return { blob: file, filename: file.name };
  }
  const smaller = await resize(file).catch(() => null);
  if (!smaller || smaller.size > MAX_PHOTO_BYTES) {
    throw new PhotoError('Fotoğraf 2 MB\'tan büyük ve küçültülemedi; daha küçük bir fotoğraf seçin');
  }
  return { blob: smaller, filename: 'foto.jpg' };
}

async function downscale(file: File, maxSide = 1600, quality = 0.85): Promise<Blob> {
  const bitmap = await createImageBitmap(file);
  const scale = Math.min(1, maxSide / Math.max(bitmap.width, bitmap.height));
  const canvas = document.createElement('canvas');
  canvas.width = Math.round(bitmap.width * scale);
  canvas.height = Math.round(bitmap.height * scale);
  const context = canvas.getContext('2d');
  if (!context) throw new Error('Tuval kullanılamıyor');
  context.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
  bitmap.close();
  return new Promise((resolve, reject) =>
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('Fotoğraf küçültülemedi'))), 'image/jpeg', quality));
}

/**
 * Fotoğrafı gösterilebilir bir adrese çevirir. Fotoğraf yetkili istek gerektirdiğinden indirilip
 * geçici bir "blob:" adresiyle gösterilir; bileşen kaldırılınca adres serbest bırakılır.
 * Sürüm (yüklenme zamanı) değişince yeniden indirilir; fotoğraf yoksa boş döner.
 */
export function usePhoto(load: () => Promise<Blob>, version: string | null): string | null {
  const [url, setUrl] = useState<string | null>(null);

  useEffect(() => {
    if (!version) {
      setUrl(null);
      return;
    }
    let active = true;
    let objectUrl: string | null = null;
    load()
      .then((blob) => {
        if (!active) return;
        objectUrl = URL.createObjectURL(blob);
        setUrl(objectUrl);
      })
      .catch(() => {
        if (active) setUrl(null);
      });
    return () => {
      active = false;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [load, version]);

  return url;
}

/** Kullanıcının kendi bitkisinin fotoğrafı. */
export function usePlantPhoto(plantId: number, version: string | null): string | null {
  return usePhoto(useCallback(() => api.photo(plantId), [plantId]), version);
}
