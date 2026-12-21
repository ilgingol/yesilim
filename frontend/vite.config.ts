import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

// Geliştirme sırasında (npm run dev) API istekleri yerelde çalışan Spring Boot'a yönlendirilir.
// Üretimde arayüz derlenip Spring Boot'un içine gömülür; aynı adresten sunulduğu için yönlendirme gerekmez.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
  build: {
    outDir: 'dist',
    emptyOutDir: true,
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
    css: false,
    // Form doldurma testleri tek başına 2 sn sürer; bütün dosyalar aynı anda çalışınca yavaş makinelerde 5 sn'yi aşabiliyor.
    testTimeout: 15_000,
  },
});
