import { describe, expect, it } from 'vitest';
import { render } from '@testing-library/react';
import { PlantArt, lookFor } from '../PlantArt';
import { speciesLooks } from './looks';

/** Katalog verisinin tek kaynağı veritabanı migration'larıdır; kısa adlar oradan okunur. */
const migrations = import.meta.glob('../../../../backend/src/main/resources/db/migration/*.sql', {
  query: '?raw', import: 'default', eager: true,
}) as Record<string, string>;

function catalogSlugs(): string[] {
  const rows = Object.values(migrations).join('\n').matchAll(/^\(\s*\d+,\s*'([a-z0-9-]+)',/gm);
  return [...rows].map((m) => m[1]);
}

/** Anahtar sırasından bağımsız metin; iç içe nesneler (çiçek, meyve) de dahil. */
function canonical(value: unknown): string {
  if (value === null || typeof value !== 'object') return JSON.stringify(value);
  const entries = Object.entries(value as Record<string, unknown>).sort(([a], [b]) => a.localeCompare(b));
  return `{${entries.map(([k, v]) => `${k}:${canonical(v)}`).join(',')}}`;
}

/** Saksı hariç tarif: iki tür yalnızca saksı rengiyle ayrılıyorsa bu benzersiz sayılmaz. */
const signature = (slug: string) => {
  const { pot: _pot, ...rest } = speciesLooks[slug];
  return canonical(rest);
};

describe('bitki çizim tarifleri', () => {
  it('katalogdaki her türün kendi çizim tarifi vardır ve fazladan tarif yoktur', () => {
    const slugs = catalogSlugs();
    expect(slugs.length).toBe(119);
    expect(Object.keys(speciesLooks).sort()).toEqual([...slugs].sort());
  });

  it('her tarif benzersizdir; saksıyı saymadan bile iki tür aynı çizilmez', () => {
    const seen = new Map<string, string>();
    for (const slug of Object.keys(speciesLooks)) {
      const sig = signature(slug);
      expect(seen.get(sig), `${slug} ile ${seen.get(sig)} aynı çiziliyor`).toBeUndefined();
      seen.set(sig, slug);
    }
  });

  it('her tür hatasız çizilir ve çizim bir SVG olarak ekran okuyucudan gizlenir', () => {
    for (const [slug, look] of Object.entries(speciesLooks)) {
      const { container, unmount } = render(<PlantArt category={null} slug={slug} size={48} />);
      const svg = container.querySelector('svg')!;
      expect(svg, slug).toHaveAttribute('aria-hidden', 'true');
      expect(svg.querySelectorAll('path, ellipse, circle, rect').length, `${slug} (${look.form})`).toBeGreaterThan(5);
      unmount();
    }
  });

  it('tarifi olmayan yeni türler kategorinin çizimini kısa adına göre farklı renkle alır', () => {
    const a = lookFor('FLOWERING', 'kamelya');
    const b = lookFor('FLOWERING', 'manolya');
    expect(a.form).toBe('stems');
    expect(lookFor('FLOWERING', 'kamelya')).toEqual(a);
    expect([a.color, a.pot?.color]).not.toEqual([b.color, b.pot?.color]);
    expect(lookFor('CACTUS', null)).toEqual(lookFor('CACTUS'));
  });
});
