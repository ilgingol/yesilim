import { describe, expect, it } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { PlantFormPage, toPlantInput } from './PlantFormPage';
import { demoUser, feslegen, mockApi, monstera, renderPage, signIn } from '../test/utils';

const baseForm = {
  speciesId: null,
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
      speciesId: null,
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

  it('katalogdan tür seçilince bakım değerleri doldurulur ve tür gönderilir', async () => {
    signIn();
    mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/species': { body: [monstera, feslegen] },
      'POST /api/plants': (init) => {
        const body = JSON.parse(String(init?.body));
        expect(body).toMatchObject({
          name: 'Fesleğen', species: 'Ocimum basilicum', speciesId: 1, wateringIntervalDays: 2, fertilizingIntervalDays: 21,
        });
        return { status: 201, body: { id: 3, ...body } };
      },
    });
    renderPage(<PlantFormPage />, { path: '/bitkiler/yeni', route: '/bitkiler/yeni' });

    await userEvent.type(await screen.findByTestId('species-search'), 'fes');
    expect(screen.queryByTestId('species-monstera')).not.toBeInTheDocument();
    await userEvent.click(screen.getByTestId('species-feslegen'));

    expect(screen.getByTestId('species-selected')).toHaveTextContent('Fesleğen');
    expect(screen.getByLabelText('Bitki adı')).toHaveValue('Fesleğen');
    expect(screen.getByLabelText('Sulama aralığı (gün)')).toHaveValue(2);
    expect(screen.getByLabelText('Gübreleme aralığı (gün)')).toHaveValue(21);

    await userEvent.click(screen.getByTestId('save-plant'));
    expect(await screen.findByTestId('navigated')).toBeInTheDocument();
  });

  it('kullanıcının yazdığı ad tür seçilince değişmez', async () => {
    signIn();
    mockApi({ 'GET /api/auth/me': { body: demoUser }, 'GET /api/species': { body: [feslegen] } });
    renderPage(<PlantFormPage />, { path: '/bitkiler/yeni', route: '/bitkiler/yeni' });

    await userEvent.type(screen.getByLabelText('Bitki adı'), 'Mutfaktaki');
    await userEvent.click(await screen.findByTestId('species-feslegen'));

    expect(screen.getByLabelText('Bitki adı')).toHaveValue('Mutfaktaki');
  });
});
