import type { PlantCategory } from '../types';
import { PlantArt } from './PlantArt';

/** Ahşap rafta yan yana bitki çizimleri; yalnızca süs olduğu için ekran okuyucudan gizlenir. */
export function PlantShelf({ categories, size = 96 }: { categories: (PlantCategory | null)[]; size?: number }) {
  if (categories.length === 0) return null;
  return (
    <div className="shelf" aria-hidden="true">
      <div className="shelf-plants">
        {categories.map((category, i) => <PlantArt key={i} category={category} size={size} />)}
      </div>
      <div className="shelf-board" />
    </div>
  );
}
