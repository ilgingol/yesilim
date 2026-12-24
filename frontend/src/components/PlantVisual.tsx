import type { PlantCategory } from '../types';
import { usePlantPhoto } from '../lib/photo';
import { PlantArt } from './PlantArt';

/** Bitkinin fotoğrafı; fotoğraf yoksa (veya yüklenemezse) türüne göre çizimi. */
export function PlantVisual({ plantId, plantName, photoVersion, category, slug, size }: {
  plantId: number;
  plantName: string;
  photoVersion: string | null;
  category: PlantCategory | null;
  /** Katalog türünün kısa adı; türün kendine özgü çizimini seçer. */
  slug?: string | null;
  size: number;
}) {
  const url = usePlantPhoto(plantId, photoVersion);
  if (url) {
    return <img src={url} alt={`${plantName} fotoğrafı`} className="plant-photo" data-testid="plant-photo" />;
  }
  return <PlantArt category={category} slug={slug} size={size} />;
}
