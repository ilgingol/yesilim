import type { PlantCategory } from '../types';
import { PlantArt } from './PlantArt';

/** Ahşap rafta yan yana bitki çizimleri; yalnızca süs olduğu için ekran okuyucudan gizlenir. */
export function PlantShelf({ plants, size = 96 }: { plants: { category: PlantCategory | null; slug?: string | null }[]; size?: number }) {
  if (plants.length === 0) return null;
  return (
    <div className="shelf" aria-hidden="true">
      <div className="shelf-plants">
        {plants.map(({ category, slug }, i) => <PlantArt key={i} category={category} slug={slug} size={size} />)}
      </div>
      <div className="shelf-board" />
    </div>
  );
}
