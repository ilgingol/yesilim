import '@testing-library/jest-dom/vitest';
import { afterEach } from 'vitest';
import { cleanup } from '@testing-library/react';
import { clearCaches } from '../api';

afterEach(() => {
  cleanup();
  localStorage.clear();
  clearCaches();
  delete document.documentElement.dataset.theme;
});
