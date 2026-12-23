import '@testing-library/jest-dom/vitest';
import { afterEach, vi } from 'vitest';
import { cleanup } from '@testing-library/react';
import { clearCaches } from '../api';

// jsdom'da blob adresleri yok; fotoğraf gösterimi için sahte adres üretilir.
URL.createObjectURL = vi.fn(() => 'blob:test-photo');
URL.revokeObjectURL = vi.fn();

afterEach(() => {
  cleanup();
  localStorage.clear();
  clearCaches();
  delete document.documentElement.dataset.theme;
  vi.restoreAllMocks();
});
