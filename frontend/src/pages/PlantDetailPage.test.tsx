import { describe, expect, it } from 'vitest';
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { PlantDetailPage } from './PlantDetailPage';
import { demoUser, mockApi, monstera, renderPage, signIn } from '../test/utils';
import type { HealthStatus, PlantWithPlan } from '../types';

const plant = (speciesId: number | null, extra: { health?: HealthStatus; photoUpdatedAt?: string | null } = {}): PlantWithPlan => ({
  plant: {
    id: 5, name: 'Salondaki monstera', species: 'Monstera deliciosa', wateringIntervalDays: 7, outdoor: false,
    lastWatered: '2026-12-18', fertilizingIntervalDays: null, lastFertilized: null, speciesId,
    health: extra.health ?? 'HEALTHY', photoUpdatedAt: extra.photoUpdatedAt ?? null,
  },
  plan: { nextWatering: '2026-12-25', reason: 'Normal sulama takvimi', cause: 'NORMAL' },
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
      'GET /api/plants/5/notes': { body: [] },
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
      'GET /api/plants/5/notes': { body: [] },
    });
    renderPage(<PlantDetailPage />, { path: '/bitkiler/:id', route: '/bitkiler/5' });

    expect(await screen.findByTestId('plant-title')).toHaveTextContent('Salondaki monstera');
    expect(screen.queryByTestId('care-info')).not.toBeInTheDocument();
    expect(screen.getByTestId('history-empty')).toBeInTheDocument();
  });

  it('sağlık durumu tek seçiciden değişir; yeni not o anki durumla etiketlenir', async () => {
    signIn();
    let health: HealthStatus = 'HEALTHY';
    const notes: unknown[] = [];
    const fetchMock = mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/plants': () => ({ body: [plant(null, { health })] }),
      'GET /api/plants/5/history': { body: [] },
      'GET /api/species': { body: [] },
      'GET /api/plants/5/notes': () => ({ body: notes }),
      'PUT /api/plants/5/health': (init) => {
        health = JSON.parse(String(init?.body)).health;
        return { body: plant(null, { health }).plant };
      },
      'POST /api/plants/5/notes': (init) => {
        const request = JSON.parse(String(init?.body));
        health = request.health ?? health;
        notes.unshift({ id: 1, body: request.body, health: request.health, createdAt: '2026-12-21T11:05:00Z' });
        return { status: 201, body: notes[0] };
      },
    });
    renderPage(<PlantDetailPage />, { path: '/bitkiler/:id', route: '/bitkiler/5' });

    expect(await screen.findByTestId('notes-empty')).toBeInTheDocument();
    expect(screen.queryByTestId('note-health-hint')).not.toBeInTheDocument();
    await userEvent.click(screen.getByTestId('health-needs_attention'));
    await waitFor(() => expect(screen.getByTestId('health-needs_attention')).toHaveAttribute('aria-checked', 'true'));
    expect(screen.getAllByTestId('health-badge')[0]).toHaveTextContent('İlgi istiyor');

    // Durumu değiştirmenin tek yolu üstteki seçicidir; not formunda ikinci bir seçici yoktur.
    expect(screen.queryByTestId('note-health-sick')).not.toBeInTheDocument();
    expect(screen.getByTestId('note-health-hint')).toHaveTextContent('Not "İlgi istiyor" olarak etiketlenir');

    await userEvent.type(screen.getByTestId('note-body'), 'Yapraklarda sararma var');
    await userEvent.click(screen.getByTestId('add-note'));

    const note = await screen.findByTestId('note');
    expect(note).toHaveTextContent('Yapraklarda sararma var');
    expect(within(note).getByTestId('health-badge')).toHaveTextContent('İlgi istiyor');
    const post = fetchMock.mock.calls.find(([, init]) => init?.method === 'POST');
    expect(JSON.parse(String(post?.[1]?.body))).toEqual({ body: 'Yapraklarda sararma var', health: 'NEEDS_ATTENTION' });
    expect(screen.getByTestId('note-body')).toHaveValue('');
  });

  it('boş not gönderilmez', async () => {
    signIn();
    const fetchMock = mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/plants': { body: [plant(null)] },
      'GET /api/plants/5/history': { body: [] },
      'GET /api/species': { body: [] },
      'GET /api/plants/5/notes': { body: [] },
    });
    renderPage(<PlantDetailPage />, { path: '/bitkiler/:id', route: '/bitkiler/5' });

    await userEvent.click(await screen.findByTestId('add-note'));

    expect(screen.getByText('Not boş olamaz')).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'POST')).toBe(false);
  });

  it('fotoğrafı gösterir, yeni fotoğrafı yükler ve fotoğraf olmayan dosyayı reddeder', async () => {
    signIn();
    let photoUpdatedAt: string | null = '2026-12-20T10:00:00Z';
    const fetchMock = mockApi({
      'GET /api/auth/me': { body: demoUser },
      'GET /api/plants': () => ({ body: [plant(8, { photoUpdatedAt })] }),
      'GET /api/plants/5/history': { body: [] },
      'GET /api/species': { body: [monstera] },
      'GET /api/plants/5/notes': { body: [] },
      'GET /api/plants/5/photo': { body: new Uint8Array([0x89, 0x50, 0x4e, 0x47]) },
      'PUT /api/plants/5/photo': () => {
        photoUpdatedAt = '2026-12-21T12:00:00Z';
        return { body: plant(8, { photoUpdatedAt }).plant };
      },
    });
    renderPage(<PlantDetailPage />, { path: '/bitkiler/:id', route: '/bitkiler/5' });

    const photo = await screen.findByTestId('plant-photo');
    expect(photo).toHaveAttribute('src', 'blob:test-photo');
    expect(photo).toHaveAttribute('alt', 'Salondaki monstera fotoğrafı');
    expect(screen.getByTestId('photo-upload')).toHaveTextContent('Fotoğrafı değiştir');

    const input = screen.getByTestId('photo-input');
    await userEvent.upload(input, new File(['%PDF'], 'belge.pdf', { type: 'application/pdf' }), { applyAccept: false });
    expect(await screen.findByText('Yalnızca JPEG, PNG veya WebP fotoğraf seçebilirsiniz')).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'PUT')).toBe(false);

    await userEvent.upload(input, new File(['jpeg'], 'yeni.jpg', { type: 'image/jpeg' }));
    expect(await screen.findByText('Fotoğraf kaydedildi')).toBeInTheDocument();
    const put = fetchMock.mock.calls.find(([, init]) => init?.method === 'PUT');
    const form = put?.[1]?.body as FormData;
    expect(form.get('file')).toBeInstanceOf(File);
    expect((form.get('file') as File).name).toBe('yeni.jpg');
    // Sürüm değişince fotoğraf yeniden indirilir
    await waitFor(() =>
      expect(fetchMock.mock.calls.filter(([url]) => String(url) === '/api/plants/5/photo').length).toBe(3));
  });
});
