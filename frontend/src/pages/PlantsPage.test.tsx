import { beforeEach, describe, expect, it } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { PlantsPage } from './PlantsPage';
import { addDays, todayIso } from '../lib/format';
import { demoUser, mockApi, renderPage, signIn } from '../test/utils';
import type { Plant, PlantWithPlan } from '../types';

const planted = (overrides: Partial<Plant>, inDays: number): PlantWithPlan => ({
  plant: {
    id: 1, name: 'Aloe', species: null, wateringIntervalDays: 7, outdoor: false, lastWatered: addDays(todayIso(), -2),
    fertilizingIntervalDays: null, lastFertilized: null, speciesId: null, health: 'HEALTHY', photoUpdatedAt: null, ...overrides,
  },
  plan: { nextWatering: addDays(todayIso(), inDays), reason: 'Normal sulama takvimi', cause: 'NORMAL' },
  fertilizing: null,
});

const names = () => screen.getAllByTestId('plant-card').map((card) => card.querySelector('.plant-name')?.textContent);

describe('PlantsPage', () => {
  beforeEach(() => {
    localStorage.clear();
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/species': { body: [] },
      'GET /api/plants': {
        body: [
          planted({ id: 1, name: 'Aloe' }, 5),
          planted({ id: 2, name: 'Domates', outdoor: true }, 0),
          planted({ id: 3, name: 'Çilek', health: 'SICK', outdoor: true }, 9),
        ],
      },
    });
  });

  it('varsayılan olarak önce ilgi isteyeni gösterir; sıralama değiştirilebilir', async () => {
    renderPage(<PlantsPage />);
    await screen.findByTestId('plant-list');
    expect(names()).toEqual(['Çilek', 'Domates', 'Aloe']);

    await userEvent.selectOptions(screen.getByTestId('plant-sort'), 'name');
    expect(names()).toEqual(['Aloe', 'Çilek', 'Domates']);
  });

  it('filtreler sayılarıyla görünür ve aramayla birlikte çalışır', async () => {
    renderPage(<PlantsPage />);
    expect(await screen.findByTestId('filter-outdoor')).toHaveTextContent('Dış mekân 2');

    await userEvent.click(screen.getByTestId('filter-due'));
    expect(names()).toEqual(['Domates']);

    await userEvent.click(screen.getByTestId('filter-outdoor'));
    await userEvent.type(screen.getByTestId('plant-search'), 'çil');
    expect(names()).toEqual(['Çilek']);

    await userEvent.click(screen.getByTestId('filter-indoor'));
    expect(screen.getByTestId('no-match')).toBeInTheDocument();
  });

  it('liste görünümü seçimi hatırlanır', async () => {
    const { unmount } = renderPage(<PlantsPage />);
    await userEvent.click(await screen.findByTestId('view-list'));
    expect(screen.getByTestId('plant-list')).toHaveClass('plant-rows');
    unmount();

    renderPage(<PlantsPage />);
    expect(await screen.findByTestId('plant-list')).toHaveClass('plant-rows');
  });
});
