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

- Bitki ekleme, düzenleme, silme; "💧 Suladım" ile son sulama tarihini güncelleme
- Hava durumuna göre akıllı sulama takvimi ([Open-Meteo](https://open-meteo.com), API anahtarı gerekmez):
  - Dış mekân bitkileri için yağmurlu günlerde (≥ 5 mm) sulama ertelenir
  - Sıcak havalarda (≥ 30 °C) sulama bir gün öne çekilir
- JSON REST API (`/api/plants`)

Planlanan: kayıt/giriş, şehir seçimi, gübreleme takvimi, bakım geçmişi, "Bugün" paneli, React arayüzü.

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

Java 21 · Spring Boot 3.5 · Spring Data JPA · Thymeleaf · H2 · Maven · JUnit 5 · Mockito · AssertJ · GitHub Actions

## Çalıştırma

Gereksinimler: Java 21, Maven 3.9+

```bash
cd backend
mvn spring-boot:run
```

Tarayıcıda: http://localhost:8080 (başka port için `PORT` ortam değişkeni verilebilir).

## Testler

```bash
cd backend
mvn test                            # unit testler
mvn verify -DskipUnitTests=true     # entegrasyon testleri
mvn verify                          # hepsi
```

Ayrıntılar: [docs/TEST_STRATEJISI.md](docs/TEST_STRATEJISI.md)

## Mevcut durum

- **Testler:** 18 otomatik test (13 unit, 5 entegrasyon), hepsi geçiyor.
- **Pipeline:** Unit Test → Integration Test çalışıyor; E2E, AI Agent ve Deploy aşamaları planlandı.
- Plan ve aşamalar: [docs/GELISTIRME_PLANI.md](docs/GELISTIRME_PLANI.md) · Günlük ilerleme ve kararlar: [docs/ILERLEME.md](docs/ILERLEME.md)

## Belgeler

| Belge | İçerik |
|---|---|
| [GELISTIRME_PLANI.md](docs/GELISTIRME_PLANI.md) | 15 günlük plan, aşamalar ve durumları |
| [GEREKSINIMLER.md](docs/GEREKSINIMLER.md) | Proje duyurusundaki her madde ve projede karşılığı |
| [ILERLEME.md](docs/ILERLEME.md) | Günlük ilerleme, kararlar ve gerekçeleri |
| [MIMARI.md](docs/MIMARI.md) | Katmanlar, sulama kuralları, REST API |
| [TEST_STRATEJISI.md](docs/TEST_STRATEJISI.md) | Test piramidi, test seviyeleri, mevcut testler |
| [CI_CD.md](docs/CI_CD.md) | Pipeline aşamaları ve durdurma kuralları |
| [SUNUM_NOTLARI.md](docs/SUNUM_NOTLARI.md) | Demo akışı ve sık sorulan sorular |
