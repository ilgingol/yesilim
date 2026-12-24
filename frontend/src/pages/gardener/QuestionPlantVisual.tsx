import { useCallback } from 'react';
import { api } from '../../api';
import { PlantArt } from '../../components/PlantArt';
import { usePhoto } from '../../lib/photo';
import type { PlantCategory } from '../../types';

/** Hakkında soru sorulan bitkinin fotoğrafı. Bahçıvan başkasının bitkisine soru üzerinden erişir, bitki adresinden değil. */
export function QuestionPlantVisual({ questionId, plantName, photoVersion, category, slug, size }: {
  questionId: number; plantName: string; photoVersion: string | null; category: PlantCategory | null; slug?: string | null; size: number;
}) {
  const load = useCallback(() => api.questionPhoto(questionId), [questionId]);
  const url = usePhoto(load, photoVersion);
  if (url) return <img src={url} alt={`${plantName} fotoğrafı`} className="plant-photo" data-testid="plant-photo" />;
  return <PlantArt category={category} slug={slug} size={size} />;
}
