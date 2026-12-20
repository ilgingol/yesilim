import { CircleCheck, Lightbulb, PawPrint, Sun, SunDim, SunMedium, Sunrise, Trees } from 'lucide-react';
import type { Difficulty, LightLevel, Species } from '../types';
import { categoryLabel } from './PlantArt';

export const lightLabel: Record<LightLevel, string> = {
  LOW: 'Az ışık',
  MEDIUM: 'Orta, dolaylı ışık',
  BRIGHT: 'Bol dolaylı ışık',
  DIRECT: 'Doğrudan güneş',
};

export const lightIcon: Record<LightLevel, typeof Sun> = {
  LOW: SunDim,
  MEDIUM: Sunrise,
  BRIGHT: SunMedium,
  DIRECT: Sun,
};

export const difficultyLabel: Record<Difficulty, string> = {
  EASY: 'Kolay',
  MEDIUM: 'Orta',
  HARD: 'Zor',
};

/** Katalog türünün bakım bilgisi kartı (ışık, zorluk, evcil hayvan güvenliği, ipucu). */
export function CareInfo({ species }: { species: Species }) {
  const LightIcon = lightIcon[species.light];
  return (
    <section className="card" data-testid="care-info">
      <h2 className="card-title">Bakım bilgisi · {species.commonName}</h2>
      <ul className="care-facts">
        <li><LightIcon size={18} /> {lightLabel[species.light]}</li>
        <li><span className={`difficulty difficulty-${species.difficulty.toLowerCase()}`} /> {difficultyLabel[species.difficulty]} bakım</li>
        <li className={species.toxicToPets ? 'fact-warning' : 'fact-ok'} data-testid="pet-safety">
          <PawPrint size={18} />
          {species.toxicToPets ? 'Kedi ve köpekler için zehirli' : 'Evcil hayvanlar için güvenli'}
        </li>
        <li>
          {species.outdoorFriendly ? <Trees size={18} /> : <CircleCheck size={18} />}
          {species.outdoorFriendly ? 'Dış mekânda da yetişir' : 'İç mekân bitkisi'}
        </li>
      </ul>
      <p className="care-tip"><Lightbulb size={18} /> {species.careTip}</p>
      <p className="small muted">{categoryLabel[species.category]} · <em>{species.scientificName}</em></p>
    </section>
  );
}
