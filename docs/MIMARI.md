# Mimari

## Katmanlar

```
Tarayıcı
   │
   ├── PlantController      (web sayfaları)
   └── PlantApiController   (JSON API: /api/plants)
            │
            ▼
       PlantService ───────► WateringScheduler   (sulama kuralları, saf Java)
            │        └─────► WeatherService      (arayüz)
            │                     └── OpenMeteoWeatherService ──► Open-Meteo API
            ▼
       PlantRepository (Spring Data JPA) ──► Veritabanı
```

| Katman | Sorumluluk | Paket |
|---|---|---|
| Web | HTTP isteklerini karşılar, doğrulama hatalarını döner | `com.yesilim.web` |
| Servis | İş akışı: bitkileri getir, hava tahminini al, takvimi hesapla | `com.yesilim.service` |
| Alan mantığı | Sulama kuralları; dış dünyadan bağımsız | `WateringScheduler` |
| Dış servis | Hava tahmini; arayüz arkasında, testte sahtesiyle değişir | `WeatherService` |
| Veri | Kalıcılık | `com.yesilim.repository`, `com.yesilim.model` |

## Veritabanı

PostgreSQL 17. Şema Flyway migration'larıyla sürümlenir (`backend/src/main/resources/db/migration`);
Hibernate şemayı değiştirmez, yalnızca entity'lerle uyumunu doğrular (`ddl-auto=validate`).

| Sürüm | Dosya | İçerik |
|---|---|---|
| V1 | `V1__bitki_tablosu.sql` | `plant` tablosu; boş isim ve sulama aralığı (1–60) kısıtları |

Yerel geliştirmede veritabanı `docker compose up -d` ile başlatılır.

## Sulama kuralları

| Durum | Kural |
|---|---|
| Normal | Son sulama + sulama aralığı |
| Sulama günü geçmiş | Bugün sulanır |
| Dış mekân + o gün ≥ 5 mm yağış | 1 gün ertelenir (art arda yağmurlu günlerde her biri için) |
| Sulamadan önceki gün ≥ 30 °C | 1 gün öne çekilir (bugünden önceye değil) |

## REST API

| Metot | Uç | Açıklama |
|---|---|---|
| GET | `/api/plants` | Bitkiler ve hesaplanan sulama planları |
| GET | `/api/plants/{id}` | Tek bitki (yoksa 404) |
| POST | `/api/plants` | Bitki ekle (geçersizse 400) |
| POST | `/api/plants/{id}/water` | Son sulamayı bugüne çek |
| DELETE | `/api/plants/{id}` | Bitkiyi sil |

## Hedef mimari (Gün 15)

```
React (frontend/) ──► Spring Boot REST API (backend/) ──► PostgreSQL
                              │
                              └──► Open-Meteo (hava + şehir arama)

Hepsi tek Docker imajında (React derlenip Spring Boot'a gömülür) → Render
```
