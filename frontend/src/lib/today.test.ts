import { describe, expect, it } from 'vitest';
import { joinNames, todayHeadline } from './today';
import type { AlertSeverity, CareTask, PlantAttention, WeatherAlert } from '../types';

const alert = (severity: AlertSeverity, title = 'Don uyarısı'): WeatherAlert =>
  ({ type: 'FROST', severity, date: '2026-12-21', title, message: '', plantNames: ['Domates'] });
const task: CareTask = { plantId: 1, plantName: 'Aloe', type: 'WATERED', dueDate: '2026-12-21', reason: '', overdue: false };
const sick: PlantAttention = { plantId: 2, plantName: 'Fesleğen', health: 'SICK' };
const input = { alerts: [], tasks: [], needsAttention: [], plantCount: 3 };

describe('todayHeadline', () => {
  it('yalnızca hiçbir sorun yoksa "her şey yolunda" der', () => {
    expect(todayHeadline(input)).toBe('Bugün için her şey yolunda.');
    for (const problem of [{ alerts: [alert('DANGER')] }, { alerts: [alert('WARNING')] }, { tasks: [task] }, { needsAttention: [sick] }]) {
      expect(todayHeadline({ ...input, ...problem })).not.toContain('yolunda');
    }
  });

  it('önce tehlikeli havayı, sonra bakım işini söyler', () => {
    expect(todayHeadline({ ...input, alerts: [alert('DANGER')], tasks: [task], needsAttention: [sick] }))
      .toBe('Don uyarısı: Domates risk altında. Bugün 1 bakım işi var.');
  });

  it('iş yoksa ilgi bekleyen bitkiyi söyler', () => {
    expect(todayHeadline({ ...input, needsAttention: [sick] })).toBe('Fesleğen ilgi bekliyor.');
  });

  it('bitkisi olmayana bitki eklemeyi önerir', () => {
    expect(todayHeadline({ ...input, plantCount: 0 })).toContain('bitki ekleyin');
  });
});

it('joinNames uzun listeyi kısaltır', () => {
  expect(joinNames(['A', 'B'])).toBe('A ve B');
  expect(joinNames(['A', 'B', 'C'])).toBe('A ve 2 bitki daha');
});
