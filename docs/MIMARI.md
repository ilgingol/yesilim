# Mimari

## Katmanlar

```
Tarayıcı ── React arayüzü (frontend/, Vite + TypeScript) ── fetch + Bearer token
   │
   ▼
Spring Security ─┬─ /api/**   : JWT (Bearer) doğrulaması, durumsuz; role bağlı uçlarda RoleAccess
                 └─ diğerleri : arayüz dosyaları (herkese açık) + Content-Security-Policy
   │
   ├── SpaController            (/bitkiler/5 gibi adresleri index.html'e yönlendirir)
   ├── Kullanıcı uçları         PlantApiController, PlantJournalApiController, TodayApiController,
   │                            InsightsApiController, QuestionApiController, AccountApiController
   ├── Herkese / her role açık  AuthApiController, CatalogApiController
   ├── Bahçıvan uçları          GardenerApiController, CatalogEditApiController
   ├── Yönetici uçları          AdminApiController
   └── Hatalar                  exception.handler: ApiExceptionHandler, RoutingExceptionHandler; security: SecurityProblemHandler (Türkçe RFC 7807)
            │
            ▼
       TodayService ─► PlantService ─► WateringScheduler, FertilizingScheduler (bakım kuralları, saf Java)
            ├─► WeatherAlertService (hava uyarıları, saf Java)
            │        └─────► WeatherService (arayüz)
            │                  └── ResilientWeatherService (önbellek + yedeğe geçiş)
            │                        ├── 1. OpenWeatherMapProvider ──► OpenWeatherMap API
            │                        └── 2. OpenMeteoWeatherProvider ─► Open-Meteo API
       CalendarService, StatisticsService, PlantJournalService ─► PlantService
       AdviceService (Bahçıvana sor), CatalogService, AdminService, UserService, AuthService
       CitySearchClient ──► Open-Meteo Geocoding API (şehir → koordinat)
            ▼
       Spring Data JPA repository'leri ──► PostgreSQL
```

Backend kodu **katmanlara göre** düzenlenmiştir: her sınıf, ne olduğuna göre (controller, servis, repository, entity…)
tek bir pakette durur. İstek her zaman aynı yönde akar: `controller` → `service` → `repository` → veritabanı.

```
com.yesilim
├── controller         REST controller'lar ve arayüz yönlendirmesi (SpaController); iş kuralı içermez
├── dto
│   ├── request        API'ye gelen istek gövdeleri (PlantRequest, RegisterRequest …)
│   └── response       API'nin döndürdüğü yanıtlar (PlantResponse, UserResponse …)
├── service            İş mantığı: bitki, Bugün, takvim, istatistik, katalog, Bahçıvana sor, kullanıcı,
│                      yönetim; sulama/gübreleme kuralları (*Scheduler), hava uyarıları, hava verisinde
│                      önbellek + yedeğe geçiş
├── repository         Spring Data JPA arayüzleri
│   └── projection     Sorgu sonuç kayıtları (OwnerCount, ResponseTimes …)
├── model              Entity'ler, enum'lar ve değer nesneleri (Plant, AppUser, PlantSpecies, Season, Role …)
├── exception          Uygulamaya özgü hatalar (InvalidFieldException …)
│   └── handler        Hataları Türkçe RFC 7807 yanıtına çevirenler (ApiExceptionHandler, RoutingExceptionHandler)
├── client             Dış servislere HTTP ile bağlanan istemciler (OpenWeatherMap, Open-Meteo, şehir arama)
├── security           Kimlik doğrulama, token, giriş denemesi sınırı, rol denetimi, güvenlik yapılandırması
└── config             Ortak bean'ler (uygulama saati Clock)
```

| Paket | Sorumluluk | Örnek |
|---|---|---|
| `controller` | HTTP isteğini karşılar, girdiyi doğrular, servise iletir; iş kuralı içermez | `PlantApiController`, `AdminApiController` |
| `dto.request` / `dto.response` | API'nin istek ve yanıt biçimleri. Controller'lar entity almaz ve döndürmez: istek `*Request` ile gelir (sahip, kimlik, sağlık gibi sunucunun belirlediği alanlar istekte yoktur), yanıt `*Response.of(entity)` ile oluşur | `PlantRequest`, `PlantResponse`, `UserResponse` |
| `service` | İş kuralları ve akışlar; testlerde dış dünya sahte nesneyle değiştirilir. Bir servisin döndürdüğü özet kayıtlar (ör. `StatisticsService.Statistics`) o servisin içinde tanımlıdır | `PlantService`, `AdviceService`, `ResilientWeatherService` |
| `repository` (+ `projection`) | Kalıcılık; SQL/JPQL yalnızca burada. Sayım ve gruplama sorgularının sonuçları `projection` alt paketindeki kayıtlara dolar | `PlantRepository`, `UserRepository` |
| `model` | Veritabanı tablolarının karşılığı ve değer nesneleri | `Plant`, `AppUser`, `WateringPlan` |
| `exception` (+ `handler`) | Alan hatası, durum hatası, kayıtlı e-posta, giriş kilidi, dış servis hatası; `handler` alt paketi bunları ve Spring'in hatalarını Türkçe RFC 7807 yanıtına çevirir | `InvalidFieldException` |
| `security` | Kesişen konu: her isteğin önünde çalışır | `SecurityConfig`, `TokenService`, `RoleAccess` |
| `client` | Dış sistemlere bağlanan istemciler; iş mantığı içermez, servisler onları arayüz üzerinden kullanır | `OpenWeatherMapProvider`, `CitySearchClient` |
| `config` | Uygulama genelindeki ayarlar | `AppConfig` |

Güvenlik, her isteğin önünde çalışan ve bütün katmanları kesen bir konu olduğu için kendi paketindedir. Testler, test
ettikleri sınıfla aynı pakettedir.

## Veritabanı

PostgreSQL 17. Şema Flyway migration'larıyla sürümlenir (`backend/src/main/resources/db/migration`);
Hibernate şemayı değiştirmez, yalnızca entity'lerle uyumunu doğrular (`ddl-auto=validate`).

| Sürüm | Dosya | İçerik |
|---|---|---|
| V1 | `V1__bitki_tablosu.sql` | `plant` tablosu; boş isim ve sulama aralığı (1–60) kısıtları |
| V2 | `V2__kullanici_ve_bitki_sahipligi.sql` | `app_user` tablosu (benzersiz e-posta, BCrypt özeti); `plant.owner_id` yabancı anahtarı ve indeksi |
| V3 | `V3__kullanici_konumu.sql` | Kullanıcının şehri ve koordinatları (varsayılan İstanbul); koordinat aralığı kısıtları |
| V4 | `V4__gubreleme_takvimi.sql` | İsteğe bağlı gübreleme aralığı (7–180 gün) ve son gübreleme tarihi |
| V5 | `V5__bakim_gecmisi.sql` | `care_event` tablosu: sulama/gübreleme geçmişi; bitkiyle birlikte silinir, aynı gün aynı işlem bir kez kaydedilir |
| V6 | `V6__bitki_katalogu.sql` | `plant_species`: 32 türün bakım profili (sulama/gübreleme aralığı, ışık, zorluk, evcil hayvan zehirliliği, ipucu); salt okunur referans verisi |
| V7 | `V7__bitki_tur_baglantisi.sql` | `plant.species_id`: bitkinin katalogdaki türü (isteğe bağlı) |
| V8 | `V8__notlar_saglik_fotograf.sql` | `plant.health` (sağlık durumu), `plant.photo_updated_at`; `plant_note` (bakım günlüğü), `plant_photo` (bitki başına bir fotoğraf, en fazla 2 MB; JPEG/PNG/WebP) |
| V9 | `V9__kullanici_rolu_ve_katalog_yonetimi.sql` | `app_user.role` (varsayılan `USER`); yeni katalog türleri için `plant_species_seq` (1000'den başlar) |
| V10 | `V10__bahcivan_rolu.sql` | Rol kısıtına `GARDENER` (bahçıvan) eklendi |
| V11 | `V11__bahcivana_sor.sql` | `plant_question`: bahçıvana sorulan sorular, teşhis, yanıt ve önerilen sulama aralığı; bitkiyle birlikte silinir, bahçıvanın hesabı silinirse yanıtı kalır |
| V12 | `V12__konum_secimi.sql` | `app_user.location_chosen`: kullanıcı şehrini kendisi seçti mi; şehri İstanbul'dan farklı olan mevcut kullanıcılar seçmiş sayıldı |
| V13 | `V13__katalog_genisletme.sql` | Kataloğa 87 tür daha (toplam 119). Evcil hayvana zehirliliği kaynaklarda kesin olmayan türler ihtiyaten "zehirli" işaretlendi |

Yerel geliştirmede veritabanı `docker compose up -d` ile başlatılır.

## Güvenlik

| Konu | Uygulama |
|---|---|
| API kimlik doğrulaması | `POST /api/auth/login` bir JWT (HS256, 8 saat geçerli) döner; sonraki istekler `Authorization: Bearer <token>` taşır. Sunucuda oturum tutulmaz. |
| Arayüz | React uygulaması token'ı tarayıcıda saklar, süresi dolunca kullanmaz; 401 yanıtında oturumu kapatır. Çerez kullanılmadığı için CSRF riski yoktur |
| Tarayıcı güvenliği | `Content-Security-Policy` yalnızca uygulamanın kendi betik ve stillerine izin verir (dışarıdan betik yüklenemez); `frame-ancestors 'none'`, `nosniff`, `Referrer-Policy` |
| Şifre saklama | BCrypt; şifrenin kendisi hiçbir yerde saklanmaz veya yanıtlarda dönmez |
| İmza anahtarı | `JWT_SECRET` ortam değişkeni (en az 32 bayt); repoda yoktur |
| Yetkilendirme | Her bitki sorgusu sahibe göre filtrelenir; başka kullanıcının bitkisi `404` döner. Role bağlı uçlar aşağıda |
| Bilgi sızıntısına karşı | Yanlış şifre ve kayıtsız e-posta aynı yanıtı alır |
| Kaba kuvvet saldırısına karşı | Aynı e-postayla 15 dakika içinde 5 hatalı denemeden sonra giriş 15 dakika kapanır (`429 Too Many Requests` + `Retry-After`). Kilit sürerken doğru şifre de reddedilir; kayıtsız e-postalar da sayılır, böylece kilit e-postanın kayıtlı olup olmadığını ele vermez (`LoginAttemptGuard`) |

## Roller

| Rol | Yapabildikleri |
|---|---|
| Kullanıcı (`USER`) | Kendi bitkileri, bakım kayıtları, notlar, takvim, istatistikler, konum ve bahçıvana sorular. Yeni hesaplar bu rolle açılır |
| Bahçıvan (`GARDENER`) | Yalnızca kullanıcı sorularını yanıtlar (`/api/gardener/**`, arayüzde `/bahcivan`) ve bitki kataloğunu düzenler (`/api/catalog/**`, `/bahcivan/katalog`) |
| Yönetici (`ADMIN`) | Yalnızca kullanıcıları ve rollerini yönetir, genel özeti görür (`/api/admin/**`, arayüzde `/yonetim`) |
| Hepsi | Kendi hesap bilgisi, ad ve şifre değiştirme (`/api/auth/me`, `/api/me/name`, `/api/me/password`), kataloğu okuma (`/api/species`) |

| Konu | Karar |
|---|---|
| Görev ayrılığı | Her hesabın tek rolü vardır ve roller birbirinin işini yapamaz: yönetici ve bahçıvan kullanıcı uçlarını kullanamaz (`403`), yönetici kataloğu düzenleyemez (bitki bilgisi bahçıvanın uzmanlığıdır), bahçıvan kullanıcıları yönetemez. `SecurityConfig`'te tanımsız her uç varsayılan olarak yalnızca Kullanıcı'ya açıktır |
| Rol değişince bitkiler | Bahçıvan veya yönetici yapılan kullanıcının bitkileri silinmez ama erişilemez olur; arayüz bu yüzden bitkisi olan kullanıcının rolünü onayla değiştirir |
| Rolün okunduğu yer | Rol token'a yazılmaz; role bağlı her istekte veritabanından okunur (`RoleAccess`). Rolü değiştirilen kullanıcı token süresini (8 saat) beklemeden yeni yetkisine geçer. Ek sorgu yalnızca role bağlı uçlarda yapılır |
| İlk yönetici | `YESILIM_ADMIN_EMAILS` ortam değişkenindeki adresler (virgülle ayrılmış): kayıtta doğrudan, kayıtlıysa açılışta yönetici yapılır. E-postalar repoda değil ortamda durur. Listeden çıkarmak rolü geri almaz; bu bilinçli bir yönetici işlemidir |
| Yöneticisiz kalmama | Yönetici kendi rolünü değiştiremez; işlemi yapan yönetici her zaman kalır |
| Gizlilik | Yönetici kullanıcıların bitkilerini, notlarını ve fotoğraflarını görmez; yalnızca sayıları görür. Bahçıvan yalnızca hakkında soru sorulan bitkiyi görür; soranın e-postası ve notları paylaşılmaz (soru formunda da yazar) |
| Girişte rol seçimi (Kullanıcı / Bahçıvan) | Yalnızca ilk açılacak sayfayı belirler, sunucuya gönderilmez ve yetki vermez. Hesapta olmayan bir rol seçilirse hesabın kendi sayfası açılır ve kullanıcı bilgilendirilir. Yönetici sekmesi yoktur: yöneticiyi sunucu ayarı (`YESILIM_ADMIN_EMAILS`) ya da başka bir yönetici belirler, ziyaretçiye gösterilmez; yönetici herhangi bir sekmeden girip uyarı almadan kendi paneline alınır. Başka rolün sayfasına elle gidilirse kişi kendi rolünün sayfasına yönlendirilir |
| Şifre değiştirme | Mevcut şifre istenir; yanlış denemeler girişle aynı sayaca yazılır ve 5 denemede hesap 15 dakika kilitlenir. Bilinen sınır: önceden verilmiş token'lar süreleri dolana kadar (en fazla 8 saat) geçerli kalır |
| Yanıtlar | Token'sız ya da geçersiz token'lı istek `401`, yetkisi olmayan kullanıcı `403`; ikisi de diğer hatalar gibi Türkçe RFC 7807 gövdesiyle döner (`SecurityProblemHandler`). Token'ın neden geçersiz sayıldığı gövdeye yazılmaz. Arayüzdeki rol kontrolü yalnızca kolaylıktır; asıl denetim sunucudadır |
| Katalog önbelleği | Katalog düzenlenebildiği için 1 saatlik önbellek yerine `ETag` + `no-cache`: değişmediyse `304`, değiştiyse hemen güncel |

## Hava durumu

| Konu | Uygulama |
|---|---|
| Ana servis | OpenWeatherMap "5 day / 3 hour forecast"; 3 saatlik tahminler şehrin yerel gününe göre toplanır (en yüksek sıcaklık, toplam yağmur + kar) |
| Yedek servis | Open-Meteo (anahtarsız). Ana servis hata verirse, boş yanıt dönerse veya anahtar tanımlı değilse otomatik kullanılır |
| Hiçbiri çalışmazsa | Boş tahmin döner; takvim hava durumu olmadan hesaplanır, sayfada bilgi mesajı gösterilir |
| Zaman aşımı | Bağlantı 3 sn, okuma 5 sn; yavaş servis kullanıcıyı bekletmez |
| Önbellek | Başarılı tahmin konum başına 30 dk (`yesilim.weather.cache-ttl`), anlık hava 10 dk (`yesilim.weather.current-cache-ttl`) saklanır; hatalar önbelleğe alınmaz |
| Anlık hava | Sıcaklık, hissedilen sıcaklık ve rüzgâr (OpenWeatherMap "current weather", Open-Meteo `current`); aynı yedeğe geçiş düzeniyle alınır. Arayüzün büyük rakamı anlık sıcaklıktır, bakım kuralları ise günlük en yüksek/en düşük değerlerle çalışır |
| Konum | Her kullanıcının seçtiği şehir; şehir adı Open-Meteo Geocoding ile koordinata çevrilir |
| Gizli bilgi | `OPENWEATHERMAP_API_KEY` ortam değişkeni; anahtar loglara ve hata mesajlarına yazılmaz |

## Sulama kuralları

| Durum | Kural |
|---|---|
| Normal | Son sulama + sulama aralığı (mevsime göre düzeltilmiş) |
| Mevsim | Kış ×1,5, yaz ×0,8, ilkbahar/sonbahar ×1 (en az 1 gün); güney yarım kürede mevsimler ters hesaplanır |
| Sulama günü geçmiş | Bugün sulanır |
| Dış mekân + o gün ≥ 5 mm yağış | 1 gün ertelenir (art arda yağmurlu günlerde her biri için) |
| Sulamadan önceki gün ≥ 30 °C | 1 gün öne çekilir (bugünden önceye değil) |

Plan, tarihi belirleyen kuralı da döndürür (`cause`: `NORMAL`, `OVERDUE`, `HEAT`, `RAIN`, `SEASON`). Arayüz "hava hangi
bitkiyi nasıl etkiliyor" listesini ve bitki kartındaki hava etiketini bundan üretir; açıklama metnini ayrıştırmaz.

## Takvim ve istatistik

| Konu | Karar |
|---|---|
| Gelecek tarihler | İlk tarih hava ve mevsim kurallarıyla hesaplanan plandır; sonrası aralık kadar ileri tekrar edilir ve her adımda o tarihin mevsimi uygulanır (ör. haziranda aralık kısalır). Hava tahmini birkaç gün öteye uzanmadığı için sonraki tekrarlar tahmindir; arayüz bunu belirtir |
| Geçmiş | Bakım geçmişindeki kayıtlar; tüm bitkiler tek sorguda (`join fetch`) okunur |
| Zamanında sulama | Bir sulama, önceki sulamadan en fazla "mevsime göre aralık + 1 gün" sonra yapıldıysa zamanındadır. Tolerans, yağmur nedeniyle ertelenen sulamaların gecikme sayılmaması içindir. Öncesi bilinmeyen ilk kayıt orana katılmaz; değerlendirilecek kayıt yoksa oran boştur (0 değil) |
| Grafik | Seçilen dönemin yığılmış sütun grafiği (sulama + gübreleme). Sütun birimi döneme göre seçilir: 31 güne kadar günlük, 120 güne kadar haftalık (pazartesi–pazar), daha uzunsa aylık; böylece 7 ile 30 sütun arasında kalır. Dönemin başına ve sonuna denk gelen yarım hafta/ay yalnızca dönem içindeki günleriyle sayılır, sütunların toplamı özet sayılarına eşittir. Renkler renk körlüğü ve kontrast denetiminden geçirildi (açık ve koyu tema ayrı). Her sütunun ekran okuyucu etiketi ve tablo görünümü vardır |

## Bahçıvana sor

```
Kullanıcı sorar ──► bekliyor ──► bahçıvan yanıtlar ──► yanıtlandı ──► kullanıcı öneriyi uygular ──► uygulandı
                       └─► kullanıcı geri çeker (silinir)
```

| Kural | Uygulama |
|---|---|
| Bitki başına tek açık soru | İkinci soru `409`; yanıt gelince yeniden sorulabilir |
| Soru bir kez yanıtlanır | Yanıtlanırken kayıt kilitlenir (`PESSIMISTIC_WRITE`); iki bahçıvan aynı anda yanıtlarsa ikincisi `409` alır |
| Plan kendiliğinden değişmez | Bahçıvan yalnızca sulama aralığı önerir (1–60 gün); kullanıcı "Öneriyi uygula" deyince bitkiye yazılır |
| Bahçıvanın gördükleri | Fotoğraf, tür ve katalog önerisi, sulama planı, son 10 bakım, kullanıcının şehrindeki hava tahmini |
| Bildirim | Okunmamış yanıt her sayfada bildirim ve menüde sayı olarak görünür; Sorular sayfası açılınca okundu sayılır |

Geçmiş hava verisi saklanmadığından bahçıvan geçmiş havayı değil tahmini görür.

## Konum

| Konu | Karar |
|---|---|
| Varsayılan şehir | Şehir seçmeyen kullanıcı İstanbul'dadır; `locationChosen = false` olduğu sürece Bugün sayfası hava durumunun hangi şehre göre olduğunu söyler ve seçim ister |
| "Konumumu bul" | Tarayıcının konum servisi yalnızca düğmeye basılınca kullanılır. Koordinat tarayıcıda ~1 km'ye (iki basamak) yuvarlanıp gönderilir. İzin reddedilmişse tarayıcı bir daha sormaz; mesaj iznin site ayarlarından açılabileceğini söyler |
| İl adı | `NearestProvinceService`: 81 il merkezi uygulamanın içinde, en yakını haversine uzaklığıyla seçilir. Dış servis yok: Open-Meteo koordinattan ad vermez, başka servisler konumu üçüncü tarafa gönderir. Kaydedilen koordinat il merkezi değil kullanıcının konumudur |
| Yurt dışı | 150 km içinde il yoksa konum "Konumum" adıyla kaydedilir; hava tahmini yine bulunulan yer için alınır |

## Fotoğraflar

| Konu | Karar |
|---|---|
| Saklama | Veritabanında (`plant_photo`, `BYTEA`). Bulut sunucusunun dosya sistemi kalıcı değildir; fotoğraf bitkiyle birlikte silinir (`ON DELETE CASCADE`) |
| Biçim denetimi | İstemcinin bildirdiği türe değil dosyanın ilk baytlarına bakılır (JPEG, PNG, WebP). SVG/HTML gibi betik taşıyabilen dosyalar reddedilir |
| Boyut | En fazla 2 MB (servis, veritabanı kısıtı ve Spring multipart sınırı). Daha büyük telefon fotoğrafları tarayıcıda 1600 piksele küçültülür |
| Gösterim | Fotoğraf yetki gerektirdiğinden arayüz onu `fetch` ile indirip `blob:` adresiyle gösterir (CSP: `img-src 'self' data: blob:`). `ETag` + `Cache-Control: no-cache, private` ile değişmeyen fotoğraf yeniden indirilmez |

## Hava uyarıları

Önümüzdeki 4 gün (bugün dahil) incelenir; yalnızca dış mekânda bitkisi olan kullanıcıya gösterilir.
Her uyarı türü için en erken gün raporlanır, tehlike seviyesindekiler önce gelir (`WeatherAlertService`).

| Uyarı | Uyarı seviyesi | Tehlike seviyesi |
|---|---|---|
| Don | Günün en düşük sıcaklığı ≤ 2 °C | ≤ 0 °C |
| Kavurucu sıcak | – | En yüksek ≥ 35 °C |
| Fırtına | Rüzgâr ≥ 50 km/s | ≥ 75 km/s |
| Sağanak | Günlük yağış ≥ 20 mm | – |

Bu kurallar için hava verisine en düşük sıcaklık ve en yüksek rüzgâr eklendi (iki hava servisinden de okunur;
eski biçimde gelmezse boş kalır ve yanlış uyarı üretilmez).

## Gübreleme kuralları

| Durum | Kural |
|---|---|
| Gübreleme aralığı boş | Takvim hesaplanmaz |
| Normal | Son gübreleme + gübreleme aralığı |
| Hiç gübrelenmemiş veya tarih geçmiş | Bugün |
| Dış mekân + o gün ≥ 5 mm yağış | 1 gün ertelenir (gübre yağmurla yıkanır) |
| Dış mekân + o gün ≥ 30 °C | 1 gün ertelenir (kök yanığı riski) |
| Üst sınır | Erteleme en fazla 7 gün |

## REST API

`/api/auth/register` ve `/api/auth/login` dışındaki tüm uçlar JWT ister (yoksa `401`). İşaretsiz uçlar yalnızca
Kullanıcı rolüne açıktır; **Bahçıvan**, **Yönetici** ve **Her rol** işaretlileri dışında başka rol `403` alır (bkz. Roller).
Hatalar RFC 7807 (`application/problem+json`) biçiminde, Türkçe döner. Alan hatalarında `errors` nesnesi alan adı → mesaj
eşlemesi taşır. Bozuk JSON, yanlış alan tipi ve eksik parametre `400`, olmayan adres `404`, desteklenmeyen metot `405`
(`Allow` başlığıyla), JSON olmayan gövde `415` alır; ayrıştırıcının iç ayrıntıları yanıta yazılmaz. Controller'a hiç
ulaşmayan istekler (`404`, `405`) `RoutingExceptionHandler` ile aynı biçime çevrilir.

| Metot | Uç | Açıklama |
|---|---|---|
| POST | `/api/auth/register` | Kayıt (`201`; geçersizse `400`, e-posta kayıtlıysa `409`) |
| POST | `/api/auth/login` | Giriş; erişim token'ı döner (hatalıysa `401`, çok fazla hatalı denemede `429`) |
| GET | `/api/auth/me` | **Her rol.** Giriş yapmış kullanıcının bilgisi |
| PUT | `/api/me/name` | **Her rol.** Görünen adı değiştirme (boşluklar kırpılır, en fazla 100 karakter) |
| PUT | `/api/me/password` | **Her rol.** Şifre değiştirme (`204`); mevcut şifre yanlışsa `400` + `errors.currentPassword`, yeni şifre 8–72 karakter olmalı ve eskisiyle aynı olamaz, çok fazla yanlış denemede `429` |
| GET | `/api/plants` | Kullanıcının bitkileri ve hesaplanan sulama planları |
| GET | `/api/plants/{id}` | Tek bitki (yoksa veya başkasınınsa `404`) |
| POST | `/api/plants` | Bitki ekle (`201`; geçersizse `400`) |
| PUT | `/api/plants/{id}` | Bitkiyi güncelle |
| POST | `/api/plants/{id}/water` | Son sulamayı bugüne çek |
| POST | `/api/plants/{id}/fertilize` | Son gübrelemeyi bugüne çek |
| GET | `/api/plants/{id}/history` | Bakım geçmişi (en yeni önce, en fazla 50 kayıt) |
| GET | `/actuator/health` | **Giriş gerektirmez.** `{"status":"UP"}` (veritabanı bağlantısı dahil; ayrıntı verilmez). Deploy sonrası sağlık kontrolü ve Render'ın sağlık denetimi kullanır |
| GET | `/actuator/info` | **Giriş gerektirmez.** Uygulamanın adı ve yayındaki commit (`APP_COMMIT`); diğer Actuator uçları kapalıdır |
| GET | `/api/species` | **Her rol.** Bitki kataloğu (119 tür), Türkçe alfabetik sırada; `ETag` ile, değişmediyse `304` |
| GET / POST | `/api/plants/{id}/notes` | Bakım günlüğü (son 50 not) / not ekleme; sağlık durumu bildirilirse bitkinin durumu güncellenir |
| DELETE | `/api/plants/{id}/notes/{noteId}` | Notu silme |
| PUT | `/api/plants/{id}/health` | Sağlık durumunu değiştirme (`HEALTHY`, `NEEDS_ATTENTION`, `SICK`) |
| GET / PUT / DELETE | `/api/plants/{id}/photo` | Fotoğrafı indirme (ETag ile) / yükleme (multipart, alan adı `file`) / kaldırma |
| GET | `/api/calendar?month=2026-12` | Ayın bakım takvimi: yapılanlar (`DONE`), planlananlar (`PLANNED`), gecikenler (`OVERDUE`, bugüne yazılır); en fazla 12 ay öncesi/sonrası |
| GET | `/api/stats?days=30` | Son 7–365 günün bakım sayıları, zamanında sulama oranı, dönemin grafiği (`activityUnit`: `DAY`/`WEEK`/`MONTH`, `activity`: sütunlar), sağlık dağılımı, bitki bazında özet |
| POST | `/api/plants/{id}/questions` | Bitki için bahçıvana soru sorma (`201`; yanıt bekleyen soru varsa `409`) |
| GET | `/api/questions` | Kullanıcının soruları ve yanıtları, en yeni önce |
| POST | `/api/questions/seen` | Bütün yanıtları okundu sayma |
| POST | `/api/questions/{id}/apply` | Önerilen sulama aralığını bitkiye uygulama (öneri yoksa veya uygulanmışsa `409`) |
| DELETE | `/api/questions/{id}` | Yanıtlanmamış soruyu geri çekme |
| GET | `/api/gardener/questions[?answered=true]` | **Bahçıvan.** Bekleyen sorular (en eski önce) veya son 50 yanıt |
| GET | `/api/gardener/questions/{id}[/photo]` | **Bahçıvan.** Sorunun ayrıntısı ve bitkinin fotoğrafı |
| PUT | `/api/gardener/questions/{id}/answer` | **Bahçıvan.** Teşhis, yanıt ve isteğe bağlı sulama aralığı |
| GET | `/api/admin/overview` | **Yönetici.** Kullanıcı/yönetici/bahçıvan sayısı, son 30 günde yeni ve aktif kullanıcı, bitki ve bakım sayıları, sağlık dağılımı, en çok yetiştirilen 5 tür, bekleyen/yanıtlanan soru ve ortalama yanıt süresi |
| GET | `/api/admin/users` | **Yönetici.** Kullanıcılar (rol, şehir, bitki sayısı, son bakım tarihi); bitkilerin kendisi dönmez |
| PUT | `/api/admin/users/{id}/role` | **Yönetici.** Rol değiştirme (`USER`, `GARDENER`, `ADMIN`); kendi rolü değiştirilemez |
| POST / PUT / DELETE | `/api/catalog/species[/{id}]` | **Bahçıvan.** Katalog türü ekleme/düzenleme/silme; bitkisi olan tür silinemez (`409`) |
| GET | `/api/today` | "Bugün" paneli: bugünkü işler (gecikenler önce), 3 gün içinde yaklaşanlar, günün havası |
| GET | `/api/cities?query=Ankara` | Şehir ara (en az 2 harf; servis kapalıysa `503`) |
| GET | `/api/cities/nearest?latitude=39.92&longitude=32.86` | Koordinata en yakın il ("Konumumu bul"); 150 km içinde il yoksa `404`, geçersiz koordinatta `400` |
| PUT | `/api/me/location` | Hava durumu şehrini değiştir veya varsayılanı onayla (`locationChosen` olur) |
| GET | `/api/me/forecast` | Kullanıcının şehri için günlük hava tahmini |
| DELETE | `/api/plants/{id}` | Bitkiyi sil (`204`) |

### İstek gövdeleri

JSON gövde alan uçların alanları ve kuralları. `*` zorunlu alan; kurala uymayan istek `400` alır ve `errors` nesnesinde
alanın adıyla Türkçe mesaj döner. Tarihler `YYYY-MM-DD`. Oluşturan uçlar (`201`) yanıtta kaydın `id`'sini döner.

| Uç | Gövde |
|---|---|
| `POST /api/auth/register` | `email`* (geçerli e-posta, ≤254), `password`* (8–72 karakter), `displayName`* (≤100) |
| `POST /api/auth/login` | `email`*, `password`*. Aynı e-postayla 15 dakikada 5 hatalı denemeye kadar `401`; kilit 6. denemeden itibaren `429` (doğru şifreyle de) |
| `PUT /api/me/name` | `displayName`* (≤100) |
| `PUT /api/me/password` | `currentPassword`*, `newPassword`* (8–72, eskisinden farklı) |
| `PUT /api/me/location` | `cityName`* (≤100), `latitude`* (−90…90), `longitude`* (−180…180) |
| `POST /api/plants`, `PUT /api/plants/{id}` | `name`* (≤100), `wateringIntervalDays`* (1–60), `lastWatered`* (bugün ya da geçmiş), `outdoor` (true/false, yoksa false), `species` (≤150), `speciesId` (katalogdaki tür), `fertilizingIntervalDays` (7–180), `lastFertilized` (bugün ya da geçmiş) |
| `POST /api/plants/{id}/notes` | `body`* (≤500), `health` (`HEALTHY`, `NEEDS_ATTENTION`, `SICK`) |
| `PUT /api/plants/{id}/health` | `health`* (`HEALTHY`, `NEEDS_ATTENTION`, `SICK`) |
| `POST /api/plants/{id}/questions` | `body`* (soru metni, ≤1000). Aynı bitkide yanıt bekleyen soru varken `409` |
| `PUT /api/gardener/questions/{id}/answer` | `diagnosis`* (≤100), `answer`* (≤2000), `suggestedIntervalDays` (1–60, isteğe bağlı). Yanıtlanmış soruya `409` |
| `PUT /api/admin/users/{id}/role` | `role`* (`USER`, `GARDENER`, `ADMIN`) |
| `POST /api/catalog/species`, `PUT /api/catalog/species/{id}` | `commonName`* (≤100), `scientificName`* (≤150), `category`* (`HERB`, `VEGETABLE`, `SUCCULENT`, `CACTUS`, `FOLIAGE`, `FLOWERING`, `FERN`, `HANGING`, `TREE`), `wateringIntervalDays`* (1–60), `fertilizingIntervalDays` (7–180), `light`* (`LOW`, `MEDIUM`, `BRIGHT`, `DIRECT`), `difficulty`* (`EASY`, `MEDIUM`, `HARD`), `toxicToPets`, `outdoorFriendly`, `careTip`* (≤300) |

Örnek (bitki ekleme):

```json
{ "name": "Salon kauçuğu", "wateringIntervalDays": 7, "lastWatered": "2027-01-01", "outdoor": false }
```

## Arayüz

React 19 + TypeScript (Vite). Her katalog türü için kendine özgü SVG bitki çizimi (dış görsel yok; aşağıya bakın), açık/karanlık tema
(seçim tarayıcıda saklanır, yoksa işletim sisteminin tercihi), sade giriş animasyonları (`prefers-reduced-motion`'a uyar). Sayfalar: Bugün, Bitkilerim, bitki ayrıntısı (bakım geçmişi), bitki formu, Takvim, İstatistik, Bahçıvana sor, Ayarlar (hesap ve konum),
üç sütunlu giriş (tanıtım, Kullanıcı/Bahçıvan sekmeli form, roller) ve üç adımlı kayıt (hesap, şehir, ilk bitki). Mobilde alt menüye geçen duyarlı tasarım. Önemli öğelerde `data-testid` bulunur (Selenium için).

Giriş ve kayıt sayfaları ortak `AuthLayout` iskeletini, bahçıvan (`/bahcivan`) ve yönetici (`/yonetim`) panelleri
`PanelLayout` iskeletini kullanır (ikisi de `components/` altında): yan menü ve role özel renkler
(kullanıcı yeşil/krem, bahçıvan kiremit, yönetici lacivert). Panel yalnızca renk değişkenlerini değiştirir, bileşenler ortaktır.
Panelden kullanıcı sayfalarına geçiş yoktur; her panelde ad ve şifre için "Hesabım" sayfası bulunur.

**Bitki çizimleri:** Fotoğraf yerine her türün bir "tarifi" vardır (`plantArt/looks.ts`: büyüme biçimi, yaprak şekli,
renk, desen, çiçek, meyve, saksı). Tek bir çizim motoru (`plantArt/draw.tsx`) tarifi SVG'ye dönüştürür. Tarifi olmayan
tür (bahçıvanın sonradan eklediği) kategorisinin tarifini, adından türetilen renk ve saksıyla alır; sonuç her açılışta
aynıdır. Bir test, migration'lardaki her türün tarifi olduğunu ve hiçbir iki türün aynı tarifi paylaşmadığını denetler.

| Ortam | Nasıl çalışır |
|---|---|
| Klasörler | `pages/` adres karşılığı olan sayfalar (rol panelleri `pages/admin`, `pages/gardener`) · `components/` sayfalarda kullanılan parçalar ve iskeletler · `hooks/` React hook'ları · `lib/` saf yardımcı işlevler (tarih/metin biçimi, fotoğraf küçültme, tema…) · `test/` test kurulumu · kökte yalnızca giriş (`main`, `App`, `styles.css`) ve uygulama geneli dosyalar (`api`, `auth`, `types`). Her testin dosyası test ettiği dosyanın yanındadır |
| Geliştirme | `npm run dev` (port 5173); `/api` istekleri yerel Spring Boot'a yönlendirilir |
| Üretim | `mvn package -Pfrontend`: Maven Node.js'i indirir, arayüz testlerini çalıştırır, derler ve jar'ın `static/` klasörüne koyar. Tek jar hem API'yi hem arayüzü sunar |

## Hedef mimari (Gün 15)

```
React (frontend/) ──► Spring Boot REST API (backend/) ──► PostgreSQL
                              │
                              ├──► OpenWeatherMap (ana) / Open-Meteo (yedek)
                              └──► Open-Meteo Geocoding (şehir arama)

Hepsi tek Docker imajında (React derlenip Spring Boot'a gömülür) → Render
```
