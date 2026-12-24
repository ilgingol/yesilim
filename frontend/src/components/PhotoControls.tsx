import { useRef, useState, type ChangeEvent } from 'react';
import { Camera, ImageOff } from 'lucide-react';
import { api, ApiError } from '../api';
import { ACCEPTED_PHOTO_TYPES, PhotoError, preparePhoto } from '../lib/photo';
import type { Plant } from '../types';
import { useToast } from './Toast';

/** Fotoğraf ekleme, değiştirme ve kaldırma düğmeleri. */
export function PhotoControls({ plant, onChange }: { plant: Plant; onChange: () => void }) {
  const toast = useToast();
  const input = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(false);
  const hasPhoto = plant.photoUpdatedAt !== null;

  async function upload(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file) return;
    setBusy(true);
    try {
      const { blob, filename } = await preparePhoto(file);
      await api.uploadPhoto(plant.id, blob, filename);
      toast.success('Fotoğraf kaydedildi');
      onChange();
    } catch (e) {
      if (e instanceof PhotoError) toast.error(e.message);
      else if (e instanceof ApiError) toast.error(e.fieldErrors.file ?? e.message);
      else toast.error('Fotoğraf yüklenemedi');
    } finally {
      setBusy(false);
    }
  }

  async function remove() {
    setBusy(true);
    try {
      await api.deletePhoto(plant.id);
      toast.success('Fotoğraf kaldırıldı');
      onChange();
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Fotoğraf kaldırılamadı');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="photo-controls">
      <input
        ref={input}
        type="file"
        accept={ACCEPTED_PHOTO_TYPES.join(',')}
        className="visually-hidden"
        onChange={upload}
        data-testid="photo-input"
        aria-label="Fotoğraf seç"
      />
      <button type="button" className="button button-ghost button-small" disabled={busy}
        onClick={() => input.current?.click()} data-testid="photo-upload">
        <Camera size={15} /> {busy ? 'Yükleniyor…' : hasPhoto ? 'Fotoğrafı değiştir' : 'Fotoğraf ekle'}
      </button>
      {hasPhoto && (
        <button type="button" className="button button-ghost button-small button-danger-text" disabled={busy}
          onClick={remove} data-testid="photo-remove">
          <ImageOff size={15} /> Kaldır
        </button>
      )}
    </div>
  );
}
