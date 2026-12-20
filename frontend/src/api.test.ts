import { describe, expect, it, vi } from 'vitest';
import { api, ApiError, setUnauthorizedHandler, tokenStore } from './api';
import { mockApi, signIn } from './test/utils';

describe('tokenStore', () => {
  it('süresi dolmuş token kullanılmaz ve silinir', () => {
    localStorage.setItem('yesilim.token', JSON.stringify({ value: 'eski', expiresAt: '2000-01-01T00:00:00Z' }));
    expect(tokenStore.get()).toBeNull();
    expect(localStorage.getItem('yesilim.token')).toBeNull();
  });

  it('bozuk kayıt sessizce temizlenir', () => {
    localStorage.setItem('yesilim.token', 'json-degil');
    expect(tokenStore.get()).toBeNull();
  });
});

describe('api', () => {
  it('istekler Bearer token ile gönderilir', async () => {
    signIn();
    const fetchMock = mockApi({ 'GET /api/plants': { body: [] } });

    await api.plants();

    const headers = fetchMock.mock.calls[0][1]?.headers as Record<string, string>;
    expect(headers.Authorization).toBe('Bearer test-token');
  });

  it('RFC 7807 hata yanıtı mesajı ve alan hatalarıyla ApiError olur', async () => {
    signIn();
    mockApi({
      'POST /api/plants': {
        status: 400,
        body: { title: 'Geçersiz istek', detail: 'Girilen bilgiler geçersiz', errors: { name: 'Bitki adı boş olamaz' } },
      },
    });

    const error = await api.createPlant({
      name: '', species: null, wateringIntervalDays: 3, outdoor: false,
      lastWatered: '2026-12-21', fertilizingIntervalDays: null, lastFertilized: null, speciesId: null,
    }).catch((e) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(400);
    expect(error.message).toBe('Girilen bilgiler geçersiz');
    expect(error.fieldErrors).toEqual({ name: 'Bitki adı boş olamaz' });
  });

  it('401 yanıtında oturum kapatılır', async () => {
    signIn();
    const onUnauthorized = vi.fn();
    setUnauthorizedHandler(onUnauthorized);
    mockApi({ 'GET /api/today': { status: 401 } });

    await expect(api.today()).rejects.toBeInstanceOf(ApiError);
    expect(tokenStore.get()).toBeNull();
    expect(onUnauthorized).toHaveBeenCalledOnce();
  });

  it('sunucuya ulaşılamazsa anlaşılır bir mesaj verir', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')));

    await expect(api.today()).rejects.toThrow('Sunucuya ulaşılamıyor');
  });

  it('şehir araması sorguyu URL için kodlar', async () => {
    signIn();
    const fetchMock = mockApi({ 'GET /api/cities?query=%C4%B0zmir%20Kar%C5%9F%C4%B1yaka': { body: [] } });

    await api.searchCities('İzmir Karşıyaka');

    expect(fetchMock).toHaveBeenCalledOnce();
  });
});
