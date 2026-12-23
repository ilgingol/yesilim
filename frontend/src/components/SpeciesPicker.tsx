import { useState } from 'react';
import { PawPrint, Search, X } from 'lucide-react';
import type { Species } from '../types';
import { PlantArt, categoryClass } from './PlantArt';

interface Props {
  species: Species[];
  selected: Species | null;
  onSelect: (species: Species | null) => void;
}

/** Katalogdan tür seçimi: arama kutusu ve çizimli tür kutucukları. */
export function SpeciesPicker({ species, selected, onSelect }: Props) {
  const [query, setQuery] = useState('');

  if (selected) {
    return (
      <div className={`species-selected ${categoryClass(selected.category)}`} data-testid="species-selected">
        <PlantArt category={selected.category} slug={selected.slug} size={56} />
        <div>
          <strong>{selected.commonName}</strong>
          <span className="muted small"><em>{selected.scientificName}</em></span>
          <span className="small">Her {selected.wateringIntervalDays} günde bir sulama önerilir</span>
        </div>
        <button type="button" className="icon-button" onClick={() => onSelect(null)} aria-label="Tür seçimini kaldır" data-testid="clear-species">
          <X size={18} />
        </button>
      </div>
    );
  }

  const needle = query.trim().toLocaleLowerCase('tr-TR');
  const visible = needle
    ? species.filter((s) => `${s.commonName} ${s.scientificName}`.toLocaleLowerCase('tr-TR').includes(needle))
    : species;

  return (
    <div className="species-picker">
      <label className="search">
        <Search size={18} />
        <input type="search" placeholder="Katalogda ara (ör. orkide)" value={query} onChange={(e) => setQuery(e.target.value)}
               aria-label="Katalogda tür ara" data-testid="species-search" />
      </label>
      <ul className="species-grid" data-testid="species-grid">
        {visible.map((s) => (
          <li key={s.id}>
            <button type="button" className={`species-tile ${categoryClass(s.category)}`} onClick={() => onSelect(s)}
                    data-testid={`species-${s.slug}`}>
              <PlantArt category={s.category} slug={s.slug} size={52} />
              <span>{s.commonName}</span>
              {s.toxicToPets && <PawPrint size={13} className="tile-warning" aria-label="Evcil hayvanlar için zehirli" />}
            </button>
          </li>
        ))}
        {visible.length === 0 && <li className="muted small">Katalogda yok; aşağıdaki alanları kendiniz doldurabilirsiniz.</li>}
      </ul>
    </div>
  );
}
