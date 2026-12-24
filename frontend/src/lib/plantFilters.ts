import { daysFrom } from './format';
import type { HealthStatus, PlantWithPlan } from '../types';

export type PlantFilter = 'all' | 'due' | 'attention' | 'indoor' | 'outdoor';
export type PlantSort = 'need' | 'name' | 'watering';

export const filterLabel: Record<PlantFilter, string> = {
  all: 'Hepsi',
  due: 'Bugün sulanacak',
  attention: 'İlgi isteyen',
  indoor: 'İç mekân',
  outdoor: 'Dış mekân',
};

export const sortLabel: Record<PlantSort, string> = {
  need: 'Önce ilgi isteyen',
  watering: 'Sulaması en yakın',
  name: 'Ada göre (A–Z)',
};

export function matchesFilter({ plant, plan }: PlantWithPlan, filter: PlantFilter, today: string): boolean {
  switch (filter) {
    case 'due': return plan.nextWatering <= today;
    case 'attention': return plant.health !== 'HEALTHY';
    case 'indoor': return !plant.outdoor;
    case 'outdoor': return plant.outdoor;
    default: return true;
  }
}

const healthOrder: Record<HealthStatus, number> = { SICK: 0, NEEDS_ATTENTION: 1, HEALTHY: 2 };

/** Listeyi değiştirmeden sıralar. "need": önce hasta ve ilgi isteyenler, sonra sulama günü en yakın olanlar. */
export function sortPlants(items: PlantWithPlan[], sort: PlantSort, today: string): PlantWithPlan[] {
  const due = (item: PlantWithPlan) => Math.max(0, daysFrom(today, item.plan.nextWatering));
  const byName = (a: PlantWithPlan, b: PlantWithPlan) => a.plant.name.localeCompare(b.plant.name, 'tr-TR');
  return [...items].sort((a, b) =>
    (sort === 'need' ? healthOrder[a.plant.health] - healthOrder[b.plant.health] : 0)
    || (sort === 'name' ? 0 : due(a) - due(b))
    || byName(a, b));
}
