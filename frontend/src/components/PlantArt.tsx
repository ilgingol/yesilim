import type { ReactNode } from 'react';
import type { PlantCategory } from '../types';

/**
 * Kategori başına el çizimi bitki illüstrasyonları (SVG, dış görsel yok; CSP ile uyumlu).
 * Hepsi aynı saksıyı ve 120×120 tuvali kullanır, böylece kartlarda tutarlı görünür.
 */

const LEAF = '#4f9a5b';
const LEAF_DARK = '#2f6b3a';
const LEAF_LIGHT = '#8cc78a';

function Pot({ color = '#c8714b' }: { color?: string }) {
  return (
    <g>
      <path d="M38 82h44l-5 28a4 4 0 0 1-4 3H47a4 4 0 0 1-4-3z" fill={color} />
      <rect x="34" y="76" width="52" height="10" rx="3" fill={color} />
      <rect x="34" y="76" width="52" height="4" rx="2" fill="#fff" opacity="0.18" />
    </g>
  );
}

const drawings: Record<PlantCategory | 'DEFAULT', ReactNode> = {
  HERB: (
    <>
      <path d="M60 78V40M60 60l-14-10M60 52l14-10M60 68l12-6" stroke={LEAF_DARK} strokeWidth="3" strokeLinecap="round" />
      {[[46, 48, -30], [74, 40, 30], [60, 36, 0], [72, 60, 25], [44, 62, -25], [52, 30, -15], [68, 28, 15]].map(([x, y, r], i) => (
        <ellipse key={i} cx={x} cy={y} rx="9" ry="6" fill={i % 2 ? LEAF : LEAF_LIGHT} transform={`rotate(${r} ${x} ${y})`} />
      ))}
    </>
  ),
  VEGETABLE: (
    <>
      <path d="M60 78V28M60 50l-16-8M60 40l14-10" stroke={LEAF_DARK} strokeWidth="3" strokeLinecap="round" />
      <ellipse cx="42" cy="40" rx="10" ry="6" fill={LEAF} transform="rotate(-25 42 40)" />
      <ellipse cx="76" cy="28" rx="10" ry="6" fill={LEAF_LIGHT} transform="rotate(25 76 28)" />
      <circle cx="47" cy="60" r="9" fill="#e5533d" />
      <circle cx="72" cy="54" r="8" fill="#e8673f" />
      <circle cx="62" cy="68" r="7" fill="#d9472f" />
      <path d="M45 52l2 3 3-2M70 47l2 3 3-2" stroke={LEAF_DARK} strokeWidth="2" strokeLinecap="round" fill="none" />
    </>
  ),
  SUCCULENT: (
    <>
      {[-60, -30, 0, 30, 60].map((r) => (
        <path key={r} d="M60 76c-6-12-6-30 0-42 6 12 6 30 0 42z" fill={r % 60 ? LEAF_LIGHT : LEAF} transform={`rotate(${r} 60 76)`} />
      ))}
      <path d="M60 76c-4-8-4-20 0-28 4 8 4 20 0 28z" fill={LEAF_DARK} />
    </>
  ),
  CACTUS: (
    <>
      <rect x="50" y="30" width="20" height="50" rx="10" fill={LEAF} />
      <path d="M50 58h-8a6 6 0 0 1-6-6V42" stroke={LEAF} strokeWidth="9" strokeLinecap="round" fill="none" />
      <path d="M70 50h8a6 6 0 0 0 6-6v-8" stroke={LEAF_LIGHT} strokeWidth="9" strokeLinecap="round" fill="none" />
      <path d="M60 34v42" stroke={LEAF_DARK} strokeWidth="2" opacity="0.5" />
      <circle cx="60" cy="27" r="5" fill="#f28ab2" />
    </>
  ),
  FOLIAGE: (
    <>
      <path d="M60 78V50M60 62L42 46M60 58l20-16" stroke={LEAF_DARK} strokeWidth="3" strokeLinecap="round" />
      <path d="M40 46c-14-4-18-20-8-26 10 2 16 14 8 26z" fill={LEAF} />
      <path d="M80 42c14-6 16-22 6-27-10 2-15 15-6 27z" fill={LEAF_LIGHT} />
      <path d="M60 50c-10-8-10-26 0-32 10 6 10 24 0 32z" fill={LEAF_DARK} />
      <path d="M34 30l6 4M38 24l4 6M84 22l-4 6M90 28l-6 4" stroke="#fff" strokeWidth="2" opacity="0.5" strokeLinecap="round" />
    </>
  ),
  FLOWERING: (
    <>
      <path d="M60 78V42M60 64l-14-8M60 58l14-8" stroke={LEAF_DARK} strokeWidth="3" strokeLinecap="round" />
      <ellipse cx="46" cy="56" rx="9" ry="5" fill={LEAF} transform="rotate(-25 46 56)" />
      <ellipse cx="74" cy="50" rx="9" ry="5" fill={LEAF_LIGHT} transform="rotate(25 74 50)" />
      {[0, 72, 144, 216, 288].map((r) => (
        <ellipse key={r} cx="60" cy="27" rx="7" ry="11" fill="#f28ab2" transform={`rotate(${r} 60 36)`} />
      ))}
      <circle cx="60" cy="36" r="6" fill="#f7c948" />
    </>
  ),
  FERN: (
    <>
      {[-50, -25, 0, 25, 50].map((r) => (
        <g key={r} transform={`rotate(${r} 60 78)`}>
          <path d="M60 78V30" stroke={LEAF_DARK} strokeWidth="2" />
          {[36, 44, 52, 60, 68].map((y) => (
            <g key={y}>
              <ellipse cx="55" cy={y} rx="5" ry="2.5" fill={LEAF} />
              <ellipse cx="65" cy={y} rx="5" ry="2.5" fill={LEAF_LIGHT} />
            </g>
          ))}
        </g>
      ))}
    </>
  ),
  HANGING: (
    <>
      <path d="M44 80c-8 6-10 18-6 30M76 80c8 6 12 16 8 28M60 78c0 10-2 20 2 32" stroke={LEAF_DARK} strokeWidth="2.5" fill="none" />
      {[[40, 92], [38, 104], [84, 90], [86, 102], [61, 96], [62, 108], [50, 72], [70, 72], [60, 66]].map(([x, y], i) => (
        <path key={i} d={`M${x} ${y}c-6-2-8-8-4-12 5 1 7 7 4 12z`} fill={i % 2 ? LEAF : LEAF_LIGHT} />
      ))}
    </>
  ),
  TREE: (
    <>
      <path d="M60 78V44" stroke="#8a5a3b" strokeWidth="5" strokeLinecap="round" />
      <circle cx="60" cy="34" r="20" fill={LEAF} />
      <circle cx="46" cy="40" r="12" fill={LEAF_LIGHT} />
      <circle cx="74" cy="40" r="12" fill={LEAF_DARK} />
      <circle cx="54" cy="26" r="3" fill="#f7c948" />
      <circle cx="70" cy="32" r="3" fill="#f7c948" />
      <circle cx="58" cy="44" r="3" fill="#f7c948" />
    </>
  ),
  DEFAULT: (
    <>
      <path d="M60 78V44" stroke={LEAF_DARK} strokeWidth="3" strokeLinecap="round" />
      <path d="M60 52c0-14 10-22 24-22 0 14-10 22-24 22z" fill={LEAF_LIGHT} />
      <path d="M60 60c0-12-8-19-20-19 0 12 8 19 20 19z" fill={LEAF} />
    </>
  ),
};

const potColors: Partial<Record<PlantCategory, string>> = {
  SUCCULENT: '#d9a066',
  CACTUS: '#d9a066',
  FLOWERING: '#b86b8f',
  FERN: '#6c8ea4',
  HANGING: '#8a7c6c',
  TREE: '#a5643f',
};

export function PlantArt({ category, size = 96 }: { category: PlantCategory | null; size?: number }) {
  const key = category ?? 'DEFAULT';
  return (
    <svg width={size} height={size} viewBox="0 0 120 120" aria-hidden="true" className="plant-art">
      {drawings[key]}
      <Pot color={category ? potColors[category] : undefined} />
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
