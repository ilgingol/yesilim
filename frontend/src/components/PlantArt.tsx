import type { PlantCategory } from '../types';
import { drawPlant } from './plantArt/draw';
import type { PlantLook } from './plantArt/look';
import { categoryLooks, speciesLooks } from './plantArt/looks';

const potColors: NonNullable<PlantLook['pot']>['color'][] = ['terracotta', 'sand', 'cream', 'slate', 'plum', 'charcoal', 'sage', 'mustard'];
const colors: PlantLook['color'][] = ['green', 'deep', 'lime', 'silver', 'gold'];

/** Kısa adın basit ve kararlı bir özeti; aynı ad her zaman aynı sayıyı verir. */
function hash(text: string): number {
  let h = 0;
  for (const ch of text) h = (h * 31 + ch.charCodeAt(0)) >>> 0;
  return h;
}

/**
 * Çizilecek tarif: türün kendi tarifi; yoksa (ör. bahçıvanın sonradan eklediği tür) kategorinin tarifi,
 * kısa ada göre farklı bir yaprak rengi ve saksıyla. Böylece yeni türler de birbirinden ayırt edilir.
 */
export function lookFor(category: PlantCategory | null, slug?: string | null): PlantLook {
  if (slug && speciesLooks[slug]) return speciesLooks[slug];
  const base = categoryLooks[category ?? 'DEFAULT'];
  if (!slug) return base;
  const h = hash(slug);
  return { ...base, color: colors[h % colors.length], pot: { ...base.pot, color: potColors[(h >>> 3) % potColors.length] } };
}

/**
 * Bitki çizimi (SVG, dış görsel yok; CSP ile uyumlu). Her türün kendine özgü bir çizimi vardır; hepsi aynı tuvali,
 * saksı ölçüsünü ve paleti paylaşır. Ayrıntılar: plantArt/draw.tsx ve plantArt/looks.ts.
 */
export function PlantArt({ category, slug, size = 96 }: { category: PlantCategory | null; slug?: string | null; size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 120 120" aria-hidden="true" className="plant-art">
      {drawPlant(lookFor(category, slug))}
    </svg>
  );
}

/** Kategoriye göre kart arka planı (CSS değişkeniyle; karanlık modda otomatik koyulaşır). */
export const categoryClass = (category: PlantCategory | null) => `tint-${(category ?? 'DEFAULT').toLowerCase()}`;

export const categoryLabel: Record<PlantCategory, string> = {
  HERB: 'Aromatik bitki',
  VEGETABLE: 'Sebze / meyve',
  SUCCULENT: 'Sukulent',
  CACTUS: 'Kaktüs',
  FOLIAGE: 'Yeşil yapraklı',
  FLOWERING: 'Çiçekli',
  FERN: 'Eğrelti',
  HANGING: 'Sarkan',
  TREE: 'Ağaç / palmiye',
};
