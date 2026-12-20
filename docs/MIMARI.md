# Mimari

## Katmanlar

```
Tarayıcı / API istemcisi
   │
   ▼
Spring Security ─┬─ /api/**   : JWT (Bearer) doğrulaması, durumsuz
                 └─ diğerleri : form girişi + oturum + CSRF
   │
   ├── PlantController, AuthWebController   (web sayfaları)
   └── PlantApiController, AuthApiController (JSON API: /api/plants, /api/auth)
            │
            ▼
       PlantService ───────► WateringScheduler   (sulama kuralları, saf Java)
            │        └─────► WeatherService      (arayüz)
            │                     └── OpenMeteoWeatherService ──► Open-Meteo API
            ▼
       PlantRepository, UserRepository (Spring Data JPA) ──► PostgreSQL
```

| Katman | Sorumluluk | Paket |
|---|---|---|
| Güvenlik | Kimlik doğrulama, token üretimi, giriş yapan kullanıcının belirlenmesi | `com.yesilim.security` |
| Kullanıcı | Kayıt, şifre özeti, kullanıcı sorguları | `com.yesilim.user` |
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
| V2 | `V2__kullanici_ve_bitki_sahipligi.sql` | `app_user` tablosu (benzersiz e-posta, BCrypt özeti); `plant.owner_id` yabancı anahtarı ve indeksi |

Yerel geliştirmede veritabanı `docker compose up -d` ile başlatılır.

## Güvenlik

| Konu | Uygulama |
|---|---|
| API kimlik doğrulaması | `POST /api/auth/login` bir JWT (HS256, 8 saat geçerli) döner; sonraki istekler `Authorization: Bearer <token>` taşır. Sunucuda oturum tutulmaz. |
| Web kimlik doğrulaması | Form ile giriş, oturum çerezi, formlarda CSRF token'ı |
| Şifre saklama | BCrypt; şifrenin kendisi hiçbir yerde saklanmaz veya yanıtlarda dönmez |
| İmza anahtarı | `JWT_SECRET` ortam değişkeni (en az 32 bayt); repoda yoktur |
| Yetkilendirme | Her bitki sorgusu sahibe göre filtrelenir; başka kullanıcının bitkisi `404` döner |
| Bilgi sızıntısına karşı | Yanlış şifre ve kayıtsız e-posta aynı yanıtı alır |

## Sulama kuralları

| Durum | Kural |
|---|---|
| Normal | Son sulama + sulama aralığı |
| Sulama günü geçmiş | Bugün sulanır |
| Dış mekân + o gün ≥ 5 mm yağış | 1 gün ertelenir (art arda yağmurlu günlerde her biri için) |
| Sulamadan önceki gün ≥ 30 °C | 1 gün öne çekilir (bugünden önceye değil) |

## REST API

`/api/auth/register` ve `/api/auth/login` dışındaki tüm uçlar JWT ister (yoksa `401`).
Hatalar RFC 7807 (`application/problem+json`) biçiminde döner.

| Metot | Uç | Açıklama |
|---|---|---|
| POST | `/api/auth/register` | Kayıt (`201`; geçersizse `400`, e-posta kayıtlıysa `409`) |
| POST | `/api/auth/login` | Giriş; erişim token'ı döner (hatalıysa `401`) |
| GET | `/api/auth/me` | Giriş yapmış kullanıcının bilgisi |
| GET | `/api/plants` | Kullanıcının bitkileri ve hesaplanan sulama planları |
| GET | `/api/plants/{id}` | Tek bitki (yoksa veya başkasınınsa `404`) |
| POST | `/api/plants` | Bitki ekle (`201`; geçersizse `400`) |
| PUT | `/api/plants/{id}` | Bitkiyi güncelle |
| POST | `/api/plants/{id}/water` | Son sulamayı bugüne çek |
| DELETE | `/api/plants/{id}` | Bitkiyi sil (`204`) |

## Hedef mimari (Gün 15)

```
React (frontend/) ──► Spring Boot REST API (backend/) ──► PostgreSQL
                              │
                              └──► Open-Meteo (hava + şehir arama)

Hepsi tek Docker imajında (React derlenip Spring Boot'a gömülür) → Render
```
