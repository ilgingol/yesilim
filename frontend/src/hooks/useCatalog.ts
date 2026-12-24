import { useEffect, useState } from 'react';
import { api } from '../api';
import type { Species } from '../types';

/** Bitki kataloğu; kimliğe göre hızlı erişim için bir harita da döner. Yüklenemezse boş kalır (sayfa çalışmaya devam eder). */
export function useCatalog() {
  const [species, setSpecies] = useState<Species[]>([]);

  useEffect(() => {
    let active = true;
    api.species().then((list) => active && setSpecies(list)).catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  const byId = new Map(species.map((s) => [s.id, s]));
  return { species, byId };
}
