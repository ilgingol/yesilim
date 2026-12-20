import { describe, expect, it } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { PlantFormPage, toPlantInput } from './PlantFormPage';
import { demoUser, mockApi, renderPage, signIn } from '../test/utils';

const baseForm = {
  name: '  Fesleğen ',
  species: '',
  wateringIntervalDays: '2',
  outdoor: true,
  lastWatered: '2026-12-20',
  trackFertilizing: false,
  fertilizingIntervalDays: '30',
  lastFertilized: '2026-12-01',
};

describe('toPlantInput', () => {
  it('boşlukları temizler, boş türü null yapar, gübreleme kapalıysa alanları göndermez', () => {
    expect(toPlantInput(baseForm)).toEqual({
      name: 'Fesleğen',
      species: null,
      wateringIntervalDays: 2,
      outdoor: true,
      lastWatered: '2026-12-20',
      fertilizingIntervalDays: null,
      lastFertilized: null,
    });
  });

  it('gübreleme açıksa aralık ve tarih gönderilir', () => {
    const input = toPlantInput({ ...baseForm, trackFertilizing: true });
    expect(input.fertilizingIntervalDays).toBe(30);
    expect(input.lastFertilized).toBe('2026-12-01');
  });
});

describe('PlantFormPage', () => {
  it('sunucunun alan hatalarını ilgili alanın altında gösterir', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'POST /api/plants': {
        status: 400,
        body: { detail: 'Girilen bilgiler geçersiz', errors: { name: 'Bitki adı boş olamaz' } },
      },
    });
    renderPage(<PlantFormPage />, { path: '/bitkiler/yeni', route: '/bitkiler/yeni' });

    await userEvent.click(screen.getByTestId('save-plant'));

    expect(await screen.findByTestId('error-name')).toHaveTextContent('Bitki adı boş olamaz');
    expect(screen.getByTestId('form-error')).toHaveTextContent('Lütfen işaretli alanları düzeltin.');
  });

  it('kaydedince bitkinin sayfasına gider', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'POST /api/plants': (init) => {
        const body = JSON.parse(String(init?.body));
        expect(body).toMatchObject({ name: 'Domates', outdoor: true, fertilizingIntervalDays: 14 });
        return { status: 201, body: { id: 9, ...body } };
      },
    });
    renderPage(<PlantFormPage />, { path: '/bitkiler/yeni', route: '/bitkiler/yeni' });

    await userEvent.type(screen.getByLabelText('Bitki adı'), 'Domates');
    await userEvent.click(screen.getByTestId('outdoor'));
    await userEvent.click(screen.getByTestId('track-fertilizing'));
    const interval = screen.getByLabelText('Gübreleme aralığı (gün)');
    await userEvent.clear(interval);
    await userEvent.type(interval, '14');
    await userEvent.click(screen.getByTestId('save-plant'));

    expect(await screen.findByTestId('navigated')).toBeInTheDocument();
  });
});
