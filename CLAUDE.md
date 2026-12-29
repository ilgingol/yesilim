# CLAUDE.md – Yeşilim

Bu dosya projenin ana referansıdır: ne yapıldığı, kurallar ve nerede ne olduğu.

## Proje

Yeşilim: hava durumuna göre bitki sulama/bakım takibi yapan web uygulaması.
Ders projesi: "CI/CD ve Yapay Zekâ Destekli Yazılım Test Otomasyonu".
Zorunlu akış: `Code Commit → Build → Unit Test → Integration Test → E2E Test → AI Agent Test → Deploy`;
herhangi bir aşama başarısız olursa sonrakiler çalışmaz, deploy yapılmaz.

- Plan ve durum: [docs/GELISTIRME_PLANI.md](docs/GELISTIRME_PLANI.md)
- Günlük ilerleme ve kararlar: [docs/ILERLEME.md](docs/ILERLEME.md)
- Mimari: [docs/MIMARI.md](docs/MIMARI.md) · Testler: [docs/TEST_STRATEJISI.md](docs/TEST_STRATEJISI.md) · Pipeline: [docs/CI_CD.md](docs/CI_CD.md)
- AI ajanı: [docs/AI_AJAN.md](docs/AI_AJAN.md) · Araç seçimleri: [docs/ARAC_SECIMLERI.md](docs/ARAC_SECIMLERI.md)

## Teknoloji

Java 21 · Spring Boot 3.5 · Maven · PostgreSQL 17 · Flyway · Docker Compose · JUnit 5 · Mockito ·
AssertJ · Spring Security (JWT) · GitHub Actions · OpenWeatherMap (ana) + Open-Meteo (yedek) hava API'leri · React 19 + TypeScript (Vite) · Vitest · JaCoCo (kapsam kapısı %80) · Checkstyle · Testcontainers (testlerde gerçek PostgreSQL) · WireMock · Selenium WebDriver (E2E, Page Object) · Docker (imaj, `ghcr.io`) · Spring Boot Actuator (sağlık kontrolü). Canlı ortam: Render (https://yesilim.onrender.com).

## Komutlar

| İş | Komut |
|---|---|
| Yerel veritabanı (kök dizinde) | `docker compose up -d` (PostgreSQL, port 5433) |
| Çalıştır (backend/) | `mvn spring-boot:run` (port: `PORT` ortam değişkeni, yoksa 8080) |
| Unit testler (+ Checkstyle, unit kapsam kapısı) | `mvn test` |
| Entegrasyon testleri (Docker açık olmalı; PostgreSQL'i Testcontainers açar) | `mvn verify -DskipUnitTests=true` |
| Hepsi (+ birleşik kapsam kapısı; rapor `target/site/jacoco-merged/`) | `mvn verify` |
| Arayüzü jar'a gömerek paketle (backend/) | `mvn package -Pfrontend` |
| Docker imajı (kökte; önce paket) | `docker build --build-arg APP_COMMIT=$(git rev-parse HEAD) -t yesilim .` |
| Arayüz geliştirme (frontend/) | `npm run dev` (port 5173, `/api` → 8080) |
| Arayüz testleri (frontend/) | `npm test` |
| E2E testleri (e2e-tests/; ortam ve uygulama açık olmalı, bkz. `e2e-tests/README.md`) | `mvn test -De2e.baseUrl=http://localhost:8090` |

## Kurallar

1. **Git akışı:** Her iş bir Issue → `feature/...` branch → Pull Request → CI yeşil → merge.
   `main`'e doğrudan commit yok.
2. **Commit'ler küçük ve anlamlı:** [Conventional Commits](https://www.conventionalcommits.org) biçimi,
   Türkçe açıklama: `feat: ...` (özellik), `fix: ...` (hata), `test: ...`, `ci: ...`, `docs: ...`,
   `refactor: ...`, `build: ...`. Her commit tek bir mantıksal değişiklik içerir.
3. **Her yeni kod testle gelir.** Unit testler `*Test.java`, entegrasyon testleri `*IT.java`, E2E senaryoları `*E2ETest.java`.
4. **Testler deterministik:** Tarih `Clock` ile, dış servisler sahte nesneyle sabitlenir.
5. **Gizli bilgi repoya girmez:** Anahtarlar ortam değişkeni / GitHub Secrets ile verilir.
6. **Belgeler güncel tutulur:** Her aşama sonunda `GELISTIRME_PLANI.md` durum sütunu ve `ILERLEME.md` güncellenir.
7. **Aşama aşama ilerlenir:** Her aşamanın sonunda değişiklikler ve alınan kararlar gözden geçirilip
   `ILERLEME.md`'ye gerekçeleriyle yazılır; onaylanmadan sonraki aşamaya geçilmez.
8. Türkçe karakterli küçük/büyük harf dönüşümlerinde `Locale.ROOT` kullanılır.
9. **Şema değişiklikleri yalnızca yeni Flyway migration'ı ile yapılır** (`db/migration/V{n}__aciklama.sql`).
   Uygulanmış bir migration dosyası asla değiştirilmez.
