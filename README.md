# 🌿 Yeşilim – Bitki Bakım ve Takip Sistemi

Bitkilerin sulama ve bakım takvimini **hava durumuna göre** takip eden bir web uygulaması.
"CI/CD ve Yapay Zekâ Destekli Yazılım Test Otomasyonu" projesi kapsamında geliştirilmektedir.

## Amaç

Sıradan bir CRUD uygulaması değil; asıl odak, her değişikliğin otomatik olarak test edilip yayına
alındığı bir **CI/CD hattı** ve bu hatta çalışan **yapay zekâ destekli bir test ajanı**dır.

```
Code Commit → Unit Test → Integration Test → E2E Test → AI Agent Test → Deploy
```

Herhangi bir aşama başarısız olursa sonraki aşamalar çalışmaz ve uygulama yayına alınmaz.

## Özellikler

- Kayıt ve giriş; her kullanıcı yalnızca kendi bitkilerini görür (Spring Security, JWT, BCrypt)
- Bitki ekleme, düzenleme, silme; "💧 Suladım" ile son sulama tarihini güncelleme
- Hava durumuna göre akıllı sulama takvimi ([Open-Meteo](https://open-meteo.com), API anahtarı gerekmez):
  - Dış mekân bitkileri için yağmurlu günlerde (≥ 5 mm) sulama ertelenir
  - Sıcak havalarda (≥ 30 °C) sulama bir gün öne çekilir
- JSON REST API (`/api/auth`, `/api/plants`), hatalar RFC 7807 biçiminde

Planlanan: şehir seçimi, gübreleme takvimi, bakım geçmişi, "Bugün" paneli, React arayüzü.

## Klasör yapısı

| Klasör | İçerik | Pipeline aşaması |
|---|---|---|
| [`backend/`](backend) | Spring Boot REST API + unit ve integration testler | Unit, Integration |
| `frontend/` | React arayüzü _(Gün 5)_ | – |
| `e2e-tests/` | Selenium testleri _(Gün 8)_ | E2E |
| `ai-agent/` | AI test ajanı _(Gün 10)_ | AI Agent |
| [`docs/`](docs) | Plan, ilerleme, mimari, test stratejisi, CI/CD, sunum notları | – |
| [`.github/workflows/`](.github/workflows) | GitHub Actions pipeline'ı | Hepsi |

## Teknolojiler

Java 21 · Spring Boot 3.5 · Spring Security (JWT) · Spring Data JPA · PostgreSQL 17 · Flyway · Thymeleaf · Docker Compose · Maven · JUnit 5 · Mockito · AssertJ · GitHub Actions

## Çalıştırma

Gereksinimler: Java 21, Maven 3.9+, Docker

```bash
docker compose up -d        # yerel PostgreSQL (port 5433)
cd backend
mvn spring-boot:run         # şema ilk açılışta Flyway ile oluşturulur
```

Tarayıcıda: http://localhost:8080

| Ortam değişkeni | Varsayılan | Açıklama |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5433/yesilim` | Veritabanı bağlantısı |
| `DB_USERNAME` / `DB_PASSWORD` | `yesilim` / `yesilim` | Yalnızca yerel Docker veritabanı için |
| `PORT` | `8080` | Uygulama portu |
| `JWT_SECRET` | _(boş)_ | Token imzalama anahtarı, en az 32 karakter. Boşsa yerelde geçici anahtar üretilir; canlı ortamda zorunlu |

Docker Compose değerleri `.env` dosyasından da okunabilir (örnek: [.env.example](.env.example)).

## Testler

```bash
cd backend
mvn test                            # unit testler
mvn verify -DskipUnitTests=true     # entegrasyon testleri
mvn verify                          # hepsi
```

Ayrıntılar: [docs/TEST_STRATEJISI.md](docs/TEST_STRATEJISI.md)

## Mevcut durum

- **Testler:** 49 otomatik test (27 unit, 22 entegrasyon), hepsi geçiyor.
- **Veritabanı:** PostgreSQL 17, şema Flyway migration'larıyla sürümleniyor.
- **Güvenlik:** Kayıt/giriş; API'de JWT, web sayfalarında oturum + CSRF; kullanıcılar arası veri izolasyonu.
- **Pipeline:** Unit Test → Integration Test çalışıyor; E2E, AI Agent ve Deploy aşamaları planlandı.
- Plan ve aşamalar: [docs/GELISTIRME_PLANI.md](docs/GELISTIRME_PLANI.md) · Günlük ilerleme ve kararlar: [docs/ILERLEME.md](docs/ILERLEME.md)

## Belgeler

| Belge | İçerik |
|---|---|
| [GELISTIRME_PLANI.md](docs/GELISTIRME_PLANI.md) | 15 günlük plan, aşamalar ve durumları |
| [GEREKSINIMLER.md](docs/GEREKSINIMLER.md) | Proje duyurusundaki her madde ve projede karşılığı |
| [ILERLEME.md](docs/ILERLEME.md) | Günlük ilerleme, kararlar ve gerekçeleri |
| [MIMARI.md](docs/MIMARI.md) | Katmanlar, veritabanı, güvenlik, sulama kuralları, REST API |
| [TEST_STRATEJISI.md](docs/TEST_STRATEJISI.md) | Test piramidi, test seviyeleri, mevcut testler |
| [CI_CD.md](docs/CI_CD.md) | Pipeline aşamaları ve durdurma kuralları |
| [SUNUM_NOTLARI.md](docs/SUNUM_NOTLARI.md) | Demo akışı ve sık sorulan sorular |
