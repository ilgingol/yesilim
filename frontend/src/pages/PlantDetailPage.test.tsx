import { describe, expect, it } from 'vitest';
import { screen } from '@testing-library/react';
import { PlantDetailPage } from './PlantDetailPage';
import { demoUser, mockApi, monstera, renderPage, signIn } from '../test/utils';
import type { PlantWithPlan } from '../types';

const plant = (speciesId: number | null): PlantWithPlan => ({
  plant: {
    id: 5, name: 'Salondaki monstera', species: 'Monstera deliciosa', wateringIntervalDays: 7, outdoor: false,
    lastWatered: '2026-12-18', fertilizingIntervalDays: null, lastFertilized: null, speciesId,
  },
  plan: { nextWatering: '2026-12-25', reason: 'Normal sulama takvimi' },
  fertilizing: null,
});

describe('PlantDetailPage', () => {
  it('katalog türünün bakım bilgisini ve evcil hayvan uyarısını gösterir', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/plants': { body: [plant(8)] },
      'GET /api/plants/5/history': { body: [{ id: 1, type: 'WATERED', date: '2026-12-18' }] },
      'GET /api/species': { body: [monstera] },
    });
    renderPage(<PlantDetailPage />, { path: '/bitkiler/:id', route: '/bitkiler/5' });

    expect(await screen.findByTestId('care-info')).toHaveTextContent('Yapraklarını nemli bezle silin.');
    expect(screen.getByTestId('pet-safety')).toHaveTextContent('Kedi ve köpekler için zehirli');
    expect(screen.getByTestId('history')).toHaveTextContent('Sulandı');
  });

  it('katalogda olmayan bitkide bakım bilgisi kartı yoktur', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/plants': { body: [plant(null)] },
      'GET /api/plants/5/history': { body: [] },
      'GET /api/species': { body: [monstera] },
    });
    renderPage(<PlantDetailPage />, { path: '/bitkiler/:id', route: '/bitkiler/5' });

    expect(await screen.findByTestId('plant-title')).toHaveTextContent('Salondaki monstera');
    expect(screen.queryByTestId('care-info')).not.toBeInTheDocument();
    expect(screen.getByTestId('history-empty')).toBeInTheDocument();
  });
});
