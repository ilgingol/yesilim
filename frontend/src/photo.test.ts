import { describe, expect, it, vi } from 'vitest';
import { MAX_PHOTO_BYTES, PhotoError, preparePhoto } from './photo';

const file = (size: number, type: string, name = 'foto') => new File([new Uint8Array(size)], name, { type });

describe('preparePhoto', () => {
  it('2 MB altındaki fotoğrafı olduğu gibi gönderir', async () => {
    const small = file(1000, 'image/png', 'bitki.png');
    const resize = vi.fn();

    await expect(preparePhoto(small, resize)).resolves.toEqual({ blob: small, filename: 'bitki.png' });
    expect(resize).not.toHaveBeenCalled();
  });

  it('büyük fotoğrafı küçültür ve JPEG adıyla gönderir', async () => {
    const shrunk = new Blob([new Uint8Array(500_000)], { type: 'image/jpeg' });

    const result = await preparePhoto(file(MAX_PHOTO_BYTES + 1, 'image/jpeg'), async () => shrunk);

    expect(result).toEqual({ blob: shrunk, filename: 'foto.jpg' });
  });

  it('desteklenmeyen biçimi ve küçültülemeyen fotoğrafı reddeder', async () => {
    await expect(preparePhoto(file(10, 'image/gif'))).rejects.toThrow('Yalnızca JPEG, PNG veya WebP');
    await expect(preparePhoto(file(10, 'image/svg+xml'))).rejects.toBeInstanceOf(PhotoError);

    const stillBig = new Blob([new Uint8Array(MAX_PHOTO_BYTES + 10)]);
    await expect(preparePhoto(file(MAX_PHOTO_BYTES + 1, 'image/png'), async () => stillBig))
      .rejects.toThrow('küçültülemedi');
    await expect(preparePhoto(file(MAX_PHOTO_BYTES + 1, 'image/png'), async () => { throw new Error('tuval yok'); }))
      .rejects.toThrow('küçültülemedi');
  });
});
