# İlerleme Günlüğü

Her çalışma gününün sonunda: ne yapıldı, hangi karar neden alındı, açık kalan sorunlar.

---

## 20 Aralık 2026 – Gün 1

### Yapılanlar
- Spring Boot iskeleti: bitki ekleme/düzenleme/silme, "Suladım", REST API (`/api/plants`).
- Hava durumuna göre sulama kuralları (`WateringScheduler`): yağmurda erteleme, sıcakta öne çekme.
- 13 unit test + 5 entegrasyon testi (18/18 geçiyor).
- GitHub Actions: Unit Test → Integration Test.
- Klasör yapısı (`backend/`, `docs/`), belgeler, `CLAUDE.md`.

### Kararlar
| Karar | Neden |
|---|---|
| Hava durumu için **Open-Meteo** (ilk sürüm) | Ücretsiz, API anahtarı gerektirmez; repoda saklanacak gizli bilgi yok. |
| Hava durumu: **OpenWeatherMap ana servis, Open-Meteo yedek** (Gün 4) | OpenWeatherMap yaygın bilinen servis. Ana servise ulaşılamazsa uygulama otomatik olarak yedeğe geçer (fallback). Hata toleransı gösterir ve entegrasyon testinde WireMock ile kanıtlanır. OpenWeatherMap anahtarı repoya girmez; ortam değişkeni / GitHub Secrets ile verilir. `WeatherService` arayüzü sayesinde diğer kod değişmez. |
| Sulama kuralları ayrı, saf Java sınıfında (`WateringScheduler`) | Veritabanı/internet olmadan unit test edilebilir. |
| `Clock` bean olarak verildi | Testlerde "bugün" sabitlenebilsin, testler her gün aynı sonucu versin. |
| Hava servisi hata verirse boş tahmin dönülür | Dış servis çökse bile uygulama çalışmaya devam etsin. |
| Unit testler `*Test`, entegrasyon testleri `*IT` adlı | Maven Surefire/Failsafe ile ayrı ayrı çalıştırılıp pipeline'da ayrı aşama olabilsin. |
| Port `PORT` ortam değişkeninden okunur | Bulut sunucuları (Render) portu bu değişkenle verir. |
| Arayüz için **React** (Gün 5) | Daha profesyonel görünüm, daha gerçekçi E2E testleri. Derlenip Spring Boot içine gömülecek, deploy tek uygulama kalacak. |

### Açık konular
- Geçici olarak H2 veritabanı ve Thymeleaf sayfaları kullanılıyor; Gün 2'de PostgreSQL, Gün 5'te React ile değişecek.
- GitHub Issues/Project panosu ertelendi; görev listesi hazır, ihtiyaç olduğunda oluşturulacak.

---

## 20 Aralık 2026 – Gün 2: PostgreSQL ve Flyway

Branch: `feature/postgresql`

### Yapılanlar
- `docker-compose.yml`: yerel geliştirme için PostgreSQL 17 (sağlık kontrollü, kalıcı volume).
- Uygulama H2'den PostgreSQL'e geçirildi; bağlantı bilgileri ortam değişkenlerinden (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`).
- Flyway: şema `V1__bitki_tablosu.sql` migration'ı ile oluşturuluyor; Hibernate yalnızca doğruluyor (`ddl-auto=validate`).
- Veritabanı seviyesinde kısıtlar (boş isim, sulama aralığı 1–60) ve entity'de eşleşen uzunluk doğrulamaları.
- Yeni entegrasyon testi: 100 karakterden uzun isim reddedilir (19/19 test geçiyor).
- Uygulama gerçek PostgreSQL'e karşı çalıştırılıp migration ve kayıt doğrulandı.

### Kararlar
| Karar | Neden |
|---|---|
| Şema **Flyway** migration'larıyla yönetilir, `ddl-auto=validate` | Veritabanı yapısı da kod gibi sürümlenir ve gözden geçirilir; her ortamda (yerel, CI, canlı) aynı şema oluşur. Hibernate'in şemayı sessizce değiştirmesi engellenir. |
| Yerel veritabanı **Docker Compose** ile | Tek komutla, herkeste aynı sürümle kurulur; bilgisayara kalıcı kurulum gerekmez. |
| Varsayılan yerel port **5433** | Geliştirme makinesinde kurulu bir PostgreSQL 5432'yi kullanıyor; çakışma önlendi. `DB_PORT` ile değiştirilebilir. |
| Bağlantı bilgileri ortam değişkenlerinden | Canlı ortamın gizli bilgileri koda girmez. Koddaki varsayılanlar yalnızca yerel Docker veritabanına aittir. |
| Kısıtlar hem veritabanında hem entity'de | Doğrulama API'de anlaşılır hata mesajı verir; veritabanı kısıtı ise uygulamayı atlayan hatalı veriye karşı son savunma hattıdır. |
| Entegrasyon testleri şimdilik **H2 (PostgreSQL kipi) + Flyway** | Testler üretimle aynı migration'ları çalıştırır. Gün 7'de Testcontainers ile gerçek PostgreSQL'e geçilecek. |
| `spring.jpa.open-in-view=false` | Veritabanı bağlantısının görünüm oluşturulurken açık kalmasını önler; önerilen üretim ayarı. |

---

## 20 Aralık 2026 – Gün 3: Kimlik doğrulama ve bitki sahipliği

Branch: `feature/auth`

### Yapılanlar
- `V2__kullanici_ve_bitki_sahipligi.sql`: `app_user` tablosu (benzersiz e-posta), `plant.owner_id` yabancı anahtarı ve indeksi.
- Spring Security ile **iki ayrı güvenlik zinciri**:
  - `/api/**`: durumsuz, `Authorization: Bearer <JWT>` ile; token'sız istek 401.
  - Web sayfaları: form ile giriş ve oturum, CSRF korumalı; giriş yapmamış kullanıcı `/login`'e yönlendirilir.
- REST uçları: `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me`, `PUT /api/plants/{id}`.
- Bitki işlemlerinin tümü sahibe göre filtreleniyor; başka kullanıcının bitkisi 404 döner.
- API hataları RFC 7807 (Problem Details) biçiminde; doğrulama hataları alan bazında (`errors`).
- Giriş ve kayıt sayfaları, üst bilgide kullanıcı adı ve çıkış.
- Testler 19'dan 49'a çıktı (27 unit, 22 entegrasyon), hepsi geçiyor.
- Uygulama gerçek PostgreSQL'e karşı çalıştırıldı: V2 migration'ı uygulandı, kayıt/giriş/izolasyon elle doğrulandı.

### Kararlar
| Karar | Neden |
|---|---|
| API için **JWT**, web sayfaları için **oturum** | API'yi kullanacak React arayüzü ve AI test ajanı için durumsuz token uygundur; sunucu tarafında oturum tutulmaz. Geçici Thymeleaf sayfaları ise klasik form girişiyle ve CSRF korumasıyla çalışır. İki zincir birbirini etkilemez. |
| JWT için **Spring Security OAuth2 Resource Server** (Nimbus), HS256 | Token doğrulamasını (imza, süre) kendimiz yazmak yerine Spring'in olgun, bakımı yapılan bileşeni kullanıldı. Tek uygulama hem üretip hem doğruladığı için simetrik anahtar yeterli. |
| İmza anahtarı `JWT_SECRET` ortam değişkeninden; 32 bayttan kısaysa uygulama açılmaz | Gizli bilgi repoya girmez (CLAUDE.md kural 5). Zayıf anahtarla çalışmak yerine açılışta hata vermek daha güvenli. Tanımlı değilse yerel geliştirme için rastgele anahtar üretilir ve uyarı yazılır. |
| Şifreler **BCrypt** ile | Yavaş ve tuzlu (salted) özet; veritabanı sızsa bile şifreler geri çözülemez. Şifre uzunluğu BCrypt sınırı nedeniyle 8–72 karakter. |
| Başkasının bitkisine erişim **404**, 403 değil | 403 kaydın var olduğunu belli eder; 404 ile başka kullanıcıların verileri hakkında bilgi sızmaz. |
| Yanlış şifre ve kayıtsız e-posta için **aynı yanıt**; kayıtsız e-postada da BCrypt karşılaştırması yapılır | Hangi e-postaların kayıtlı olduğu yanıt metninden veya yanıt süresinden anlaşılamaz. |
| E-posta küçük harfe `Locale.ROOT` ile çevrilir | `Ayse@...` ile `ayse@...` aynı hesap sayılır; Türkçe yerel ayarda `I → ı` dönüşümü e-postayı bozmaz (CLAUDE.md kural 8). |
| V2 migration'ında sahipsiz bitkiler silinir | `owner_id` zorunlu bir alan; uygulama henüz yayında olmadığından mevcut kayıtlar yalnızca geliştirme verisidir. Yayındaki bir sistemde bunun yerine varsayılan bir sahibe atama yapılırdı. |
| Bitki sahibi API yanıtlarında yer almaz, istemcinin gönderdiği `id` dikkate alınmaz | Sahiplik yalnızca sunucuda, token'daki kullanıcıdan belirlenir; istemci başka birinin adına kayıt oluşturamaz veya başka kaydın üzerine yazamaz. |

### Açık konular
- Giriş denemelerine hız sınırı (rate limiting) henüz yok; canlıya çıkmadan önce değerlendirilecek.
- Web sayfaları geçicidir; Gün 5'te React arayüzü aynı JWT API'sini kullanacak.

---

## 20 Aralık 2026 – Gün 4: Yedekli hava durumu, şehir seçimi, gübreleme

Branch: `feature/weather`

### Yapılanlar
- Hava durumu kodu `com.yesilim.weather` paketine taşındı ve yeniden tasarlandı:
  - `WeatherProvider` arayüzü; `OpenWeatherMapProvider` (ana) ve `OpenMeteoWeatherProvider` (yedek).
  - `ResilientWeatherService`: sağlayıcıları sırayla dener, başarılı yanıtı konum başına 30 dk önbellekte tutar.
  - OpenWeatherMap'in 3 saatlik tahminleri şehrin yerel gününe göre günlük değerlere çevriliyor.
- `V3__kullanici_konumu.sql`: kullanıcının şehri ve koordinatları; şehir arama (Open-Meteo Geocoding), `/settings` sayfası ve `PUT /api/me/location`.
- `V4__gubreleme_takvimi.sql`: isteğe bağlı gübreleme aralığı ve son gübreleme tarihi; `FertilizingScheduler`, "Gübreledim" butonu ve `POST /api/plants/{id}/fertilize`.
- Ana sayfada 5 günlük hava şeridi; üst bilgide seçili şehir. Ortak üst bilgi Thymeleaf fragment'ına taşındı.
- Dış servis kullanılamadığında API `503` (RFC 7807) döner.
- Testler 49'dan 95'e çıktı (55 unit, 40 entegrasyon), hepsi geçiyor.
- Gerçek PostgreSQL'de V3 ve V4 migration'ları uygulandı; anahtarsız çalıştırmada Open-Meteo'ya geçiş, İstanbul ve Ankara için ayrı tahminler ve şehir değiştirme tarayıcıda doğrulandı.
- Gerçek OpenWeatherMap anahtarıyla uçtan uca doğrulandı: anahtar yalnızca geliştiricinin terminalinde gizli girişle ortam değişkeni olarak verildi, açılışta sağlayıcı etkin göründü ve Ankara tahmini OpenWeatherMap'ten alındı (log: "Hava tahmini OpenWeatherMap servisinden alındı (Ankara, 5 gün)").

### Kararlar
| Karar | Neden |
|---|---|
| Sağlayıcılar `WeatherProvider` arayüzü arkasında, `@Order` ile öncelik sırası | Yeni bir hava servisi eklemek mevcut kodu değiştirmeyi gerektirmez (açık/kapalı ilkesi). Yedeğe geçiş mantığı tek bir yerde ve servislerden bağımsız test edilir. |
| Sağlayıcı hata durumunda **istisna fırlatır**, boş liste dönmez | "Servis çöktü" ile "tahmin boş" ayrılabilir; yedeğe geçiş kararı açıkça verilir. Boş yanıt da hata sayılır. |
| Anahtar yoksa OpenWeatherMap **devre dışı** sayılır | Uygulama anahtarsız da çalışır (yerel geliştirme, CI); gereksiz başarısız istek yapılmaz. Açılışta hangi sağlayıcıların etkin olduğu loglanır. |
| Bağlantı 3 sn, okuma 5 sn zaman aşımı | Zaman aşımı olmazsa yanıt vermeyen ana servis kullanıcıyı uzun süre bekletir ve yedeğe geçiş anlamsızlaşır. |
| Konum başına 30 dk önbellek; hatalar önbelleğe alınmaz | Hava tahmini dakikalar içinde değişmez. Ücretsiz plan sınırları korunur, sayfa hızlanır. Hata önbelleğe alınsaydı servis düzeldikten sonra 30 dk boyunca boş tahmin görünürdü. Yakın koordinatlar (~1 km) aynı kaydı paylaşır. Önbellek sınırlıdır (1000 konum). |
| Harici kütüphane yerine küçük, `Clock` ile çalışan bir önbellek | Tek ihtiyaç süreli saklama; bağımlılık eklemeden deterministik olarak test edilebiliyor. Birden fazla sunucuya çıkıldığında Redis gibi paylaşımlı bir önbelleğe geçilebilir. |
| API anahtarı istek adresinde olduğundan hata mesajlarına adres yazılmaz | Spring'in hata mesajları istek adresini içerebilir; anahtarın loglara sızması test ile engellendi. |
| Şehir arama için Open-Meteo Geocoding | Ücretsiz, anahtarsız, Türkçe sonuç verir ve ek bir gizli bilgi gerektirmez. |
| Konum `@Embeddable` bir `Location` kaydı (record), varsayılan İstanbul | Şehir adı ve koordinatlar birlikte anlamlıdır ve birlikte değişir. Mevcut kullanıcılar migration'daki varsayılanla geçerli bir konuma sahip olur. |
| Konum ve gübreleme için **iki ayrı migration** (V3, V4) | Her migration tek bir mantıksal değişiklik içerir; geçmişi okumak ve gerekirse geri almak kolaylaşır. |
| Gübreleme isteğe bağlı; dış mekânda yağmurlu ve ≥ 30 °C günlerde ertelenir, en fazla 7 gün | Her bitki gübre istemez. Yağmur gübreyi yıkar, aşırı sıcakta kök yanığı riski artar. Üst sınır, uzun yağmurlu dönemlerde gübrelemenin süresiz ertelenmesini önler. |
| Dış servis hatası API'de `503` | İstemci, kendi hatası (`4xx`) ile geçici bir dış sorunu ayırt edebilir; iç ayrıntılar yanıtta yer almaz. |

### Açık konular
- CI ve canlı ortam için OpenWeatherMap anahtarı Gün 13'te GitHub Secrets / Render ortam değişkeni olarak eklenecek.
- OpenWeatherMap'in ücretsiz tahmini 3 saatlik dilimlerle başladığından, gece geç saatte o günün tahmini bulunmayabilir; takvim bu günü hava durumu olmadan değerlendirir.
- HTTP seviyesindeki servis testleri Gün 7'de WireMock ile uygulama bağlamında genişletilecek.

## 21 Aralık 2026 – Gün 5: Bakım geçmişi, "Bugün" paneli, React arayüzü

Branch: `feature/react-ui`

### Yapılanlar
- `V5__bakim_gecmisi.sql`: `care_event` tablosu. "Suladım" / "Gübreledim" artık tarihçeye de yazılıyor; `GET /api/plants/{id}/history`.
- `TodayService` ve `GET /api/today`: bugün yapılacak işler (gecikenler önce), 3 gün içinde yaklaşanlar, günün havası.
  Bakım planları ile hava tahmini tek sorguda hesaplanıyor (`PlantService.overview`).
- `frontend/`: React 19 + TypeScript + Vite arayüzü. Sayfalar: Bugün, Bitkilerim, bitki ayrıntısı (bakım geçmişi),
  bitki formu, Ayarlar (şehir arama), giriş/kayıt. Mobilde alt menüye geçen duyarlı tasarım, bildirim mesajları,
  yükleniyor/boş/hata durumları, Selenium için `data-testid`'ler.
- Spring Boot arayüzü sunuyor: `SpaController` arayüz adreslerini `index.html`'e yönlendiriyor; `mvn package -Pfrontend`
  Node.js'i indirip arayüzü test ediyor, derliyor ve jar'a gömüyor.
- Thymeleaf sayfaları, form girişi ve ilgili sınıflar kaldırıldı; tek kimlik doğrulama yöntemi JWT.
- Arayüz için sıkı `Content-Security-Policy` ve güvenlik başlıkları eklendi.
- CI'a paralel "Frontend Unit Test" işi eklendi (tip denetimi, Vitest, üretim derlemesi); Integration Test her iki unit işine bağlı.
- Testler 95'ten 132'ye çıktı (63 backend unit, 44 entegrasyon, 25 arayüz), hepsi geçiyor.
- Gerçek PostgreSQL'de V5 uygulandı. Tarayıcıda uçtan uca denendi: giriş, bitki ekleme, Bugün panelinde geciken iş,
  "Suladım" / "Gübreledim", bakım geçmişi, sayfa adresini doğrudan açma, şehir arama, mobil görünüm.
  Konsolda hata (CSP ihlali dahil) yok. Denemede bulunan bir hata düzeltildi: mobilde alt menü üst bara hapsoluyordu
  (`backdrop-filter`, `position: fixed` öğeler için yeni bir kapsayıcı oluşturuyor).

### Kararlar
| Karar | Neden |
|---|---|
| Bakım geçmişi ayrı tablo (`care_event`), `plant.last_watered` korunuyor | Plan hesabı için son tarih hızlı ve basit kalır; geçmiş ise denetim ve görselleştirme için ayrı tutulur. Tek bir sorgu ile son 50 kayıt okunur. |
| Aynı gün aynı işlem bir kez kaydedilir (uygulama kontrolü + veritabanı `UNIQUE` kısıtı) | Butona iki kez basmak geçmişi kirletmez. Kısıt, uygulama kontrolünü atlayan bir hataya karşı son savunma hattıdır. |
| "Bugün" mantığı ayrı bir `TodayService`'te; tarihleri yine zamanlayıcılar hesaplıyor | Bakım kuralları tek yerde kalır; panel yalnızca gruplar ve sıralar. Servis, sahte `PlantService` ile hızlı unit test edilir. |
| "Gecikti" yalnızca daha önce yapılmış ve süresi geçmiş işler için | Hiç gübrelenmemiş yeni bir bitki "gecikmiş" değildir; kullanıcıyı yanlış uyarmamak için ayrıldı. |
| React, ayrı bir sunucu yerine Spring Boot jar'ının içinden sunuluyor | Tek imaj, tek adres: CORS gerekmez, deploy basitleşir, E2E testleri tek uygulamayı başlatır. Geliştirmede Vite'ın hızlı yenilemesi proxy ile korunur. |
| Arayüz kütüphanesi olarak yalnızca React Router ve ikon seti; tasarım sistemi kendi CSS değişkenlerimiz | Bağımlılık az, paket küçük (~94 KB gzip). Renkler ve aralıklar tek dosyada, tutarlı. |
| Thymeleaf ve form girişi tamamen kaldırıldı | İki ayrı kimlik doğrulama yolu (oturum + JWT) saldırı yüzeyini ve bakım yükünü artırıyordu. Çerez kullanılmadığından CSRF riski de ortadan kalktı. |
| Token tarayıcıda `localStorage`'da, süresi istemcide de kontrol ediliyor; sıkı CSP | Durumsuz API ile en sade çözüm. XSS riski CSP (`script-src 'self'`) ve React'in otomatik kaçışıyla azaltıldı; 401'de oturum hemen kapatılıyor. |
| SPA yönlendirmesinde açık adres listesi (`/bitkiler/**` vb.) | Her bilinmeyen adresi `index.html`'e yönlendirmek, olmayan dosyalarda da 200 döndürüp hataları gizlerdi. |
| Arayüz derlemesi Maven profiline (`-Pfrontend`) bağlı | Backend testleri Node.js olmadan da çalışır; tek komutla tam jar üretmek ise Docker/deploy aşamasına hazır. |
| Frontend testleri ayrı, paralel bir CI işi | Unit Test aşaması iki dili de kapsar; biri kırmızıysa Integration Test ve sonrası çalışmaz. Paralel çalıştığı için pipeline uzamaz. |

### Açık konular
- Branch korumasındaki zorunlu kontrollere "Frontend Unit Test" de eklenecek (Gün 13).
- Arayüz test kapsamı Gün 6'da JaCoCo ile birlikte raporlanacak (Vitest coverage).
- Selenium testleri (Gün 8–9) arayüzdeki `data-testid`'leri kullanacak.

## 21 Aralık 2026 – Gün 5b (1/4): Bitki kataloğu ve görsel tasarım

Gün 5 incelemesinde uygulamanın kullanıcı tarafı yetersiz bulundu. Plan önündeki zaman kullanılarak dört ek parça kararlaştırıldı:
(1) bitki kataloğu + canlı tasarım, (2) hava uyarıları + mevsime göre sulama, (3) notlar, sağlık durumu, fotoğraf,
(4) takvim + istatistik. Her parça sonunda gözden geçirilir.

### Yapılanlar
- `V6__bitki_katalogu.sql`: 32 türlük katalog (sulama/gübreleme aralığı, ışık, zorluk, evcil hayvan zehirliliği, iç/dış mekân, ipucu); `GET /api/species`.
- `V7__bitki_tur_baglantisi.sql`: bitki isteğe bağlı olarak katalogdaki türe bağlanır; olmayan tür alan hatasıyla `400` alır.
- Formda katalogdan arama ve seçme; seçilen türün önerilen değerleri doldurulur, kullanıcının yazdığı ad korunur.
- Kategori başına el çizimi SVG illüstrasyonlar ve renkler; bitki kartlarında ışık ve zehirlilik rozetleri; ayrıntı sayfasında "Bakım bilgisi" kartı.
- Karanlık tema (tercih saklanır), giriş animasyonları.
- Testler 143'e çıktı (64 backend unit, 48 entegrasyon, 31 arayüz). Gerçek PostgreSQL'de V6–V7 uygulandı; tarayıcıda katalogdan seçme, kartlar ve karanlık tema denendi.

### Kararlar
| Karar | Neden |
|---|---|
| Katalog veritabanında, migration ile yüklenen salt okunur tablo | Tek doğruluk kaynağı; bitkiler yabancı anahtarla bağlanır, veritabanı tutarlılığı korur. Kod değişmeden yeni tür eklenebilir (yeni migration). |
| Katalog bağlantısı isteğe bağlı; serbest tür adı korunuyor | Katalogda olmayan bitkiler de eklenebilmeli; eski kayıtlar bozulmaz. |
| Önerilen değerler forma doldurulur ama değiştirilebilir | Katalog bir başlangıç noktasıdır; her evin ışığı ve iklimi farklıdır. |
| Evcil hayvan zehirliliği ASPCA listesine dayanıyor | Güvenlikle ilgili bir bilgi kaynaksız verilmemeli. |
| İllüstrasyonlar kodda SVG; fotoğraf/dış görsel yok | Telif sorunu yok, CSP ile uyumlu (`img-src 'self'`), hafif ve temaya göre uyumlu. |
| Türkçe sıralama Java `Collator` ile | Veritabanının sıralama ayarına bağlı kalmadan "Ç, Ş, Ü" doğru yerde olur (testle doğrulandı). |
| Karanlık tema CSS değişkenleriyle; marka renkleri sabit | Bileşen stilleri tek bir yerden iki temaya uyar; yeşil zemin + beyaz yazı her iki temada okunur. |

## 21 Aralık 2026 – Gün 5b (2/4): Hava uyarıları ve mevsime göre sulama

### Yapılanlar
- Hava verisine en düşük sıcaklık ve en yüksek rüzgâr eklendi (OpenWeatherMap'te m/sn → km/s çevrimi; Open-Meteo'da yeni alanlar).
- `WeatherAlertService`: önümüzdeki 4 gün için don, kavurucu sıcak, fırtına ve sağanak uyarıları; etkilenen dış mekân bitkileriyle birlikte.
- `Season`: mevsime göre sulama aralığı (kış ×1,5, yaz ×0,8); sulama nedeni "Kış dönemi: sulama aralığı 2 yerine 3 gün" gibi açıklanır.
- `/api/today` yanıtına `season` ve `alerts` eklendi. Arayüzde renkli uyarı kartları, mevsim rozeti, tahminde en düşük sıcaklık ve rüzgâr.
- Entegrasyon testlerinde saat sabitlendi; JWT süre doğrulaması da uygulamanın `Clock`'unu kullanır hâle getirildi.
- Testler 176'ya çıktı (94 backend unit, 49 entegrasyon, 33 arayüz). Tarayıcıda gerçek Ankara tahminiyle (gece -2 °C) don uyarısı görüldü.

### Kararlar
| Karar | Neden |
|---|---|
| Uyarılar yalnızca dış mekânda bitkisi olan kullanıcıya | İç mekân bitkileri dondan, fırtınadan etkilenmez; gereksiz uyarı kullanıcıyı uyarılara duyarsızlaştırır. |
| Her uyarı türü için yalnızca en erken gün | Kullanıcının ilk hazırlanması gereken an önemli; aynı uyarıyı 4 kez göstermek kalabalık yaratır. |
| Eşikler sabit, iki seviyeli (uyarı/tehlike) | Basit, açıklanabilir ve testle sınırları doğrulanabilir. Eşikler `MIMARI.md`'de tabloyla belgelendi. |
| Mevsim katsayısı enlemle birlikte hesaplanıyor | Güney yarım kürede mevsimler terstir; uygulama şehir seçimine izin verdiği için gerekli. |
| Eksik hava alanları `null`, sıfır değil | Rüzgârı bilinmeyen gün "0 km/s" sayılırsa yanlış güven verir; `0 °C` sayılırsa yanlış don uyarısı üretir. |
| Entegrasyon testlerinde sabit saat | Mevsim kuralı sonuçları tarihe bağladı; testler aralıkta geçip yazın kırılmamalı (CLAUDE.md kural 4). |
| Token süresi uygulamanın saatiyle doğrulanıyor | Üretim ve doğrulama aynı saati kullanmalı; ayrıca testte saat sabitlenince token'lar geçerli kalır. |
| Sıradaki ek: Yönetici rolü (Gün 5c) | Projeyi zenginleştirmek ve yetkilendirmeyi (rol tabanlı erişim) test edebilmek için kararlaştırıldı. |

### Ek: Anlık hava (aynı gün)
Telefonla karşılaştırmada Ankara için farklı değer görüldü. İnceleme: uygulamanın verisi Open-Meteo ile birebir aynı,
bağımsız MET Norway tahminiyle 1–2 °C içinde. Farkın asıl nedeni gösterilen değerdi: telefon **şu anki** sıcaklığı
(-0,4 °C), uygulama günün **en yüksek** sıcaklığını (8 °C) büyük yazıyordu.

| Karar | Neden |
|---|---|
| Büyük rakam anlık sıcaklık; altında hissedilen ve günlük en yüksek/en düşük | Kullanıcının alışık olduğu gösterim; telefonla karşılaştırınca kafa karışıklığı olmaz. |
| Bakım kuralları günlük değerlerle çalışmaya devam ediyor | Sulama ve don kararları anlık değil, günün tamamına göre verilmeli. |
| Anlık hava 10 dk, tahmin 30 dk önbellekte | Anlık değer daha hızlı değişir; ücretsiz kullanım sınırları yine korunur. |
| Anlık hava alınamazsa günlük en yüksek gösterilir | Hava servisi kısmen çalışmasa da panel boş kalmaz. |
| Don uyarısında "gece" yerine "en düşük ... (genellikle sabaha karşı)" | Günün en düşük sıcaklığı çoğunlukla sabaha karşıdır; öğleden sonra "bu gece" yanıltıcıydı. |

## 21 Aralık 2026 – Gün 5b (3/4): Notlar, sağlık durumu ve fotoğraf

### Yapılanlar
- `V8__notlar_saglik_fotograf.sql`: bitkiye sağlık durumu ve fotoğraf sürümü; `plant_note` ve `plant_photo` tabloları.
- `PlantJournalService` ve `/api/plants/{id}/notes|health|photo` uçları; tümü sahiplik denetimli.
- Arayüz: ayrıntı sayfasında fotoğraf ekleme/değiştirme/kaldırma, sağlık seçici, not defteri (isteğe bağlı durum bildirimiyle);
  kartlarda fotoğraf ve sağlık rozeti; Bugün panelinde "İlgi bekleyen bitkiler".
- Testler 210'a çıktı (105 backend unit, 63 entegrasyon, 42 arayüz). Gerçek PostgreSQL'de V8 uygulandı; tarayıcıda fotoğraf
  yükleme, not + durum ve Bugün paneli denendi. Denemede fotoğrafın kart alanından taşması fark edilip düzeltildi.

### Kararlar
| Karar | Neden |
|---|---|
| Fotoğraf veritabanında | Render gibi platformlarda dosya sistemi her dağıtımda sıfırlanır; ayrı depolama servisi (S3 vb.) bu proje için gereksiz karmaşıklık. Bitki başına tek ve en fazla 2 MB olduğundan boyut sorun değil. |
| Biçim içerikten (sihirli sayı) belirleniyor | İstemcinin bildirdiği `Content-Type` güvenilmez; SVG/HTML yüklenip aynı kökenden sunulursa betik çalıştırabilir. |
| Büyük fotoğraflar tarayıcıda küçültülüyor | Telefon fotoğrafları genelde 3–6 MB; kullanıcıdan küçültmesini istemek yerine 1600 piksele indirilip yükleniyor. |
| Fotoğraf `blob:` adresiyle gösteriliyor | `<img src>` yetki başlığı gönderemez; token'ı adrese koymak (sorgu parametresi) loglara sızar. |
| Sağlık durumu bitki formundan değiştirilemez (salt okunur alan) | Durum değişikliği bilinçli bir işlem olmalı ve günlükte izlenebilmeli; form kaydedilirken yanlışlıkla sıfırlanmamalı. |
| Not ile birlikte durum bildirilebiliyor | "Neden hasta?" sorusunun cevabı durumla aynı yerde kalır; zamanla bitkinin sağlık geçmişi oluşur. |

## 21 Aralık 2026 – Gün 5b (4/4): Takvim ve istatistik

### Yapılanlar
- `CalendarService` + `GET /api/calendar`: ayın yapılmış, planlanmış ve geciken bakımları.
- `StatisticsService` + `GET /api/stats`: dönem özeti, zamanında sulama oranı, 12 haftalık etkinlik, sağlık dağılımı, bitki bazında tablo.
- Arayüz: menüye Takvim ve İstatistik eklendi. Takvim sayfasında ay ızgarası, aylar arası gezinme ve gün ayrıntısı;
  İstatistik sayfasında dönem seçici (1 hafta – 1 yıl), özet kutuları, haftalık grafik (ipucu ve tablo görünümüyle), sağlık
  dağılımı ve bitki tablosu.
- Testler 240'a çıktı (115 backend unit, 73 entegrasyon, 52 arayüz). Tarayıcıda koyu temada denendi; ayrıntı listesindeki
  simge boyutu ve "yapıldı" etiketinin kontrastı düzeltildi.
- Böylece Gün 5b'nin dört parçası tamamlandı.

### Kararlar
| Karar | Neden |
|---|---|
| Gelecek tarihler planın aralıkla tekrarı, her adımda o tarihin mevsimiyle | Hava tahmini en fazla birkaç gün; daha ötesi için bilinen tek bilgi aralık ve mevsim. Arayüz bunun tahmin olduğunu yazar. |
| Geciken bakım geçmiş tarihine değil bugüne yazılır | Kullanıcının yapması gereken iş bugün; geçmiş güne yazılırsa gözden kaçar. |
| Takvim ±12 ayla sınırlı | Sınırsız ileri tarih istemek gereksiz hesap yükü ve anlamsız tahmin üretir. |
| "Zamanında" için 1 gün tolerans | Yağmur nedeniyle bilerek ertelenen sulama gecikme sayılmamalı. |
| Değerlendirilecek kayıt yoksa oran boş (0 değil) | %0 "hep geç kaldın" demektir; yeni kullanıcı için yanıltıcı olur. |
| Grafik kütüphanesi yerine HTML/CSS sütunlar | Tek grafik için bağımlılık eklemeye değmez; CSP'ye takılmaz, temayla birlikte değişir, test edilmesi kolay. |
| Grafik renkleri doğrulama betiğiyle denetlendi | Renk körlüğünde ayırt edilebilirlik ve kontrast göz kararı değil hesapla kontrol edildi; koyu tema için ayrı tonlar seçildi. |

## 21 Aralık 2026 – Gün 5c: Roller, üç sütunlu giriş ve üç adımlı kayıt

### Yapılanlar
- `V9`: `app_user.role` ve katalog için numara dizisi. `V10`: Bahçıvan rolü. (V9 uygulanmış olduğu için değiştirilmedi;
  rol kısıtı yeni migration'la genişletildi.)
- `RoleAccess`: `/api/admin/**` yalnızca yönetici, `/api/catalog/**` yalnızca bahçıvan. `AdminAccounts`: ilk yönetici
  `YESILIM_ADMIN_EMAILS` ortam değişkeninden.
- Yönetici: genel özet, kullanıcı listesi, rol atama (`AdminService`). Bahçıvan: katalog ekleme/düzenleme/silme
  (`CatalogService`); katalog yanıtı artık ETag'li.
- Arayüz: Yönetim sayfası (Genel bakış, Kullanıcılar), bahçıvan için Bitki kataloğu sayfası, üst barda role göre simge;
  üç sütunlu giriş/kayıt düzeni (tanıtım, form, roller); kayıt üç adımlı (hesap → şehir → ilk bitki, son ikisi atlanabilir).
  Şehir arama Ayarlar ile kayıt arasında ortak bileşene (`CitySearch`) çıkarıldı.
- Testler 284'e çıktı (129 backend unit, 92 entegrasyon, 63 arayüz). Gerçek PostgreSQL'de V9 ve V10 uygulandı.
  Tarayıcıda yönetim sayfası, rol atama, bahçıvanın katalog sayfası ve üç adımlı kayıt denendi. Denemede yönetim
  sekmelerinin alt sayfadayken yanlış adrese gittiği fark edildi ve testle birlikte düzeltildi.

### Kararlar
| Karar | Neden |
|---|---|
| Üç rol: Kullanıcı, Bahçıvan, Yönetici | Kullanıcının önerisi: yönetici bitkiden anlamayabilir. Katalog bitki bilgisi gerektirir; yönetimin işi hesaplar ve rollerdir. Görev ayrılığı, birinin hatası veya ele geçirilmesi durumunda etkiyi de sınırlar. |
| Rol token'da değil, istek anında veritabanında | Yetkisi alınan kişinin 8 saat boyunca yetkili kalması kabul edilemez. Ek sorgu yalnızca yönetici/bahçıvan uçlarında. |
| İlk yönetici ortam değişkeninden | Migration'a e-posta yazmak kişisel veriyi repoya koyar; kayıt ekranında "yönetici ol" seçeneği güvenlik açığı olur. |
| Yönetici kendi rolünü değiştiremez | Sistemin yöneticisiz kalmasını tek kuralla önler; "son yönetici" sayımına gerek kalmaz. |
| Bitkisi olan tür silinemez (409) | Kullanıcı bitkilerinin bağlantısı kopmasın; tür düzenlenebilir. |
| Tek giriş formu (rol seçimi yok) | Yetkiyi hesabın rolü belirler; girişte rol seçtirmek güvenlik sağlamaz, yalnızca adım ekler. Rollerin ne yaptığı giriş sayfasının üçüncü sütununda anlatılır. |
| Kayıtta hesap 1. adımda açılır, oturum son adımda | Şehir arama ve katalog token ister. Oturum son adımda açılır ki "yalnızca misafir" yönlendirmesi sihirbazı yarıda kesmesin. |

## 21 Aralık 2026 – Gün 5d: Görünüm yenileme, "Bahçıvana sor", ayrı paneller ve girişte rol seçimi

### Yapılanlar
- **Görünüm:** krem zemin ve kiremit vurgu; Bugün sayfasında birbiriyle çelişen mesajların kaldırılması, bitki kartları ve su
  çubuğu, 7 günlük haftalık plan, "Hepsini yaptım"; Bitkilerim'de filtre, sıralama ve liste görünümü.
- **Bahçıvana sor:** `V11` (`plant_question`), `com.yesilim.advice` paketi, kullanıcı ve bahçıvan uçları. Kullanıcı sorar,
  bahçıvan teşhis ve isteğe bağlı sulama aralığı yazar, kullanıcı öneriyi uygular; yanıt gelince bildirim çıkar.
- **Ayrı paneller:** `/bahcivan` (gelen sorular, resimli katalog) ve `/yonetim` (genel bakış, kullanıcılar), role özel renkler.
  `/katalog` adresi `/bahcivan/katalog` oldu. Yönetici özetine soru sayıları ve ortalama yanıt süresi eklendi.
- **Girişte rol seçimi:** Kullanıcı / Bahçıvan / Yönetici.
- Testler 340'a çıktı (134 backend unit, 101 entegrasyon, 105 arayüz). V11 gerçek PostgreSQL'de uygulandı; soru → yanıt →
  bildirim → uygulama akışı tarayıcıda baştan sona denendi.
- Tarayıcı denemesinde bulunup düzeltilenler: girişten sonra istenen sayfanın kaybolması, çıkıştan sonra giren kişinin
  öncekinin sayfasına düşmesi, fotoğrafın soru formunu kaplaması, katalogda çakışan stil adı.

### Kararlar
| Karar | Neden |
|---|---|
| Ayrı paneller, ortak hesap | Her rolün işi farklı; aynı menüde karışıyordu. Hesap ortak kaldı, çünkü bahçıvanın ve yöneticinin de kendi bitkileri olabilir. |
| Öneri kendiliğinden uygulanmaz | Bitkinin sahibi kullanıcıdır; planı başkasının değiştirmesi beklenmedik olur. |
| Bitki başına tek açık soru | Aynı sorunun tekrar gönderilip bahçıvanın listesini doldurmasını önler. |
| Bahçıvan fotoğrafa bitki değil soru adresinden erişir | Yetki "soru sorulmuş bitki" ile sınırlı kalır; bahçıvan diğer bitkileri göremez. |
| Girişte rol seçimi eklendi (5c'deki "rol seçimi yok" kararı değişti) | Kullanıcının isteği: kimin nereden gireceği baştan görünsün. Güvenlik gerekçesi korunuyor: seçim yetki vermez, yalnızca açılacak sayfayı belirler ve bu testle denetlenir. |
| Arayüz testlerinde süre sınırı 15 sn | Form testleri tek başına 2 sn sürüyor, bütün dosyalar aynı anda çalışınca yavaş makinede 5 sn'yi aşabiliyor. |
| Yeni özellik eklenmeyecek | Kalan süre projenin asıl konusuna ayrıldı: test otomasyonu, AI ajan ve deploy (Gün 6–14). |

### Ek: Konum seçimi (aynı gün)
Kullanıcının fark ettiği sorun: şehir seçmeyen herkes sessizce İstanbul sayılıyordu; başka şehirdeki kullanıcı yanlış havaya
göre öneri alıyor ve bunu fark etmiyordu.

- `V12`: `app_user.location_chosen`. `GET /api/cities/nearest` ve `NearestProvince` (81 il merkezi).
- Arayüz: Bugün sayfasında şehir seçilmediyse uyarı ("Konumumu bul", "Şehir ara", "İstanbul doğru"); kayıt ve Ayarlar'da
  "Konumumu bul"; kayıtta şehir seçilmezse düğme "Şimdilik atla" oldu. Yönetici kullanıcılar tablosunda açıklama yazısının
  son satıra binmesi düzeltildi.
- Testler 358'e çıktı (143 backend unit, 104 entegrasyon, 111 arayüz). V12 gerçek PostgreSQL'de uygulandı; tarayıcıda uyarı
  (masaüstü ve telefon), konumdan il bulma ve Ayarlar denendi. Tarayıcı panelinde gerçek konum olmadığından konum test için
  taklit edildi.

| Karar | Neden |
|---|---|
| Varsayılan şehir korunuyor ama söyleniyor | Şehir zorunlu olursa kayıt uzar; sessiz varsayılan ise yanlış öneriye yol açar. Uyarı ikisinin ortası. |
| İl adı uygulamanın içinden | Open-Meteo koordinattan ad vermiyor; dış servis kullanıcının konumunu üçüncü tarafa gönderir. 81 il sabit listedir, sonuç deterministik ve test edilebilir. |
| Koordinat ~1 km'ye yuvarlanıyor | Hava tahmini için yeterli; kullanıcının tam yeri sunucuya gitmez. |
| Konum yalnızca düğmeyle isteniyor | Sayfa açılır açılmaz izin istemek kullanıcıyı rahatsız eder ve çoğu zaman reddedilir. |
| Mevcut kullanıcılarda şehri İstanbul olmayanlar "seçmiş" sayıldı | Onlar zaten şehir seçmiş; uyarıyı yalnızca gerçekten varsayılanda kalanlar görür. |

## 22 Aralık 2026 – Gün 5 gözden geçirme: giriş denemesi sınırı ve test çıktısı

Gün 6'ya geçmeden önce Gün 5'in tamamı gözden geçirildi: 358 testin hepsi yeşil, plandaki işler tamam, kodda unutulmuş
hata ayıklama satırı veya gizli bilgi yok. Bulunan eksikler:

- **Giriş denemesi sınırı yoktu.** Bir e-posta için sınırsız şifre denenebiliyordu (kaba kuvvet saldırısı).
  `LoginAttemptGuard` eklendi: 15 dakika içinde 5 hatalı denemeden sonra giriş 15 dakika kapanır; yanıt
  `429 Too Many Requests`, `Retry-After` başlığı ve Türkçe açıklamadır. Arayüz sunucunun mesajını zaten gösterdiği için
  arayüzde değişiklik gerekmedi.
- **Test çıktısında Türkçe harfler bozuk görünüyordu** ("ula?lamad?"). Sebep: sistem dili en-GB olduğundan Java, çıktı
  bir dosyaya veya başka bir programa yönlendirildiğinde Windows-1252 kullanıyor ve ş, ı gibi harfleri yazamıyordu.
  `backend/.mvn/jvm.config` ile Maven'ın çıktısı UTF-8'e sabitlendi. (Çıktıdaki iki `ERROR` satırı beklenen davranıştır:
  "iki hava servisi de çökerse" senaryosunu deneyen testten gelir.)
- Testler 372'ye çıktı (156 backend unit, 105 entegrasyon, 111 arayüz).
- Ertelenenler: arayüzün tek 400 KB'lık dosya olması Gün 13'e (deploy) bırakıldı. 33 commit'lik dalın 2–3 PR'a bölünmesi
  GitHub'a gönderirken yapılacak.

| Karar | Neden |
|---|---|
| Sayaç e-postaya göre, IP'ye göre değil | Canlı ortamda (Render) uygulama bir vekil sunucunun arkasında çalışır; gerçek IP ancak `X-Forwarded-For` başlığından okunabilir ve bu başlık istemci tarafından taklit edilebilir. E-posta ise saldırının hedefidir. |
| Kilit sürerken doğru şifre de reddedilir | Aksi hâlde saldırgan denemeye devam eder ve doğru şifreyi bulduğunu yanıttan anlar. |
| Kayıtsız e-postalar da sayılır | Yalnızca kayıtlı hesaplar kilitlenseydi, kilit mesajı e-postanın kayıtlı olduğunu ele verirdi. |
| Kilit kısa (15 dk) | Saldırgan bir kullanıcıyı bilerek kilitleyebilir (hizmet engelleme). Kısa süre bu zararı sınırlarken saatte en fazla ~20 denemeye izin verir; bu, şifre tahminini pratikte imkânsız kılar. |
| Sayaçlar bellekte | Uygulama tek sunucuda çalışır; veritabanı tablosu veya Redis gereksiz karmaşıklık olurdu. Sunucu yeniden başlarsa sayaçlar sıfırlanır; bu kabul edilebilir. Bellek şişmesin diye süresi dolan kayıtlar temizlenir. |
| Zaman `Clock` ile | Kilit süresi testlerde saati ileri sararak beklemeden denenir (kural 4: testler deterministik). |

## 22–23 Aralık 2026 – Gün 5e: Gözden geçirme sonrası düzeltmeler ve kullanıcının istekleri

Gün 5 gözden geçirmesinin ardından uygulama kullanıcı gözüyle ve bir arayüz geliştiricisi gözüyle yeniden incelendi.
Bulunan sorunlar düzeltildi; kullanıcının açıkça istediği iki ek (genişletilmiş katalog, hesap ayarları) yapıldı.
Gün 5d'deki "yeni özellik eklenmeyecek" kararı bu iki istek için bilerek esnetildi; ikisi de mevcut yapının üzerine
kuruldu, yeni dış bağımlılık getirmedi.

### Yapılanlar

- **Hata yanıtları:** Bozuk JSON, yanlış alan tipi, sayısal olmayan yol/sorgu parametresi, eksik parametre,
  desteklenmeyen metot ve JSON olmayan gövde artık Spring'in varsayılan sayfası yerine Türkçe RFC 7807 yanıtı alıyor
  (`400`, `405`, `415`). Ayrıştırıcının iç ayrıntıları (sınıf adları, satır/sütun) yanıta sızmıyor. `ApiErrorsIT`.
- **Tam rol ayrımı:** Yönetici ve bahçıvan artık kullanıcı uçlarını (bitkiler, bugün, takvim, istatistik, konum,
  sorular) kullanamıyor (`403`); her rolün yalnızca kendi paneli var. Panellerdeki "Bitkilerime geç" kaldırıldı;
  girişten sonra ve adres elle yazıldığında kişi kendi rolünün sayfasına yönlendiriliyor. Yönetici, bitkisi olan bir
  kullanıcının rolünü değiştirirken onay isteniyor. `RoleSeparationIT`.
- **Hava ve bitkiler bölümü:** Bugün sayfasında hava bilgisi tek bölümde toplandı: günün havası, şehir bilgisi,
  uyarılar ve "bu hafta hava hangi bitkiyi nasıl etkiliyor" listesi (yağmurda erteleme, sıcakta öne çekme, mevsim).
  Bunun için sulama planı artık nedenini de döndürüyor (`cause`: `NORMAL`, `OVERDUE`, `HEAT`, `RAIN`, `SEASON`).
  Bitki kartlarında hava etkisi ("Yağmur: ertelendi") gösteriliyor; haftalık plana açıklama eklendi. Şehir seçilmediyse
  çıkan uyarı tek satıra indi ("Evet, İstanbul'dayım"; Türkçe ek, şehrin son ünlüsüne göre seçiliyor).
- **Katalog 32'den 119 türe çıktı (`V13`).** Her türün kendine özgü çizimi var: fotoğraf yerine, tür başına bir
  "tarif" (`plantArt/looks.ts`: yaprak biçimi, renk, desen, çiçek, meyve, saksı) tek bir çizim motoruyla
  (`plantArt/draw.tsx`) SVG'ye dönüştürülüyor. Tarifi olmayan tür (bahçıvanın sonradan eklediği) kategorisinin
  çizimini, adından türetilen renk ve saksıyla alıyor.
- **Hesap ayarları:** Her rol adını ve şifresini değiştirebiliyor (`PUT /api/me/name`, `PUT /api/me/password`).
  Kullanıcıda Ayarlar sayfası, bahçıvan ve yönetici panellerinde "Hesabım" sayfası. Ayarlar sayfası diğer sayfalarla aynı
  genişliğe getirildi; telefonda da üst barda ayarlar düğmesi görünüyor. `ProfileApiIT`.
- **Bitki ayrıntısında tek sağlık seçici:** Sağlık durumu önceden hem üstteki seçiciden hem not formundan
  değiştirilebiliyordu. Artık tek yer üstteki seçici; yeni not, yazıldığı andaki durumla otomatik etiketleniyor.
- **İstatistik grafiği seçilen dönemi gösteriyor:** Önceden dönem ne olursa olsun "son 12 hafta" çiziliyordu.
  Artık 1 hafta ve 1 ay günlük, 3 ay haftalık, 1 yıl aylık sütunlarla çiziliyor (`activityUnit`, `activity`).
- **Konum izni mesajı:** İzin reddedilince tarayıcı bir daha sormuyor; mesaj artık iznin nereden geri açılacağını
  da söylüyor.
- Küçük düzeltmeler: bitki ayrıntısındaki simge hatası, dar ekranda dönem seçicinin ve iş satırının taşması.
- Testler 431'e çıktı (166 backend unit, 133 entegrasyon, 132 arayüz). Değişiklikler tarayıcıda masaüstü ve telefon
  boyutunda, üç rolle denendi.

### Kararlar

| Karar | Neden |
|---|---|
| Roller tamamen ayrı (5d'deki "ayrı paneller, ortak hesap" kararı değişti) | Kullanıcının isteği. Bir yönetici kullanıcı sayfalarına geçebildiğinde kimin hangi yetkiyle ne yaptığı belirsizleşiyordu. Görev ayrılığı ilkesine de daha uygun. Ayrım sunucuda uygulanır; arayüzdeki yönlendirme yalnızca kolaylıktır |
| Bitkisi olan kullanıcının rolü onayla değişir | Bahçıvan veya yönetici olunca kullanıcı uçlarına erişemez; bitkileri silinmez ama görünmez olur. Yönetici bunu bilerek yapmalı |
| Ayrıştırıcı hata ayrıntısı yanıta yazılmaz | Sınıf ve alan adları saldırgana uygulamanın içini anlatır; kullanıcıya yararı yoktur |
| Planın nedeni sunucudan gelir (`cause`) | Arayüz nedeni metinden çıkarmaya çalışsaydı metin değiştiğinde bozulurdu. Neden, kuralı uygulayan kodun bildiği bir bilgidir |
| Bitki görseli fotoğraf değil, kodla çizim | Fotoğraflar telif ve lisans sorunu getirir, boyut büyür, dış adrese bağımlılık CSP'yi gevşetmeyi gerektirir. Çizim yerel, hafif ve her temada tutarlı. Benzersizlik bir testle denetleniyor: hiçbir iki tür aynı tarifi paylaşamaz |
| Evcil hayvana zehirliliği kesin olmayan türler "zehirli" işaretlendi | Yanlış "zararsız" bilgisi bir hayvana zarar verebilir; yanlış "zehirli" yalnızca fazladan dikkat ister. Migration'ın başında belirtildi |
| Konum yalnızca Kullanıcı'da; ad ve şifre her rolde | Konum hava tahmini ve bakım planı içindir, bitkisi olmayan rollerin işine yaramaz. Ad ve şifre ise her hesabın kendisidir |
| Şifre değiştirirken mevcut şifre istenir ve yanlış denemeler giriş kilidine sayılır | Açık unutulmuş bir oturumu ele geçiren kişi şifreyi değiştirip hesabı kalıcı olarak alamasın; mevcut şifreyi tahmin etmeye çalışırsa girişteki gibi 15 dakika kilitlenir |
| Grafik birimi döneme göre seçilir | 365 günlük sütun okunamaz, 7 günü hafta olarak göstermek tek sütun verir. Başta ve sonda yarım kalan hafta/ay yalnızca dönem içindeki günleriyle sayılır; böylece sütunların toplamı özet sayılarına eşittir |
| Not formundaki sağlık seçimi kaldırıldı | Aynı bilginin iki yerden değiştirilmesi kafa karıştırıyordu ("hangisi geçerli?"). Notun durumla etiketlenmesi korunarak günlükteki bilgi kaybolmadı |

### Açık konular

- **Şifre değişince açık oturumlar kapanmıyor.** Eski token süresi dolana kadar (en fazla 8 saat) geçerli kalıyor.
  Çözümü token'a sürüm numarası eklemek ve her istekte veritabanıyla karşılaştırmak; şimdilik bilinen sınır olarak
  bırakıldı.
- `V13` henüz gerçek PostgreSQL'de uygulanmadı (Docker Desktop açılmıyor; yalnızca H2'de doğrulandı). Docker
  düzeltilince Gün 7'den önce denenecek.

## 24 Aralık 2026 – Gün 5 son kontrol

Gün 5 commit'lendikten sonra uygulama üç rolle, masaüstü, tablet ve telefon genişliğinde baştan sona gezildi.

### Bulunan ve düzeltilenler

- **Üst bar tablet genişliğinde taşıyordu (hata).** 761–1000 piksel arasında ayarlar, tema ve çıkış düğmeleri ekranın
  dışına kayıyor, 1000–1100 arasında ad "A…" diye kısalıyordu. Artık 1100 pikselin altında ad gizleniyor (Ayarlar'da
  görünür), 761–1000 arasında menü yalnızca simgelerden oluşuyor; etiket ekran okuyucu ve fare ipucu için kalıyor.
- **Telefonda İstatistik sayfası 12 piksel yana kayıyordu (hata).** Tek sütunlu ızgara `1fr` ile tanımlıydı; bu, içerik
  (bitki tablosu) kadar genişlemesine izin verir. `minmax(0, 1fr)` yapıldı; tablo kendi içinde kayıyor. Aynı tuzak
  bitki ayrıntısı, Ayarlar ve bahçıvan yanıt sayfasının ızgaralarında da kapatıldı.
- **Ayarlar:** Şehir hiç seçilmemişse gösterilen şehrin varsayılan olduğu yazıyor.
- **Yönetici → Kullanıcılar:** Bahçıvan ve yöneticinin şehri yerine "—" görünüyor; konum yalnızca Kullanıcı rolündedir.
- **Olmayan API adresi ve desteklenmeyen metot:** Spring'in İngilizce varsayılan gövdesi yerine diğer hatalar gibi
  Türkçe RFC 7807 yanıtı dönüyor (`RoutingExceptionHandler`); `405`'te izin verilen metotlar `Allow` başlığında.
- **Hava açıklaması:** Yağmurun sulamayı ancak günde 5 mm ve üstünde ertelediği yazıyor. Önceden yağmur simgesi olan
  günde dış mekân bitkisinin sulandığını gören kullanıcı bunu hata sanabilirdi.
- Testler 434'e çıktı (166 backend unit, 134 entegrasyon, 134 arayüz).

### Kararlar

| Karar | Neden |
|---|---|
| Tablette menü simgeye iner, alt menüye geçilmez | Alt menü telefon içindir; tablet ve küçük dizüstünde üst barın yerinde kalması alışılmış düzeni korur. Simgelerin adı fare ipucunda ve ekran okuyucuda kalır |
| 404/405 için ayrı, en düşük öncelikli bir advice | Bu hatalar controller seçilmeden oluşur; `ApiExceptionHandler` yalnızca REST controller'lara bağlı olduğu için onları göremez. Genel advice'ı ayrı tutmak, controller hatalarının davranışını değiştirmez |


## 24 Aralık 2026 – Gün 6: Unit testlerin tamamlanması, kapsam eşiği ve Checkstyle

Branch: `feature/kalite-kapisi`

### Yapılanlar

- **JaCoCo eklendi, iki kapıyla.** Unit Test aşamasında iş mantığının unit kapsamı, Integration Test aşamasında unit +
  entegrasyon birleşik kapsamı ölçülüyor; ikisinde de satır kapsamı %80'in altındaysa derleme kırılıyor.
- **Başlangıç ölçümü:** İş mantığının unit kapsamı %68,8'di. Hiç unit testi olmayan sınıflar vardı: `AdviceService`
  ("Bahçıvana sor"), `PlantJournalService` (not ve fotoğraf), `RoleAccess` (rol denetimi). Bunlar yalnızca
  entegrasyon testleriyle sınanıyordu. `AdminService`, `StatisticsService`, `OpenMeteoWeatherProvider` ve
  `CalendarService`'in ana yolları da unit testte yoktu.
- **44 yeni unit test:** `AdviceServiceTest` (18), `PlantJournalServiceTest` (11), `RoleAccessTest` (4) ve
  `AdminServiceTest`, `StatisticsServiceTest`, `CalendarServiceTest`, `OpenMeteoWeatherProviderTest`'e eklemeler.
  Testler kuralları sınır değerleriyle sınıyor: 1000. karakter kabul, 1001. ret; sulama önerisinde 0 ve 61 gün ret;
  2 MB'ın bir bayt fazlası ret. Bahçıvan listesinde kullanıcının e-postasının bulunmadığı da ayrıca doğrulanıyor.
- **Sonuç:** İş mantığında unit kapsamı %95,1. Birleşik kapsam satırda %98,3, dalda %90,2.
- **Checkstyle eklendi** (`backend/config/checkstyle/checkstyle.xml`, `validate` aşaması, testler dahil). İlk
  çalıştırmada bulunanlar:
  - kullanılmayan bir import (`CatalogApiIT`);
  - 130 karakteri aşan 22 satır;
  - logger adı ve Spring giriş sınıfı için iki yanlış alarm. Bunlar kurala istisna ve gerekçeli bastırma olarak
    çözüldü.
- **CI:** Unit Test işi kapsam raporunu ve ham kapsam verisini artifact olarak saklıyor. Integration Test işi bu
  veriyi alıp birleşik kapsamı ölçüyor. İki işin de özeti çalıştırma sayfasında tablo olarak görünüyor. Bu akış yerelde
  CI'daki gibi denendi: temiz `target`, yalnızca aktarılan veri ve `-DskipUnitTests=true`.
- **Backend katmanlara göre yeniden düzenlendi.** Bitki tarafı katmanlıydı (`model`, `repository`, `service`, `web`),
  sonradan eklenen özellikler ise kendi paketlerinde (`advice`, `catalog`, `user`, `admin`) duruyordu; `weather` paketinde
  de dış servis istemcileri ile iş mantığı karışıktı. Artık her sınıf türünün paketinde:
  - entity'ler ve enum'lar `model`'de, repository'ler `repository`'de, servisler `service`'te;
  - dış servislere HTTP ile bağlananlar yeni `client` paketinde (şehir arama sınıfının adı da yaptığı işe göre
    `CitySearchClient` oldu);
  - beş pakete dağılmış 6 özel hata `exception`'da;
  - HTTP katmanının paketi diğerleri gibi içindekinin türüyle adlandırıldı: `web` → `controller`.
  - Bir klasörde tek tür dosya kalsın diye alt paketler: istekler `dto.request`, yanıtlar `dto.response`; sorgu sonuç
    kayıtları `repository.projection`; hata yakalayıcılar `exception.handler`;
  - adı türünü söylemeyen iki servis yeniden adlandırıldı: `NearestProvinceService`, `AdminAccountService`.
  Testler sınıflarıyla birlikte taşındı; JPQL sorgularındaki sınıf yolları da güncellendi.
- **API artık veritabanı sınıflarını dışarı açmıyor.** Bitki ekleme/güncelleme `Plant` entity'sini doğrudan alıyor ve
  bitki ile katalog uçları entity döndürüyordu. Bu, istemcinin göndermemesi gereken alanların da (ör. kimlik) bağlanma
  riskini taşır ve veritabanı şemasını API'ye bağlar. Artık istek `PlantRequest` ile gelir, yanıtlar `PlantResponse`,
  `PlantWithPlanResponse` ve `SpeciesResponse` ile oluşur. JSON biçimi birebir aynı kaldığı için arayüzde değişiklik
  gerekmedi. Controller'ların içine gömülü 7 istek/yanıt kaydı ve `AuthDtos` içindeki 3 kayıt da `dto` paketinde
  ayrı dosyalara alındı: her kayıt kendi dosyasında.
- **Arayüz:** `src/` kökündeki yardımcılar `lib/` ve `hooks/` klasörlerine ayrıldı (13 dosya, 43 dosyada import
  yolu); giriş ve kayıt sayfalarının ortak iskeleti `AuthLayout` `pages/`'ten `components/`'e alındı.
- Mimari şeması ve paket tablosu yenilendi. Kökte yanlışlıkla oluşmuş boş `target/` klasörü silindi. Davranış
  değişmedi; bütün testler yeniden geçti.
- Testler 478'e çıktı (210 backend unit, 134 entegrasyon, 134 arayüz).

### Kararlar

| Karar | Neden |
|---|---|
| Backend tamamen katmanlı düzene geçirildi (özellik paketleri yerine) | Proje küçük-orta boyutta ve tek ekip; katmanlı düzen klasörleri mimari şemayla (`controller` → `service` → `repository`) birebir örtüştürür, her sınıfın yeri adından bellidir. Özellik paketleri çok sayıda modülü olan büyük projelerde avantajlıdır. Taşıma yalnızca paket ve import satırlarını değiştirdiği ve 478 test koruduğu için riski düşüktü |
| Özel hatalar `exception`, istek/yanıt kayıtları `dto` paketinde | Hatalar beş farklı pakete dağılmıştı ve servisler birbirinin paketine yalnızca hata sınıfı için bağımlıydı. `dto` ayrı tutulunca API'nin dışarıya açtığı biçim entity'lerden ayrı görünür. `dto` da `controller` gibi unit kapsam ölçümünün dışındadır |
| Controller'lar entity almaz ve döndürmez | Entity'yi istek gövdesi olarak almak, istemcinin sunucunun belirlemesi gereken alanları da göndermesine kapı açar (mass assignment) ve veritabanında yapılan her değişikliği API'ye yansıtır. Yanıt kayıtları JSON biçimini korudu; entity'deki doğrulama kuralları veritabanı güvencesi olarak yerinde kaldı |
| Servislerin özet kayıtları servisin içinde kaldı | `Statistics`, `TodaySummary`, `CalendarMonth` gibi kayıtlar o servisin sonucudur ve yalnızca onunla anlamlıdır; `dto` yalnızca istek gövdeleri ve entity'den türetilen yanıtlar içindir. Bunları da taşımak 20'den fazla dosya üretip bağlamı koparırdı |
| Dış servis istemcileri `client`, önbellek ve yedeğe geçiş `service`'te | İstemciler yalnızca HTTP isteği atıp yanıtı okur; hangi sağlayıcının ne zaman kullanılacağı, önbellek süresi gibi kararlar iş mantığıdır. Ayrılınca her paketin adı içindekini söyler |
| İki ayrı kapsam kapısı | Yalnızca birleşik kapsam ölçülseydi, entegrasyon testleri iş kurallarını dolaylı olarak kapsadığı için unit testi hiç olmayan sınıflar fark edilmezdi (başlangıçta üç tane vardı). Yalnızca unit kapsamı ölçülseydi controller ve yapılandırma hiçbir kapıda olmazdı. İkisi birlikte hem birimlerin ayrı ayrı sınanmasını hem tüm kodun kapsanmasını zorunlu tutar |
| Controller, DTO, yapılandırma ve repository unit ölçümünün dışında | Bunlar Spring bağlamı olmadan anlamlı davranış taşımaz (eşleme, doğrulama, güvenlik zinciri, sorgu). Mock'larla unit testlerini yazmak kapsam sayısını şişirir ama hata yakalamaz. Entegrasyon testleriyle sınanıyorlar ve birleşik kapıda ölçülüyorlar |
| Eşik satır kapsamında, %80 | Ders gereksinimi. Dal kapsamı rapor ediliyor (%90,2) ama kapı yapılmadı; kapı yapılırsa savunmacı `null` denetimleri için anlamsız testler yazmaya iter |
| Entegrasyon işi unit testleri yeniden çalıştırmıyor | Unit Test işinin ham verisi (`jacoco.exec`) artifact olarak aktarılıyor. Aynı JDK ve aynı kaynakla derlenen sınıflar birebir aynı olduğundan JaCoCo veriyi eşleştirebiliyor. Böylece pipeline süresi uzamıyor |
| Checkstyle'da hata yakalayan kurallar, satır 130 karakter | Kullanılmayan import, süslü parantezsiz `if`, `equals`/`hashCode` uyumsuzluğu gibi kurallar gerçek hataları önler. Javadoc zorunluluğu ve sihirli sayı gibi kurallar yüzlerce gürültü uyarısı üretir. Tek satırlık getter'lar (`{ return id; }`) projenin bilinçli yazımı olduğu için `LeftCurly` alınmadı. 130 karakter mevcut kodun neredeyse tamamına uyuyordu; aşan 22 satır bölündü |
| Checkstyle `validate` aşamasında | Stil hatası testler çalışmadan, ilk saniyelerde yakalanır. Yerelde `mvn test` de aynı denetimi yapar, yani CI'da sürpriz olmaz |

### Açık konular

- Arayüz (Vitest) kapsamı ölçülmüyor; ders gereksinimi Java tarafı için. İstenirse `@vitest/coverage-v8` ile
  eklenebilir.

## 24 Aralık 2026 – Gün 7: Gerçek PostgreSQL (Testcontainers) ve sahte dış servisler (WireMock)

Branch: `feature/gercekci-testler` (`feature/kalite-kapisi` üzerine)

### Yapılanlar

- **Entegrasyon testleri H2'den gerçek PostgreSQL'e geçti.** Testler başlarken Testcontainers, Docker'da
  `postgres:17-alpine` (yerel geliştirme veritabanıyla aynı imaj) açıyor; şema üretimdeki Flyway migration'larıyla
  kuruluyor. Konteyner bir kez açılıp tüm test sınıflarınca paylaşılıyor, süreç bitince kendiliğinden siliniyor.
  134 mevcut entegrasyon testinin hepsi değişiklik gerekmeden PostgreSQL'de geçti. H2 bağımlılığı kaldırıldı.
- **`V13` ilk kez gerçek PostgreSQL'de uygulandı** (Gün 5'ten kalan açık konu kapandı).
- **`DatabaseSchemaIT` (8 test):** Tüm migration dosyalarının eksiksiz ve başarıyla uygulandığını (en son sürüm
  dosya adlarından okunur; yeni migration eklenince test kendiliğinden kapsar), kataloğun 119 türünü ve veritabanı
  kurallarını doğrudan SQL ile sınıyor: sulama aralığı sınırı, aynı e-postayla ikinci hesap, bilinmeyen rol, günde tek
  bakım kaydı, kullanıcı silinince bitki ve bakım geçmişinin silinmesi.
- **`ExternalServicesIT` (11 test):** WireMock ile OpenWeatherMap, Open-Meteo ve şehir arama servisinin yerine gerçek
  HTTP konuşan sahte sunucular. Uygulamanın tamamı çalışırken: sağlıklı ana servis, ana servisin 500 vermesi, anahtarın
  reddedilmesi (401), 5 sn zaman aşımı, JSON yerine HTML yanıt, iki servisin de çökmesi, önbellek, anlık havanın
  kaynağı, şehir aramasında Türkçe sorgu ve 503 yanıtı. Örnek yanıtlar gerçek servislerin biçiminde
  (`src/test/resources/wiremock/__files`).
- **Testcontainers 1.21.4'e yükseltildi.** Spring Boot 3.5.6'nın getirdiği 1.21.3, Docker Engine 29 ile bağlantı
  kuramadı (Docker eski API sürümünü reddediyor, `Status 400`). 1.21.4 bu uyumsuzluğu düzeltiyor.
- **Sonuç:** 210 unit, 153 entegrasyon testi. Entegrasyon testlerinin kapsamı %79,3'ten %92,6'ya, birleşik kapsam
  %98,3'ten %98,7'ye çıktı. `client` paketinin entegrasyon kapsamı %94,6.
- CI'da değişiklik gerekmedi: GitHub'ın Ubuntu sunucularında Docker hazır. Integration Test adımına açıklama eklendi.

### Kararlar

| Karar | Gerekçe |
|---|---|
| Tüm entegrasyon testleri PostgreSQL'de, H2 tamamen kaldırıldı | H2'nin PostgreSQL kipi yalnızca taklit; gerçekte çalışmayan bir sorgu ya da migration testte geçebilir. İki veritabanı tutmak "hangisinde geçti?" sorusunu doğurur. Testler üretimdeki veritabanı motorunda çalışınca yeşil sonuç gerçekten anlamlı olur |
| Yerel veritabanı değil, her çalıştırmada yeni bir konteyner | Testler her denemeden önce kullanıcıları ve bitkileri siler; geliştiricinin verisine dokunmamalı. Boş ve aynı sürümdeki veritabanı, sonucun her bilgisayarda ve CI'da aynı olmasını sağlar |
| Konteyner tek ve paylaşımlı (`TestDatabase`) | Her test sınıfı için yeni PostgreSQL açmak (≈4 sn) süreyi katlar. Spring bağlamı farklı olan sınıflar (ör. WireMock testi) da aynı konteyneri kullanır; tablolar her testten önce temizlendiği için birbirlerini etkilemezler |
| Docker yoksa testler atlanmıyor, başarısız oluyor | `disabledWithoutDocker` ile atlamak, CI'da Docker bir gün çalışmazsa entegrasyon testlerinin sessizce hiç koşmamasına yol açar. Kapının anlamı, testlerin gerçekten çalışmasıdır |
| Veritabanı kuralları doğrudan SQL ile sınanıyor | API testleri uygulamanın doğrulamasına takılır, veritabanı kuralına hiç ulaşmaz. Kurallar ikinci güvence olduğundan, ayrıca ve uygulamayı atlayarak denenmeleri gerekir. Testler işlem içinde çalışıp geri alınır |
| WireMock, MockRestServiceServer'ın yerine değil yanında | Unit testler tek sınıfı hızlıca, ayrıştırma ayrıntılarıyla sınar. WireMock testi ise gerçek HTTP istemcisini, zaman aşımlarını, yedeğe geçişi, önbelleği ve hata yanıtını birlikte, uygulamanın tamamında sınar. İkisi farklı soruları yanıtlıyor |
| Üç servis için üç ayrı sahte sunucu | Gerçekte de üç ayrı adres var ve Open-Meteo'nun iki servisi aynı yol önekini (`/v1`) kullanıyor. Ayrı sunucular, hangi servise kaç istek gittiğini karışıklık olmadan doğrulatır ve "ana servis çöktü" gibi durumlar yalnızca o servise uygulanır |
| Zaman aşımı testi üretimdeki 5 sn ile | Zaman aşımını testte kısaltmak için üretim koduna ayar eklemek gerekirdi; tek test için 5 sn beklemek, gerçek değerin sınanması karşılığında kabul edilebilir |
| Testlerin dış adresleri ayardan geliyor, kod değişmedi | İstemciler servis adreslerini zaten `yesilim.*.base-url` ayarından okuyordu; testte bu ayarlar sahte sunuculara yönlendirildi. Üretim kodunda testler için hiçbir değişiklik yapılmadı |

### Açık konular

- Entegrasyon testleri artık Docker gerektiriyor; yerelde `mvn verify` öncesinde Docker Desktop açık olmalı.

---

## 24 Aralık 2026 – Gün 8: Selenium ile uçtan uca (E2E) testler

### Yapılanlar

- **`e2e-tests/` modülü:** Backend'den ayrı bir Maven projesi. Selenium WebDriver 4 + JUnit 5 + AssertJ; Checkstyle
  backend ile aynı kurallarla derlemeden önce çalışıyor.
- **Page Object deseni:** Her sayfa bir sınıf (`LoginPage`, `RegisterPage`, `TodayPage`, `PlantFormPage`,
  `PlantDetailPage`, `AdminUsersPage`, `ForbiddenPage`, ortak `NavBar`, `CitySearch`). Senaryolar yalnızca bu
  sınıfların "kullanıcı işlemi" metotlarını çağırıyor (`chooseCity("İzmir")`, `water("Salon kauçuğu")` gibi);
  Selenium ayrıntısı senaryolarda yok.
- **10 senaryo, 4 grup:** kullanıcı yolculuğu (üç adımlı kayıt → çıkış → tekrar giriş; bitki ekle → "Bugün"de gör →
  "Suladım" → geçmişte gör), hava durumuna göre sulama (yağmurda dış mekân ertelenir, iç mekân ertelenmez; kuru havada
  ertelenmez), hatalı form girişleri (boş ad + 0 gün, yanlış şifre, tekrar kayıt), oturum ve rol yetkileri (giriş
  zorunluluğu, kullanıcının yönetim paneline girememesi, yöneticinin kullanıcıyı bahçıvan yapması).
- **Geçici test ortamı (`e2e-tests/docker-compose.yml`):** bellekte tutulan boş bir PostgreSQL 17 (port 5434) ve
  hava/şehir arama servislerinin yerine WireMock (port 8089). Sahte yanıtların tarihleri "bugüne" göre üretiliyor;
  Rize'de her gün yağmur, diğer şehirlerde kuru hava.
- **Hata anında kanıt:** Başarısız senaryonun ekran görüntüsü ve sayfa HTML'i `target/e2e-artifacts/` altına
  yazılıyor (`ScreenshotOnFailure`). İlk çalıştırmadaki gerçek bir hatada çalıştığı görüldü.
- **CI'da `E2E Test (Selenium)` işi:** Integration Test'ten sonra çalışıyor. Ortamı başlatıyor, uygulamayı arayüzüyle
  paketleyip (`-Pfrontend`) açıyor, hazır olmasını bekliyor, senaryoları headless Chrome'da yürütüyor. Senaryo
  sonuçları çalıştırma sayfasında Türkçe adlarıyla tablo olarak görünüyor; başarısızlıkta ekran görüntüleri ve uygulama
  günlüğü `e2e-failure-artifacts` olarak saklanıyor.
- **Sonuç:** 10/10 senaryo yerelde üç kez art arda geçti (her tur ≈ 40 sn). Toplam 507 otomatik test.
- `GELISTIRME_PLANI.md`'deki 5e satırında kalan "V13 PostgreSQL'de denenecek" notu kapatıldı (Gün 7'de doğrulanmıştı).

### Kararlar

| Karar | Gerekçe |
|---|---|
| E2E testleri backend'in içinde değil, ayrı bir modülde ve kara kutu | Testler uygulamayı yalnızca adresinden tanıyor, koduna erişmiyor; tıpkı bir kullanıcı gibi. Böylece aynı testler yerelde, CI'da ve yayındaki uygulamada çalışabilir. Backend'in kapsam kapıları ve derleme süresi de etkilenmiyor |
| Vite geliştirme sunucusu değil, yayına çıkacak paket sınanıyor | Arayüz jar'a gömülüp Spring Boot'tan sunuluyor; yönlendirme, güvenlik başlıkları ve derlenmiş arayüz ancak bu şekilde gerçekte olduğu gibi denenir. Geliştirme sunucusunda geçip pakette bozulan bir şey kaçmaz |
| Hava servisi WireMock'tan, gerçek API'den değil | Gerçek hava her gün değişir; "yağmurda erteleme" senaryosu bir gün geçer bir gün kalırdı. CI'a API anahtarı vermek de gerekmiyor. Tarihler "bugüne" göre üretildiği için yanıtlar hiç eskimiyor |
| Senaryolar mevsimden bağımsız kuruldu | Uygulama kışın sulama aralığını 1,5 katına çıkarıyor. Senaryolardaki tarihler (10 gün önce sulanmış, 3 günde bir) her mevsimde aynı sonucu verecek şekilde seçildi; testler hangi ayda çalışırsa çalışsın geçiyor |
| Geçici, bellekte tutulan ayrı bir PostgreSQL (5434) | Testler geliştirme veritabanına (5433) dokunmuyor; ortam kapatılınca veriler siliniyor, her çalıştırma temiz başlıyor |
| Sınanmayan ön koşullar API ile kuruluyor | "Yağmurda erteleme" senaryosu için kayıt formunu her seferinde doldurmak testi uzatır ve kayıt sayfası bozulursa ilgisiz senaryoları da kırar. Hazırlık API'yle, sınanan akış her zaman tarayıcıdan yapılıyor |
| Her test kendi tarayıcısı ve kendi kullanıcısıyla | Testler birbirinin verisini görmüyor, sıraları önemli değil, veritabanını sıfırlamak gerekmiyor (benzersiz e-posta) |
| Öğeler `data-testid` ile bulunuyor | Arayüzde 200'den fazla `data-testid` zaten vardı. Metin, renk veya düzen değişince kırılan seçiciler yerine kararlı etiketler kullanılıyor |
| Sabit `sleep` yok, koşul bekleniyor | Sabit bekleme ya gereksiz yavaşlatır ya da yavaş makinede yetmez. `WebDriverWait` öğe hazır olur olmaz devam ediyor (en fazla 10 sn) |
| Form doğrulaması sunucudan gelen mesajla sınanıyor | Formda tarayıcı doğrulaması kapalı (`noValidate`); hata mesajı sunucudan gelip alanın altında gösteriliyor. Böylece senaryo arayüz → API → doğrulama → arayüz zincirinin tamamını sınıyor |
| E2E, Integration Test'ten sonra | Daha hızlı ve daha kesin testler önce çalışıyor; onlar geçmeden yavaş tarayıcı testlerine zaman harcanmıyor. Zorunlu akıştaki sıra da bu |

### Fark edilen ve düzeltilen

- Testleri yazarken Türkçe bilgisayarda `"ADMIN".toLowerCase()` sonucunun `"admın"` olduğu görüldü (noktasız ı);
  yönetici sekmesi bulunamadı. Proje kuralı 8'e uygun olarak `Locale.ROOT` kullanıldı. Uygulamanın kendisinde bu
  kural zaten uygulanıyordu; hata yalnızca yeni yazılan test kodundaydı.

### Açık konular

- CI'daki E2E işi yerelde aynı adımlarla denendi; GitHub'da ilk kez dal gönderildiğinde çalışacak.

---

## 24 Aralık 2026 – Gün 9: "Bahçıvana sor" uçtan uca senaryosu

E2E aşaması için iki gün ayrılmıştı; temel senaryolar Gün 8'de bittiği için Gün 9, uygulamanın en özgün özelliğini
uçtan uca sınamaya ayrıldı.

### Yapılanlar

- **`AskGardenerE2ETest`:** Üç rol tek akışta. Kullanıcı bitkisi için soru sorar → bahçıvan gelen kutusunda soruyu
  görür, bitki dosyasına bakar, teşhis ve yanıt yazıp 10 günlük sulama önerir → kullanıcı menüde "1 yeni yanıt" görür,
  öneriyi uygular → bitkinin sulama planı "Her 10 günde bir" olur.
- **Gizlilik de doğrulanıyor:** Bahçıvanın gelen kutusunda soranın adı ve şehri görünüyor, e-postası görünmüyor.
- Yeni Page Object'ler: `QuestionsPage`, `GardenerInboxPage`, `GardenerAnswerPage`. `NavBar`'a okunmamış yanıt sayısı,
  `PlantDetailPage`'e sulama planı eklendi.
- **Sonuç:** 11/11 senaryo yerelde iki kez art arda geçti. Toplam 508 otomatik test.

### Kararlar

| Karar | Gerekçe |
|---|---|
| Üç rol tek senaryoda, aynı tarayıcıda çıkış/giriş ile | Akışın anlamı rollerin birbirine veri aktarması: soru bahçıvana, öneri kullanıcıya gidiyor. Ayrı testlere bölmek bu aktarımı sınamaz. Tek tarayıcıda çıkış ve giriş, gerçek kullanımdaki gibi oturumun her seferinde yeniden kurulduğunu da sınıyor |
| Bahçıvan hesabı API'yle hazırlanıyor | Yöneticinin rol vermesi `RoleAccessE2ETest`'te arayüzden sınanıyor; burada yalnızca ön koşul. Aynı adımı iki senaryoda tıklamak süreyi uzatır, kırıldığında da iki senaryoyu birden kırar |
| Soru, gelen kutusunda kimliğiyle bulunuyor | Yerelde ortam açık kaldıkça önceki çalıştırmaların soruları da gelen kutusunda duruyor. Soru metniyle aramak yanlış satırı seçebilirdi; soru kimliği (bağlantı adresindeki numara) her zaman tek |

---

## 24 Aralık 2026 – Gün 10: AI test ajanı (senaryo üretme, çalıştırma, yargılama)

### Yapılanlar

- **`ai-agent/` modülü:** Ayrı bir Maven projesi; Java 21, JDK'nın HTTP istemcisi ve Jackson. Ek çerçeve yok.
- **LLM istemcisi:** OpenAI uyumlu sohbet API'si. Groq (CI) ve Ollama (yerel) aynı kodla, yalnızca ayarla değişiyor.
  JSON yanıt isteniyor, sıcaklık düşük; 429/5xx/zaman aşımında üç kez deneniyor. API anahtarı hiçbir çıktıda görünmüyor.
- **Senaryo üretimi:** Ajan `docs/MIMARI.md`'den API tablosunu, rolleri, güvenlik ve iş kurallarını okuyup LLM'e veriyor;
  LLM dört kategoride (güvenlik, doğrulama, iş kuralı, sağlamlık) senaryo üretiyor.
- **LLM talimatları ayrı dosyalarda** (`ai-agent/src/main/resources/prompts/`): Rol, Görev, Bağlam, Kurallar, Çıktı
  biçimi, Kabul kriterleri. Hocanın örnek projesindeki talimat dosyası yapısı esas alındı.
- **Denetim:** LLM çıktısı çalıştırılmadan önce denetleniyor; başka sunucuya giden yol, bilinmeyen rol, desteklenmeyen
  metot gibi senaryolar reddedilip raporda nedeniyle gösteriliyor.
- **Yargı – 8 değişmez kural:** 5 kritik (5xx, iç ayrıntı sızması, girişsiz erişim, rol ihlali, başkasının verisi) ve
  3 uyarı (hata biçimi, beklenmeyen kod, yavaş yanıt). Kritik bulgu → çıkış kodu 1 → pipeline durur.
- **Sonuç yorumu:** Beklenen kodu almayan adımlar LLM'e geri veriliyor ("gerçek hata mı, yanlış beklenti mi?").
- **Rapor:** Markdown; önce karar ve kritik bulgular, sonra incelenecekler, en sonda bütün adımlar. Üretilen senaryolar
  `senaryolar.json`'a yazılıyor ve LLM'siz yeniden çalıştırılabiliyor.
- **Ajanın kendi testleri:** 97 test (WireMock ile sahte LLM ve sahte uygulama). Kapsam satırda %95, dalda %89;
  backend ile aynı Checkstyle ve %80 kapısı.
- **Gerçek uygulamada deneme:** Anahtar henüz olmadığı için elle yazılmış 6 senaryo (14 adım) yeniden çalıştırma
  kipinde verildi. Veri yalıtımı, rol ayrımı, sulama aralığı sınırı, tek açık soru kuralı ve Türkçe karakterler
  beklendiği gibi; kritik bulgu yok.

### Ajanın ilk bulgusu ve düzeltmesi

- **Bulgu:** `401` (giriş yapılmamış) ve `403` (yetkisiz rol) yanıtlarının **gövdesi boştu**. Belgede "hatalar RFC 7807
  biçiminde, Türkçe döner" yazıyor; bu iki durumda ise Spring Security'nin varsayılan yanıtı dönüyordu. Güvenlik açığı
  değildi (istekler doğru reddediliyordu), ama istemci bu durumlarda Türkçe bir mesaj gösteremiyordu. Ajan bunu
  `ERROR_FORMAT` uyarısı olarak raporladı; `curl` ile elle de doğrulandı.
- **Neden kaçmıştı:** Bu iki hata controller'a ulaşmadan, güvenlik filtrelerinde oluşur; `ApiExceptionHandler` onları
  hiç görmez. Var olan testler yalnızca durum kodunu (`401`/`403`) denetliyordu, gövdeyi değil.
- **Düzeltme:** `SecurityProblemHandler` hem "giriş gerekli" (401) hem "yetki yok" (403) durumunda diğer hatalarla aynı
  biçimde Türkçe yanıt yazıyor. Süresi dolmuş/bozuk token için "Oturum geçersiz" deniyor; token'ın neden geçersiz
  sayıldığı gövdeye yazılmıyor. RFC 6750'nin `WWW-Authenticate: Bearer` başlığı korunuyor.
- **Testler:** 3 yeni unit testi; `AuthApiIT` ve `RoleSeparationIT` artık gövdeyi de denetliyor (+1 entegrasyon testi).
  Backend 213 unit + 154 entegrasyon testi geçti, kapsam kapıları tamam; Selenium E2E 11/11.
- **Sonuç:** Aynı senaryolar düzeltmeden sonra yeniden çalıştırıldı: 6 senaryo, 14 adım, **0 kritik, 0 uyarı**. Bu,
  "AI ajanı belge ile uygulama arasındaki bir tutarsızlığı buldu, düzeltildi, yeniden doğrulandı" döngüsünün ilk örneği.

### Kararlar

| Karar | Gerekçe |
|---|---|
| Kararı LLM değil, kodda yazılı değişmez kurallar veriyor | LLM aynı soruya her seferinde aynı yanıtı vermez ve yanılabilir. Pipeline'ı durduran karar belirlenimci olmalı: "başkasının bitkisine erişildi mi" sorusunun yanıtı modelin yorumuna bırakılamaz. LLM'in gücü, insanın aklına gelmeyecek girdileri bulmakta |
| LLM'in beklediği durum kodu yalnızca uyarı | Senaryoyu yazan LLM, belgeyi yanlış anlayıp yanlış kod bekleyebilir. Bu kırmızıya yol açarsa pipeline her gün başka bir sebepten kırılır ve kimse güvenmez |
| Rol erişim tablosu kodda (`AccessRules`) | Güvenlik kuralı LLM'den değil belgenin kural olarak yazılmış hâlinden gelir; ajanın kendi testleri bu tabloyu satır satır sınar |
| Her senaryoya yeni kullanıcılar | Bir senaryo bitkiyi silebilir, şifreyi değiştirebilir ya da hatalı girişle hesabı kilitleyebilir. Yeni hesaplar, senaryoların birbirini etkilemesini önler |
| Bağlam `docs/MIMARI.md`'den okunuyor | Ayrı bir API özeti tutmak ikinci bir doğruluk kaynağı yaratır ve eskir. Belge değişince ajan da güncel kalır; bölüm adı değişirse ajanın testi kırılır |
| LLM'e ulaşılamazsa "atlandı", pipeline durmaz | Dış servisin geçici kesintisi ya da kullanım sınırı, uygulamadaki bir hatayla aynı şey değil. Atlanma raporda açıkça görünür. Uygulamaya ulaşılamaması ise hata sayılır (çıkış kodu 2) |
| Üretilen senaryolar dosyaya yazılıyor | LLM bir dahaki sefere başka senaryolar üretir; CI'da bulunan bir hata `--senaryolar` ile yerelde birebir tekrarlanabilmeli |
| OpenAI uyumlu tek istemci | Groq, Ollama ve diğerleri aynı API biçimini kullanıyor. Sağlayıcıya bağlı kalmadan duyurudaki iki seçenek (ücretsiz API ve yerel model) de destekleniyor |
| Ajanın kendi yönetici hesabı var (`ai-yonetici@ornek.com`) | İlk denemede ajan, E2E testlerinin yönetici adresini kendi şifresiyle açtı; aynı veritabanında sonra çalışan E2E testleri giriş yapamadı. İki test aracı birbirinin hesabına dokunmamalı: uygulama iki adresle başlatılıyor. Adres uygulamada yönetici değilse ya da başka şifreyle açılmışsa ajan ne yapılacağını söyleyen bir hata veriyor |
| Spring gibi bir çerçeve kullanılmadı | Ajan kısa ömürlü bir komut satırı aracı; JDK'nın HTTP istemcisi ve Jackson yeterli. Açılışı hızlı, bağımlılığı az |

### Açık konular

- Gerçek LLM (Groq) ile deneme, API anahtarı GitHub Secrets'a eklendikten sonra yapılacak.
- CI aşaması, eksik test analizi ve hata günlüğü analizi Gün 11–12'de.

---

## 25 Aralık 2026 – Test tasarım teknikleri

### Yapılanlar

- `TEST_STRATEJISI.md`'ye **"Test tasarım teknikleri"** bölümü eklendi: sınır değer analizi, denklik sınıfları,
  karar tablosu, durum geçişi, test ikizleri, dal kapsamı, hata tahmini, entegrasyon, kullanıcı senaryosu ve keşif
  testi. Her tekniğin yanında projedeki gerçek testler ve sunumda açılacak birer "vitrin" testi var.
- Eşleme sırasında iki boşluk görüldü ve kapatıldı:
  - **Sınır değer:** Eşiklerin yalnızca bir tarafı sınanıyordu. `WateringSchedulerTest`'e yağmur (4,9 / 5,0 mm) ve
    sıcaklık (29,9 / 30,0°C) eşiklerinin iki tarafı; yeni `PlantValidationTest`'e sulama aralığının 0 / 1 / 60 / 61
    gün sınırları, ad uzunluğu (100 / 101 karakter) ve boş ad denklik sınıfı eklendi.
  - **Karar tablosu:** Sulama kuralları ayrı ayrı sınanıyordu, birleşimleri değil. `WateringSchedulerTest.decisionTable`
    gecikme, iç/dış mekân, önceki gün sıcak ve o gün yağmurlu koşullarının birleşimlerini 7 kurallık tabloyla sınıyor.
- Backend unit test sayısı 213'ten 239'a çıktı; toplam 538 otomatik test.

### Kararlar

| Karar | Gerekçe |
|---|---|
| Testler silinmedi, her teknik için bir "vitrin" testi seçildi | Testlerin sayısı kapsamı korur; anlatım için her teknikte tek, kısa ve okunaklı bir örnek yeterli |
| Karar tablosu testin açıklamasında da yazılı | Tablo kodla aynı yerde durursa kural değiştiğinde ikisi birlikte güncellenir |
| Kural önceliği tabloda açıkça yazıldı | Tablo, kodda örtük duran bir önceliği görünür kıldı: dış mekân bitkisinde önceki gün sıcak, sulama günü yağmurluysa sıcak kuralı kazanır ve bitki bir gün erken sulanır. Bu bilinçli bir tercih (sıcak stres önce gelir); artık bir testle sabitlendi |

## 26 Aralık 2026 – Giriş sayfasından "Yönetici" sekmesi kaldırıldı

### Yapılanlar

- Giriş sayfasında artık yalnızca **Kullanıcı** ve **Bahçıvan** sekmeleri var; sağ sütundaki "Kim ne yapar?"
  listesinden de Yönetici satırı çıkarıldı.
- Yönetici herhangi bir sekmeden giriş yapar; uyarı almadan doğrudan yönetim paneline alınır. Kullanıcı ve bahçıvan
  için "bu hesap … hesabı değil" bilgilendirmesi aynen duruyor.
- Yönetici paneline gitmek isteyen ziyaretçi girişe alındığında sekme Kullanıcı gelir (önceden Yönetici gelirdi).
- Testler: `LoginPage.test.tsx` 6 → 8 (yönetici seçeneğinin görünmemesi, yöneticinin uyarısız kendi paneline
  alınması, `/yonetim`'den gelen ziyaretçi); E2E `RoleAccessE2ETest` sekmelerin yalnızca Kullanıcı/Bahçıvan
  olduğunu denetliyor, yönetici sekme seçmeden giriyor. 136 arayüz testi ve 11 E2E senaryosu geçti; toplam 540 test.

### Kararlar

| Karar | Gerekçe |
|---|---|
| Yönetici sekmesi kaldırıldı (Gün 5d'deki "üç sekme" kararı değişti) | Yönetici hesabı arayüzden açılamaz: ilk yöneticiyi sunucu ayarı (`YESILIM_ADMIN_EMAILS`), sonrakileri mevcut bir yönetici belirler. Ziyaretçiye hiç kullanamayacağı bir seçeneği ve yönetim panelinin varlığını göstermek gereksizdi. Sekme zaten yetki vermiyordu; bu bir güvenlik açığı değil, arayüz düzeltmesi |
| Bahçıvan sekmesi kaldı | Bahçıvanlar düzenli giriş yapan, uygulamanın görünür bir rolü; sekme onlara doğrudan kendi panelini açıyor |
| Yönetici için "hesap türü" uyarısı gösterilmiyor | Yöneticinin seçebileceği kendi sekmesi yok; her girişinde uyarı görmesi yanlış olurdu |

## 25–26 Aralık 2026 – Gün 11: Pipeline'ın tamamlanması (Build, test tabloları, AI Agent Test)

### Yapılanlar

- **Build aşaması:** Pipeline artık `Build` ile başlıyor. Checkstyle, derleme, arayüzün tip denetimi ve üretim
  derlemesi burada yapılıyor; API ile arayüzü içeren jar **bir kez** üretilip artifact olarak saklanıyor. E2E ve AI
  Agent aşamaları bu jar'ın aynısını indirip açıyor (önceden E2E jar'ı kendisi yeniden paketliyordu). E2E ve ajan
  modülleri de Build'de derleniyor; derleme hatası test aşamalarına hiç ulaşmıyor.
- **Gereksiz test tekrarı giderildi:** E2E işindeki `mvn package -Pfrontend -DskipTests` bütün backend unit
  testlerini yeniden çalıştırıyordu (pom'da Surefire `skipTests`'i `skipUnitTests`'e bağlı). Build artık
  `-DskipUnitTests=true` kullanıyor; arayüz profilindeki `npm test` de aynı bayrakla atlanıyor.
- **Test tabloları:** `.github/scripts/test_ozeti.py` JUnit XML raporlarını (Surefire, Failsafe, Vitest) okuyup
  çalıştırmanın özet sayfasına toplam / geçen / kırılan / atlanan / süre tablosu yazıyor. Kırılan test varsa adı ve
  nedeni ayrı tabloda; sınıf bazında ayrıntı açılır bölümde; E2E'de her senaryo tek tek. Backend unit, arayüz, ajan,
  entegrasyon ve E2E aşamalarının hepsi bunu kullanıyor (E2E'deki satır içi Python kaldırıldı).
- **Unit Test aşamasına üçüncü iş:** AI ajan modülünün kendi 103 testi (Checkstyle + %80 kapsam kapısı). Ajan, uygulamayı
  sınamadan önce kendisi sınanıyor.
- **AI Agent Test aşaması:** E2E'den sonra aynı yalıtılmış ortamda (geçici PostgreSQL + WireMock) Build jar'ı
  açılıyor, ajan LLM'le senaryo üretip çalıştırıyor, raporu özet sayfasına yazıyor ve artifact olarak saklıyor;
  başarısızlıkta uygulama günlüğü de saklanıyor. Anahtar `LLM_API_KEY` secret'ından; sağlayıcı ve model isteğe bağlı
  repo değişkenleriyle (`LLM_BASE_URL`, `LLM_MODEL`) koda dokunmadan değişiyor.
- **Sabit senaryo seti:** `ai-agent/senaryolar/sabit-senaryolar.json`, 16 senaryo / 54 adım. Ajan bunları her
  çalıştırmada LLM'in ürettikleriyle birlikte yürütüyor. Kapsam: veri yalıtımı (bitki, alt kayıtlar, sorular),
  girişsiz erişim, üç rolün ayrımı, katalog yetkisi, yetki yükseltme, "Bahçıvana sor" akışının tamamı, sınır değerler
  (sulama 1–60, gübreleme 7–180, ad 100 karakter), hesap kuralları, giriş yanıtının hesap varlığını sızdırmaması,
  geçersiz parametreler ve bir SQL enjeksiyonu denemesi. Hepsi gerçek uygulamaya karşı çalıştırıldı (0 kritik, 0 uyarı);
  ajan README'sine "hangi kural hangi senaryoyla sınanıyor" tablosu eklendi.
- **Yeni sonuç "Eksik" (çıkış kodu 3):** `AGENT_REQUIRE_LLM=true` iken LLM'den senaryo alınamazsa sabit senaryolar
  yine çalışıp raporlanıyor ama aşama kırılıyor. CI bunu yalnızca `main`'e push'ta açıyor.
- Ajanı CI'daki koşullarla (yalnızca ajanın yönetici e-postası, boş sağlayıcı değişkenleri, `GITHUB_STEP_SUMMARY`)
  yerelde çalıştırdım: rapor özet dosyasına yazıldı, varsayılan Groq ayarlarına düştü, çıkış kodu 0. Zorunlu LLM
  denemesinde aşama beklendiği gibi 3 ile durdu.
- `.env.example`'a boş LLM değişkenleri ve Ollama ayarı eklendi; CI_CD.md, GEREKSINIMLER.md (AI bölümünün
  durumları), README ve CLAUDE.md akışı güncellendi.

### Kararlar

| Karar | Gerekçe |
|---|---|
| Ayrı Build aşaması | Duyuru "build, unit test, integration test ve E2E test" aşamalarını sayıyor. Ayrıca yayına çıkacak paketin aynısı sınanmalı: jar bir kez üretilir, E2E, AI ve Deploy aynı dosyayı kullanır |
| Build'de test çalışmaz | Testler kendi aşamalarında, kendi raporlarıyla görünsün; Build'in kırılması yalnızca stil ya da derleme hatası demek |
| Sabit senaryolar + LLM senaryoları birlikte | LLM her seferinde farklı senaryo üretir (keşif); sabit set en önemli kuralların her seferinde sınanmasını ve bulunan hataların geri gelmemesini garanti eder (güvence) |
| `main`'de LLM zorunlu, PR'da değil | Yapay zekâ kullanılmadan deploy yapılmamalı; ama fork PR'larına secret verilmez ve LLM'in kullanım sınırı geçici olarak dolabilir, bu yüzden PR'lar LLM yüzünden kırılmaz (yalnızca sabit senaryolar çalışır ve raporda not düşülür) |
| Sağlayıcı repo değişkeniyle | Groq erişilemez olursa Gemini gibi başka bir OpenAI uyumlu sağlayıcıya koda dokunmadan geçilebilir |
| AI aşaması kendi ortamını açar | E2E'nin verisinden etkilenmesin; her çalıştırma boş veritabanıyla başlar, sonuç tekrarlanabilir olur |
| Aynı PR'da eski çalıştırma iptal edilir, `main`'de edilmez | Boşa sunucu harcanmasın; `main`'de deploy yarıda kesilmesin |

### Bekleyenler

- Push sonrası GitHub'da ilk çalışma (E2E ve AI aşamaları GitHub'da hiç çalışmadı).
- `LLM_API_KEY` secret'ı eklendikten sonra Groq ile gerçek deneme ve model adının doğrulanması.
- Ollama ile yerel deneme (sunumda internetsiz gösterim için).

## 26 Aralık 2026 – Gün 12: Eksik test analizi

### Yapılanlar

- Ajana `eksik-test` komutu eklendi (`ai-agent/.../gap/`). Duyurudaki "mevcut testleri inceleyip eksik test
  durumlarını belirlemek" görevinin karşılığı:
  1. JaCoCo XML raporundan (unit + entegrasyon birleşik) testlerin hiç çalıştırmadığı satırlar ve hiç denemediği
     dallar metot metot çıkarılıyor; en önemli 8 metot seçiliyor.
  2. Surefire/Failsafe raporlarından mevcut testlerin adları okunuyor, her metot için ilgili test sınıfları bulunuyor.
  3. Metodun kodu (testsiz satırlar işaretli), ilgili testlerin adları ve belgedeki iş kuralları LLM'e veriliyor;
     talimat diğerleriyle aynı yapıda (`prompts/eksik-test.md`).
  4. LLM'in önerileri denetleniyor: verilen bir eksiğe dayanmayan, boş ya da sınırı aşan öneri atılıyor.
  5. Rapor: öncelik, yer, eksik durum, neden önemli, önerilen test adı ve test tasarım tekniği.
- CI: AI Agent Test aşaması kapsam ve test raporlarını önceki aşamalardan indiriyor, senaryo adımından sonra analizi
  çalıştırıyor. PR'larda iki rapor tek bir PR yorumu olarak yazılıyor (`.github/scripts/pr_yorumu.sh`); aynı PR'a yeni
  commit gelince yeni yorum açılmıyor, ajanın yorumu güncelleniyor.
- Ajanın testleri 103 → 143 (kapsam raporu okuma, lambda'ların metoda bağlanması, dışarıda bırakılanlar, XXE'ye karşı
  güvenli XML okuma, LLM önerilerinin denetimi, rapor, komut satırı). Yeni paketin kapsamı satırda %99, dalda %93.
- Gerçek raporlarla (backend `mvn verify` ile tazelendi, 393 test) LLM'siz çalıştırıldı: 23 testsiz metottan en
  önemli 8'i listelendi; başta `CalendarService.planned` (8 denenmemiş dal), `ResilientWeatherService` önbelleğinin
  dolma durumu ve `TodayService.isOverdue` geliyor.
- Testler bir hatayı yakaladı: get/set'leri önemsiz saymak için metodun satır aralığına bakılıyordu; aralık bir sonraki
  metodun açıklama satırlarını da içerebildiği için getter'lar listeye giriyordu. Artık yalnızca kod içeren satırlar
  sayılıyor.

### Kararlar

| Karar | Gerekçe |
|---|---|
| Öneriler kapsam raporuna bağlı | LLM serbest bırakılırsa makul görünen ama projede karşılığı olmayan testler uydurabilir. Her önerinin bir `G` kimliği taşıması ve o kimliğin gerçekten testsiz bir koda karşılık gelmesi zorunlu; tutmayan atılıyor ve sayısı raporda yazıyor |
| LLM'e test kodu değil test adları veriliyor | Adlar neyin sınandığını gösteriyor; bütün test kodu Groq'un ücretsiz katmanının dakikalık token sınırını aşardı. Mesaj yaklaşık 16 bin karakterle sınırlı (en fazla 8 metot, metot başına 30 satır kod, 4 test sınıfı, sınıf başına 15 ad) |
| Analiz pipeline'ı durdurmaz | Kapsam kapısı (%80) zaten zorunlu; bu analiz kapının üstündeki eksikleri insana gösteren bir tavsiye. Yalnızca kapsam raporu hiç yoksa (pipeline yanlış kurulmuş) hata verir |
| Veri paketleri ve get/set dışarıda | Bunlara test önermek gürültü olur; backend'in kapsam kapısıyla aynı mantık: iş mantığına odaklan |
| PR yorumu tek ve güncellenen | Her commit'te yeni yorum PR'ı kalabalıklaştırırdı. Fork'tan gelen PR'larda yorum yazılmaz (token salt okunur) |
| Yerelde yalnızca LLM'siz denendi | Groq anahtarı yalnızca GitHub Secrets'ta; LLM'li ilk çalışma ve PR yorumu GitHub'daki ilk PR'da doğrulanacak. PR yorumu betiğini sahte bir `gh` ile yerelde deneme girişimi otomatik izin denetiminde durduruldu; betiğin sözdizimi denetlendi |

## 27 Aralık 2026 – Gün 13: Hata günlüğü analizi

### Yapılanlar

- Ajana `hata-analizi` komutu eklendi (`ai-agent/.../failure/`). Duyurudaki "hata durumunda logları inceleyip olası
  nedenleri değerlendirmek" görevinin karşılığı:
  1. Kanıt toplama: JUnit raporlarından (backend unit ve entegrasyon, Vitest, Selenium, ajanın kendi testleri)
     kırılan testler; uygulama ve iş günlüklerinden hata satırları çevreleriyle ve dosyanın sonu. Aşama, dosyanın
     bulunduğu klasörden (yerel klasör ya da CI'daki artifact adı) çıkarılıyor.
  2. Maskeleme: ortamdaki gerçek gizli değerler ve bilinen biçimler (şifre/anahtar atamaları, Bearer, JWT, sağlayıcı
     anahtarları, adresteki şifre) LLM'e ve rapora gitmeden `***` oluyor.
  3. Kural tabanlı ilk bakış: bilinen hata imzalarından olası tür.
  4. LLM yorumu: kök neden, tür (kod / test / ortam …), güven, somut düzeltme, bakılacak yer.
  5. Denetim: kanıta dayanmayan neden atılıyor, uydurulmuş kanıt kimlikleri siliniyor, açıklanmayan testler listeleniyor.
- CI: yeni **Hata Analizi (AI)** işi; yalnızca bir aşama kırılırsa çalışıyor. Test raporlarını ve hata kanıtlarını
  artifact olarak, kırılan işlerin günlüklerini GitHub API'siyle (`.github/scripts/hata_kanitlari.sh`) indiriyor.
  Rapor özet sayfasına ve PR'a, ajanın diğer yorumundan ayrı bir yorum olarak yazılıyor.
- Ortak XML okuyucusu (`xml/Xml.java`) iki analizin de kullanabilmesi için kendi paketine taşındı.
- Ajanın testleri 143 → 212. Yeni paketin kapsamı satırda %97,6, dalda %92,8.
- Bilerek hata ile denendi: backend'e geçici olarak kırılan iki test eklendi (yağmur eşiği belgedekinden farklı;
  bitkisiz plan istendiğinde NullPointerException). Ajan 50 JUnit raporu arasından ikisini buldu ve doğru sınıfladı
  ("Beklenen sonuç tutmadı", "Kod hatası"). Geçici test ve raporu silindi. Deneme LLM'siz yapıldı.
- Denemede görülen iki eksik düzeltildi: istisnanın türü mesajda yoksa başına ekleniyor
  ("NullPointerException: …"); tablo hücrelerindeki çoklu boşluklar sadeleştiriliyor.

### Kararlar

| Karar | Gerekçe |
|---|---|
| Ayrı bir iş, yalnızca kırılınca | Duyuru "hata durumunda" diyor. Ayrı iş olunca hangi aşama kırılırsa kırılsın (derleme dahil) çalışabiliyor; deploy'a giden yolu etkilemiyor |
| Kanıt test raporları + günlükler | Test kırıldıysa en iyi kanıt JUnit raporu (mesaj, yığın izi); derleme ya da kalite kapısı kırıldıysa test raporu yok, tek kanıt iş günlüğü. İkisi birlikte her kırılmayı kapsıyor |
| Günlüklerin tamamı değil, hata satırları | Maven günlükleri binlerce satır; bütünü hem token sınırını aşar hem LLM'in dikkatini dağıtır. Hata satırları ±2 satırla, günlük başına en fazla 40 satır, artı son 15 satır |
| Maskeleme ajanın içinde | GitHub günlüklerdeki secret'ları zaten gizliyor, ama uygulamanın kendi günlüğü ve test mesajları bundan geçmiyor (ör. JDBC adresindeki şifre). LLM üçüncü taraf bir servis; gizli değer ona hiç gitmemeli |
| Kural tabanlı ilk bakış | LLM'e ulaşılamasa da rapor işe yarasın; ayrıca LLM'in yorumunu karşılaştırmak için bağımsız bir ölçü |
| Öneriler kanıta bağlı | Eksik test analizindeki ilke: her neden bir `F`/`L` kimliği taşımak zorunda; uydurma nedenler raporda görünmüyor, sayıları yazıyor |
| İki ayrı PR yorumu | Hata analizi, ajanın senaryo/eksik test yorumunun üstüne yazmasın; her yorumun altında hangi commit'e ait olduğu yazıyor |
| Yerelde yalnızca LLM'siz denendi | Groq anahtarı yalnızca GitHub Secrets'ta; LLM'li deneme Ollama kurulunca yerelde, CI işi ilk push'ta doğrulanacak. `hata_kanitlari.sh` GitHub API'si gerektirdiği için yalnızca sözdizimi denetlendi |

## 27 Aralık 2026 – Gün 15: Belgeler

Gün 14 (deploy) Gün 15'ten sonraya alındı: Ollama modeli inerken Docker imajlarının indirilmesi bağlantıyı bölüşüp
ikisini de yavaşlatacaktı; belge yazmak internet gerektirmiyor.

### Yapılanlar

- **`docs/AI_AJAN.md`**: ajanın mimarisi. Duyurudaki altı görevin karşılığı, temel ilke ("LLM önerir, kod karar
  verir"), pipeline'daki yeri, paketler ve talimat dosyaları, üç görevin akış şemaları (Mermaid), LLM ile iletişim
  kararları, güvenlik ve güvenilirlik önlemleri (risk → önlem), beklenmeyen durumlarda davranış, ajanın kendi testleri,
  bulduğu gerçek hata ve sınırları.
- **`docs/ARAC_SECIMLERI.md`**: 14 alanda seçilen araç, alternatifleri ve gerekçesi (GitHub Actions / Jenkins,
  Selenium / Playwright, Testcontainers / H2, Groq + Ollama / Gemini / OpenAI, sade Java / LangChain4j, Render /
  Railway / Heroku …). Ölçütler her başlıkta aynı: duyurunun gereği, ücretsizlik, kurulum gerektirmeme, testlerin
  güvenilirliği, Java ekosistemiyle uyum.
- **`GEREKSINIMLER.md`**: eskimiş satırlar düzeltildi (deploy Gün 14, LLM durumu, Build aşaması); Issue kullanılmadığı
  dürüstçe yazıldı.
- **`SUNUM_NOTLARI.md`**: kaldırılan yönetici sekmesine dair eskimiş soru yenilendi; AI ajanı için dört yeni soru
  (LLM uydurursa, LLM'e ulaşılamazsa, gizli bilgiler, araç seçimleri); demo akışı güncel pipeline'a göre.
- README ve CLAUDE.md yeni belgelere bağlandı; belgelerdeki bütün göreli bağlantılar ve başlık çapaları bir betikle
  denetlendi.

### Kararlar

| Karar | Gerekçe |
|---|---|
| Kullanım ve mimari ayrı belgelerde | `ai-agent/README.md` nasıl çalıştırılır sorusunu cevaplıyor (komutlar, ortam değişkenleri); `AI_AJAN.md` neden böyle tasarlandı sorusunu. Okuyucu (hoca) ikincisini okur, geliştirici birincisini |
| Belgelerde yalnızca doğrulanmış rakamlar | Test sayıları, kapsam oranları ve sınırlar koddan ve son çalıştırmalardan alındı; örnek kod satırları gerçek testlerden. Henüz yapılmamış işler (deploy, Ollama denemesi) açıkça "Gün 14" ya da "bekliyor" diye yazıldı |
| Ajanın sınırları da yazıldı | "Test kodu yazmaz, yalnızca API'yi sınar, hata analizi bir öneridir" gibi sınırları bilmek, ne yaptığını bilmek kadar önemli; bir değerlendirmede sorulacak ilk sorular bunlar |
| Issue kayıtları push sırasında | Issue açmak GitHub'da yapılan bir iş; her günün PR'ı açılırken onunla birlikte açılacak |

### Bekleyenler

- Gün 14 (deploy) bitince `ARAC_SECIMLERI.md`'nin Render bölümü ve `GEREKSINIMLER.md`'nin deploy satırları güncellenecek.

## 27 Aralık 2026 – Ollama ile yerel model denemesi

Gün 12 ve 13 yerelde yalnızca LLM'siz denenmişti (Groq anahtarı yalnızca GitHub Secrets'ta). Ollama ve Qwen 2.5 7B
kurulunca ajanın üç görevi de yerel modelle, gerçek uygulamaya ve gerçek raporlara karşı çalıştırıldı.

### Sonuçlar

| Görev | Süre | Sonuç |
|---|---|---|
| Hata analizi (bilerek kırılan 2 test; deneme sonrası silindi) | 27 sn | İkisinde de doğru neden türü ve doğru satır |
| Eksik test analizi (393 testlik gerçek kapsam raporu) | ~110 sn | 5 öneri rapora girdi, 3'ü denetimde atıldı |
| Senaryo testi (E2E ortamı + uygulama) | 93–339 sn | 12 üretilen + 16 sabit senaryo; her çalıştırmada 0 kritik bulgu |

### Bulunan sorunlar ve düzeltmeler

- **Bağlam kesilmesi:** Ollama varsayılan 4096 token'lık pencereye sığmayan 4699 token'lık mesajın başını kesti
  (Ollama günlüğü: `truncating input prompt limit=2050`). Talimatı görmeyen model özet döndürdü; ajan bunu sessizce
  "0 öneri" saydı. → `ai-agent/ollama/Modelfile` (16384 token) ve `JsonText.requireArray`: istenen liste yoksa
  "LLM yanıtı beklenen biçimde değil (gelen alanlar: …)" notu.
- **Örneği kopyalama:** Model talimattaki örnek öneriyi aynen yazdı. → Örnek başka bir alandan alındı; üç talimata
  "örnek yalnızca biçimi gösterir" kuralı.
- **Başka sınıfın testi:** Doğru kimlikle yanlış sınıfın testi önerildi. → `GapAnalyst.belongsTo`: önerilen test
  sınıfının adı, eksiği olan sınıfın kökünü (`CalendarService` → `Calendar`) içermeli.
- **Gövdeli GET:** "Geçersiz tarih" GET gövdesine yazıldı; sunucu okumadığı için 8 boş uyarı. → Gövdeli `GET`/`DELETE`
  reddediliyor; talimata benzer senaryoları birleştirme kuralı.
- **Uydurma yer tutucu:** `/api/questions/{id}` ajanı rapor yazamadan düşürdü (`URI` hatası). En ciddi bulgu: CI'da
  aşama nedeni görünmeden kırılırdı. → Bilinmeyen yer tutucu, ilk adımda `{prev.id}` ve geçersiz karakterli yol
  çalıştırılmadan reddediliyor.

Ajan testleri 212'den 227'ye çıktı; kapsam %96,9 satır, %91,9 dal.

### Kararlar

| Karar | Gerekçe |
|---|---|
| Bağlam ayarı repoda (`Modelfile`) | Herkes ve sunum aynı ayarla çalışsın; varsayılanla ajan sessizce kötü sonuç veriyordu |
| Küçük modelin hataları koda denetim olarak eklendi, talimata da kural olarak | Talimat modeli yönlendirir ama garanti vermez; garantiyi denetim verir. Büyük model bu hataları daha seyrek yapar, ama bir gün yapabilir |
| CI'da Groq kalıyor | 7B model çalışıyor ama daha yavaş ve daha yüzeysel; Ollama internetsiz gösterim ve yedek için |
| Yavaşlık "test ortamı hatası" olarak kaldı | Bellek dolunca bir çalıştırmada uygulamaya ulaşılamadı; ajan bunu doğru sınıflandırdı (çıkış kodu 2), kod değişikliği gerekmedi |

### Ders

Bir çalıştırmanın sonucu eski raporla karıştı: çöken çalıştırma yeni rapor yazmadığı için bir önceki "zaman aşımı"
raporu okundu. Denemelerde rapor klasörü her çalıştırmadan önce temizlendi; ajanın artık bu yüzden çökmemesi de
sorunun kaynağını kapattı.

## 27 Aralık 2026 – Gün 14: Deploy (yerelde)

Kararlaştırıldığı gibi her şey önce yerelde bitiriliyor; Render hesabının bağlanması, secret'lar ve branch korumanın
zorunlu kontrolleri push günü birlikte yapılacak. Gün 14 kendi branch'inde (`feature/deploy`), sonda ayrı bir PR.

### Yapılanlar

- **Sağlık uçları:** Spring Boot Actuator eklendi; yalnızca `/actuator/health` (veritabanı dahil, ayrıntısız
  `{"status":"UP"}`) ve `/actuator/info` (uygulamanın adı ve yayındaki commit) açık. Ayar ayrı bir dosyada
  (`actuator.properties`); testler de aynı dosyayı yüklüyor. `ActuatorIT` (9 test): sağlık ucu girişsiz ve gerçek
  PostgreSQL'le `UP`, ayrıntı yok; sürüm ucu commit'i gösteriyor; `env`, `configprops`, `beans`, `metrics`,
  `loggers`, `heapdump` ve bileşen ayrıntısı `404`.
- **`Dockerfile`:** derleme yapmıyor, Build aşamasının sınanan jar'ını paketliyor. İki aşamalı: jar Spring Boot
  katmanlarına ayrılıyor (bağımlılıklar ayrı katmanda, uygulama katmanı ~2,5 MB), çalışma imajı yalnızca JRE
  (`eclipse-temurin:21-jre-alpine`), root olmayan kullanıcı, bellek sınırına uyan JVM ayarı, Docker sağlık denetimi.
  Commit kimliği `APP_COMMIT` olarak imaja yazılıyor. `.dockerignore` yalnızca jar'ı gönderiyor.
- **Deploy aşaması (`ci.yml`):** yalnızca `main`'e push'ta ve AI Agent Test'e kadar her şey yeşilse. Ayar
  denetimi → jar'ı al → imajı oluştur, `ghcr.io/ilgingol/yesilim:<commit>` ve `latest` olarak gönder → Render deploy
  hook'una `imgURL` ile tam olarak bu imajı ver → sağlık kontrolü. Deploy'lar sırayla (`concurrency`); Hata Analizi
  Deploy kırılınca da çalışıyor.
- **`saglik_kontrolu.sh`:** yayındaki commit yeni commit olana ve sağlık `UP` olana kadar bekliyor (15 dk), sonra duman
  testi (arayüz açılıyor, `/api/plants` giriş istemeden `401` ve RFC 7807 gövdesi, `/actuator/env` `404`). Sonuç
  özet sayfasına tablo olarak.
- Belgeler: `CI_CD.md`'ye Deploy bölümü ve bir kerelik kurulum listesi, `MIMARI.md` API tablosu, `TEST_STRATEJISI.md`,
  `GEREKSINIMLER.md` deploy satırları, `ARAC_SECIMLERI.md`, README'de Docker ile çalıştırma.

### Nasıl denendi

| Deneme | Sonuç |
|---|---|
| İmaj E2E ortamına (PostgreSQL + WireMock) bağlanıp konteynerde çalıştırıldı | 16 sn'de açıldı; sağlık `UP`, sürüm doğru commit, `/actuator/env` `404`, süreç `yesilim` kullanıcısıyla; Docker durumu `healthy` |
| 11 Selenium senaryosu konteynere karşı | 11/11 geçti |
| AI ajanının 16 sabit senaryosu konteynere karşı | 54/54 adım, kritik bulgu yok |
| `saglik_kontrolu.sh`: doğru sürüm / eski sürüm yayında / sunucu kapalı | geçti / kırıldı / kırıldı (beklendiği gibi) |
| Backend `mvn verify` (Actuator eklendikten sonra) | 239 unit + 163 entegrasyon testi geçti, kapsam kapıları tamam (birleşik satır kapsamı %98,7) |
| Deploy isteği adımı, CI'daki hâliyle sahte bir deploy hook'una karşı | İstek `?key=…&imgURL=ghcr.io%2filgingol%2fyesilim%3a<commit>`; Render belgesindeki biçimle aynı |

### Kararlar

| Karar | Gerekçe |
|---|---|
| İmajı pipeline üretir, Render değil | Render Dockerfile'dan kendisi de derleyebilir; o zaman yayına çıkan paket testlerden geçen paket olmazdı. Hazır imaj + `imgURL` ile yayına çıkan şey tam olarak sınanan jar |
| Sağlık kontrolü commit'i de karşılaştırır | Render yeni sürüm sağlıklı olana kadar eskisini sunar; yalnızca `UP` görmek, deploy başarısız olsa da "geçti" dedirtebilirdi. Yerelde "eski sürüm yayında" durumu bu yüzden ayrıca denendi |
| Actuator yalnızca iki uçla | Sağlık kontrolü için yeterli; `env`, `heapdump` gibi uçlar gizli bilgi sızdırabilir. Kapalı oldukları testle güvence altında |
| Ayar eksikse Deploy kırılır, atlanmaz | AI aşamasındaki ilkeyle aynı: "deploy yapılmadı" sessizce yeşil görünmemeli. Render bağlanmadan `main`'e merge edilmeyecek |
| Canlı ortamın gizli bilgileri GitHub'a girmez | Veritabanı şifresi, `JWT_SECRET`, OpenWeatherMap anahtarı doğrudan Render'ın ortam değişkenlerinde; pipeline yalnızca deploy hook'unu bilir |
| Registry olarak ghcr.io | Açık repolar için ücretsiz, ayrı hesap ve anahtar gerektirmiyor (`GITHUB_TOKEN` yetiyor) |
| `jq` yerine `curl -G --data-urlencode` | Adım hem GitHub'ın sunucusunda hem yerelde aynı çalışsın; ek araç bağımlılığı yok |

### Bekleyenler (push günü)

- Render: PostgreSQL ve web servisi ("Existing Image", Health Check Path `/actuator/health`, Auto-Deploy kapalı,
  ortam değişkenleri). İlk deploy'dan sonra ghcr.io paketini açık yapmak.
- GitHub: `RENDER_DEPLOY_HOOK_URL` secret'ı, `APP_URL` değişkeni, branch korumasında zorunlu kontroller.
- Canlıda ilk deploy ve sağlık kontrolünün çıktısı belgelere eklenecek.

## 27 Aralık 2026 – Gün 16: Vitrin ve son kontrol

Kendi branch'inde (`feature/vitrin`).

### Yapılanlar

- **README:** ilk ekranda projenin ne olduğu görünsün diye baştan düzenlendi: rozetler (pipeline durumu, test
  sayıları, kapsam, sürümler), "Bir bakışta" tablosu, GitHub'ın çizdiği pipeline şeması (Mermaid), AI ajanının üç
  görevi ve bulduğu gerçek hata, ekran görüntüleri. Eskimiş "Mevcut durum" bölümü (AI ve Deploy "planlandı"
  diyordu) kaldırıldı.
- **Ekran görüntüleri** (`docs/gorseller/`): Bugün paneli (masaüstü ve telefon), bitkiler, bitki detayı, takvim,
  istatistik. Uygulama E2E ortamında (PostgreSQL + sahte hava servisi) açıldı, demo hesabı ve bitkileri API ile
  oluşturuldu, Rize'nin yağmurlu tahmini seçildi ki yağmurda erteleme ve kış dönemi ekranda görünsün; takvim ve
  istatistik dolu görünsün diye geçici veritabanına geçmiş bakım kayıtları eklendi. Görüntüler başsız Chrome'la
  (Selenium) alındı. Gerçek kişi ya da hesap bilgisi yok.
- **Duyuruya karşı kontrol:** `GEREKSINIMLER.md` baştan sona gözden geçirildi; eskimiş satırlar (entegrasyon test
  sayısı, LLM denemesi, pipeline durumu) güncellendi. Kalan bütün 🔄 maddeler yalnızca push gününe bağlı: canlı yayın,
  Groq ile ilk çalışma, GitHub'da ilk tam çalışma.
- **Sunum notları:** deploy doğrulaması, yayına çıkan paketin sınanan paketle aynı olması ve internetsiz (Ollama)
  çalışma için üç soru eklendi.

### Kararlar

| Karar | Gerekçe |
|---|---|
| Ekran görüntüleri sabit dosya, üretme betiği repoda değil | Görüntüler nadiren değişir; betik test kodu gibi bakım ister ama bir gereksinimi karşılamaz. Nasıl üretildikleri burada yazılı |
| Demo GIF'i yerine ekran görüntüleri | Hareketli görüntü README'yi ağırlaştırır; asıl hareketli gösterim sunumdaki canlı demo ve GitHub Actions'taki "bilerek hata" provası |
| Test sayısı ve kapsam rozetleri sabit | Ücretsiz dinamik rozet servisi ek hesap ya da token ister; sayılar her aşama sonunda belgelerle birlikte güncelleniyor. Pipeline rozeti GitHub'dan canlı geliyor |

### Bekleyenler (push günü)

- Günlerin ayrı branch ve PR'larla gönderilmesi, Issue kayıtları; Render kurulumu, secret'lar, branch koruma.
- Pipeline'ın GitHub'da ilk tam çalışması (Groq, PR yorumları, Deploy) ve "bilerek hata" provası; sonuçların
  belgelere eklenmesi.

## 29 Aralık 2026 – Push günü: Günler GitHub'a

Bekleyen günler gün gün ayrı branch, Issue ve Pull Request'le gönderildi; her PR'ı CI yeşil olunca kullanıcı birleştirdi
(Gün 8–9 #10, Gün 10 #12, Gün 11 #14, Gün 12 #16, Gün 13 #18, Gün 15 #20).

### GitHub'daki ilk çalışmada bulunanlar

Pipeline'ın tamamı ilk kez GitHub'da, AI ajanı ilk kez gerçek Groq'la çalıştı. Yerelde görülmeyen altı sorun çıktı;
ayrıntıları ve düzeltmeleri [AI_AJAN.md](AI_AJAN.md#githubdaki-ilk-çalışma-groq)'da:

- E2E'de animasyon sırasında boş yazı okunması (PR #10'da düzeltildi).
- Groq'ta varsayılan modelin kapatılmış olması: `main`'deki AI aşaması LLM zorunluluğu yüzünden kırıldı; `LLM_MODEL`
  değişkeniyle aynı gün düzeltildi, varsayılan model de değiştirildi.
- Doldurulamayan `{prev.id}` yüzünden ajanın çökmesi ve hata analizinin iş günlüğünü indirememesi (PR #18'de düzeltildi).
- Groq'un geçersiz JSON (HTTP 400) ve dakikalık sınır (HTTP 429) yanıtları.

### Canlı yayın

- Gün 14 (#24) birleşince Deploy imajı `ghcr.io/ilgingol/yesilim`'e gönderdi ve Render ayarları olmadığı için
  beklendiği gibi kırıldı. Ardından Render'da PostgreSQL 17 (Frankfurt, ücretsiz) ve bu imajdan web servisi kuruldu;
  ortam değişkenleri (veritabanı, `JWT_SECRET`, OpenWeatherMap anahtarı, yönetici e-postası) yalnızca Render'da.
- GitHub'a `RENDER_DEPLOY_HOOK_URL` secret'ı ve `APP_URL` değişkeni eklendi; kırılan Deploy yeniden çalıştırıldı ve
  yeşil bitti: deploy başlatıldı, yayındaki sürüm doğru, sağlık `UP`, duman testi (arayüz, API korumalı, iç bilgi
  kapalı) geçti. Uygulama: https://yesilim.onrender.com
- Render'ın ücretsiz planında uygulamanın açılışı yavaş (küçük işlemci; ilk açılış birkaç dakika) ve 15 dakika
  istek gelmezse uyuyor; ilk istek onu uyandırıyor. Sağlık kontrolünün 15 dakikalık bekleme süresi bunu karşılıyor.

### Kararlar

| Karar | Gerekçe |
|---|---|
| Model `openai/gpt-oss-120b` | Groq'un kapatılan model için önerdiği yerine geçen, ücretsiz katmanda kullanılabilen genel amaçlı model |
| Model önce değişkenle, sonra kodda değiştirildi | Değişken koda dokunmadan `main`'i aynı gün yeşile döndürdü; varsayılanın da güncel olması gerekir, yoksa değişken silinince sorun geri gelir |
| Senaryo talimatı "en az 6" diyor | Yeni model "en fazla 12" deyince bazen tek senaryo üretti; ajanın keşif gücü senaryo çeşitliliğine bağlı |
| Çalıştırılamayan adım kritik değil, uyarı | Kusur uygulamada değil LLM'in senaryosunda; önceki adımlar her zamanki gibi denetleniyor, uygulama hatası gizlenmiyor |
| Deploy'da imaj, Render ayarlarının denetiminden önce gönderiliyor | Render'daki servis "Existing Image" ile kurulurken imajın var olması gerekir; eski sırada ayar eksikse imaj hiç üretilmiyordu. Ayar eksikse aşama yine kırılıyor, yalnızca imaj önceden hazır oluyor |

## 2 Ocak 2027 – "Bilerek hata" provası ve hata analizine kod değişikliği

### Yapılanlar

- Gün 16 (#26) birleştirildi; `main`'deki çalıştırma yeşil, Deploy siteyi yeni sürüme aldı. Branch korumasına yedi
  zorunlu kontrol eklendi (Build, Unit Test, Frontend Unit Test, AI Agent Unit Test, Integration Test, E2E Test
  (Selenium), AI Agent Test); "güncel olmalı" ayarı açık.
- **"Bilerek hata" provası** (PR #27, birleştirilmeyecek): uygulama kodunda yağmur eşiği `>=` yerine `>` yapıldı.
  Unit Test'teki sınır değer testi kırıldı; Integration, E2E, AI Agent Test ve Deploy çalışmadı; birleştirme kilitlendi.
  GitHub Actions'taki bir kesinti yüzünden çalıştırma saatlerce sırada bekledi, sonra kendiliğinden tamamlandı.
- Hata analizi kırılan testi doğru gösterdi ama nedeni yanlış buldu ("testte hava servisi mock'lanmamış"). Analiz kodda
  neyin değiştiğini görmüyordu; günlükte başka bir testin bilerek yazdığı "servis çöktü" satırlarına takıldı.
- **Düzeltme:** Hata Analizi işi bu çalıştırmadaki kod değişikliğini (`git diff`) alıyor; ajan onu `D01 …` kanıtı
  olarak LLM'e veriyor ve raporda gösteriyor. Talimata "önce değişen koda bak", "başka testlerin bilerek ürettiği hata
  kayıtlarını neden sayma" ve "farkta `-` eski, `+` yeni hâl" kuralları eklendi.
- Aynı kanıtla yerel modelle (Ollama) beş deneme: beşinde de neden doğru (`F01`, `D01`, yüksek güven). Küçük model
  düzeltme cümlesini bazen ters kurdu. CI'da (`openai/gpt-oss-120b`) prova yeniden çalıştırılınca tek ve doğru neden
  bulundu: yüksek güven, kanıt `D01` + `F01`, düzeltme `>=`'ye geri dönmek (bkz. AI_AJAN.md).
- Ajan testleri 231'den 241'e çıktı (yeni `CodeChangesTest` ve mevcut testlere kod değişikliği senaryoları);
  kapsam %96,7 satır, %91,6 dal.

### Kararlar

| Karar | Gerekçe |
|---|---|
| Kod değişikliği hata analizinin kanıtı | Testler bu değişiklikten önce geçiyordu; kırılmanın en güçlü ipucu çoğu zaman odur. İnsan geliştirici de önce son değişikliğe bakar |
| Fark, CI'da `git diff` ile; PR'da birleştirme commit'inin ilk ebeveynine, `main`'de bir önceki commit'e göre | GitHub PR'da birleştirilmiş hâli sınar; bu karşılaştırma tam olarak PR'ın getirdiği değişikliği verir. Ek bir API çağrısı ya da yetki gerekmez |
| Uygulama kodu önce, belgeler ve görseller atlanır; dosya ve satır sınırı | LLM'in bağlamı sınırlı; hatayı açıklayabilecek kod önde olmalı, büyük bir PR mesajı şişirmemeli |
| Değişiklik tek başına "kanıt" sayılmaz, analiz yine kırılan test ya da hata satırı ister | Kırılma yoksa analiz yapılacak bir şey yoktur; değişiklik yalnızca nedeni açıklamaya yardım eder |
| Prova PR'ı birleştirilmeden, düzeltmeden sonra yeniden çalıştırılacak | Düzeltmenin gerçek LLM'le ve gerçek CI ortamında işe yaradığını görmek; sunum için doğru teşhisin ekran görüntüsü |

### E2E aşamasında tarayıcı kaydı

Her aşamanın gözlemlenebilmesi beklentisine karşı aşamalar tek tek gözden geçirildi. Build, Unit, Integration, AI ve
Deploy aşamaları sonuçlarını tablo, rapor ve PR yorumu olarak veriyor; eksik olan, E2E aşamasında tarayıcının
**ne yaptığının** görülmesiydi: CI'da Chrome penceresiz çalışıyor ve yalnızca başarısızlıkta ekran görüntüsü
alınıyordu.

- Selenium'un olay dinleyicisiyle (`EventFiringDecorator` + `WebDriverListener`) her sayfa açılışında ve her
  tıklamadan önce ekran görüntüsü alınıyor; tıklanacak öğe kırmızı çerçeveli, adım karenin altında yazılı. Senaryo
  bitince kareler GIF oluyor; CI'da `e2e-browser-recordings` artifact'ı ve çalıştırma sayfasında liste.
- Yerelde 11 senaryonun 11'i kayıtla geçti; 11 GIF, toplam 1,9 MB. (İlk denemede iki senaryo, uygulama yeni açılmışken
  zaman aşımına uğradı; tekrarında ve tam çalıştırmada geçti.)

| Karar | Gerekçe |
|---|---|
| Kayıt test koduna dokunmadan, olay dinleyicisiyle | 11 senaryonun her adımına elle ekran görüntüsü eklemek yerine tek noktadan; yeni senaryolar da kendiliğinden kaydedilir |
| Kare: sayfa açılışı, tıklamadan önce ve son durum; yazma adımları ayrı kare değil | Doldurulan form, "Kaydet"e tıklamadan önceki karede zaten görünür; GIF kısa ve okunur kalır |
| GIF, JDK'nın kendi ImageIO'suyla | Ek kütüphane ya da video aracı (ffmpeg, Selenium Grid kaydı) gerekmez; GitHub'da da indirip doğrudan açılır |
| Alan içeriği açıklamaya yazılmaz | Tıklanan bir şifre alanının değeri karenin altına düşmesin |
| Kayıt kodunun ayrı unit testi yok | Test altyapısıdır ve her E2E çalıştırmasında kullanılır; CI özeti senaryo sayısıyla kayıt sayısını yan yana yazar, eksik kayıt görünür |

### AI ajanına istek gövdeleri

PR #29'un AI yorumunda LLM'in ürettiği dört senaryo "incelenmesi gerekenler"e düştü; ajanın kendi değerlendirmesine
göre dördünde de hata LLM'in beklentisindeydi, uygulamada değil (ör. soruyu `body` yerine başka alan adıyla göndermek,
bitki eklerken zorunlu alanları unutmak, giriş kilidini bir deneme erken beklemek). Kaynak: LLM'e verilen
`docs/MIMARI.md` uçları listeliyor ama gövdelerin alanlarını vermiyordu. Belgeye "İstek gövdeleri" bölümü eklendi:
her JSON uç için alan adları, zorunluluk, sınırlar, enum değerleri ve giriş kilidinin tam eşiği.

| Karar | Gerekçe |
|---|---|
| Sorunu talimatta değil, belgede çözmek | LLM alan adlarını tahmin ediyordu; doğru bilgiyi vermek, "tahmin etme" demekten etkilidir. Bölüm insan okuyucuya da API'nin sözleşmesini gösterir |
| Alanlar DTO'lardaki doğrulama kurallarından alındı | Belge kodla aynı şeyi söylemeli; sınırlar (ör. sulama 1–60 gün) doğrudan `@Min`/`@Max`/`@Size` değerleri |

**CI'da çıkan yan etki ve düzeltmesi:** Bölüm eklendikten sonraki ilk çalıştırmada (PR #33) senaryo üretilemedi:
Groq `413 rate_limit_exceeded` döndürdü, yani LLM'e giden bağlam ücretsiz katmanın tek istek sınırını aştı (11.558 →
13.753 karakter). Pipeline yine yeşildi, çünkü LLM yokken ajan 16 sabit senaryoyla devam eder ve bunu yorumda açıkça
yazar ("Senaryo kaynağı: LLM yok"). Düzeltme: `Roller` bölümünden LLM'e yalnızca rol → yetki özet tablosu verilir
(ayrıntı tablosu çoğunlukla arayüz kararları; uçların rolleri zaten API tablosunda). Bağlam 11.191 karaktere indi.

| Karar | Gerekçe |
|---|---|
| Belgeyi kısaltmak yerine LLM'e giden bölümü seçmek | Belge insan okuyucu için eksiksiz kalmalı; LLM'in senaryo yazmak için arayüz kararlarına ihtiyacı yok |
| Bağlam bütçesi (12.000 karakter) ve onu denetleyen birim testi | Bu hata sessizdi: pipeline yeşil kaldı, yalnızca LLM senaryoları eksildi. Belge bir gün yine büyürse test kırılır ve sorun CI'dan önce görülür |
| CI'da LLM her zaman zorunlu (`AGENT_REQUIRE_LLM: true`, önceden yalnızca `main`) | #33'teki gibi bir sorunda PR yeşil görünüp AI aşaması asıl işini (LLM senaryoları) yapmamış oluyordu; sorun ancak `main`'de, birleştirmeden sonra yakalanırdı. Artık PR'da kırılır ve birleştirme kilitlenir. Kullanım sınırı gibi geçici hatalarda ajan zaten bekleyip yeniden dener; yine de geçmezse iş yeniden çalıştırılır |

**İkinci CI bulgusu:** Bağlam düzeltmesinden sonra Groq cevap verdi ve uyarılar 7'den 0'a indi, ama LLM talimattaki
"en az 6 senaryo" yerine yalnızca 2 senaryo döndürmüştü; ajan bunu denetlemiyordu.

| Karar | Gerekçe |
|---|---|
| Az senaryoda istek bir kez, eksik sayısı söylenerek yinelenir; iki yanıttan daha çok çalıştırılabilir senaryo içeren kullanılır | LLM talimata her zaman uymaz; ajan LLM'in çıktısını saymadan kabul etmemeli. Yanıtları birleştirmek yerine iyisini seçmek aynı senaryonun iki kez çalışmasını önler |
| Yineleme yalnızca bir kez; başarısız olursa ilk yanıtla devam | Groq'un ücretsiz katmanında dakikalık token sınırı var; üçüncü bir istek aşamayı sınıra takabilirdi |
| Hiç çalıştırılabilir senaryo yoksa "LLM'den senaryo alınamadı" sayılır | Önceden LLM'in bütün senaryoları reddedilse de kaynak "LLM" görünüp aşama geçebiliyordu; bu da sessiz bir eksiklikti |

**Üçüncü CI bulgusu:** Aynı çalıştırmada eksik test analizi sekiz testsiz metot verdiği hâlde LLM yalnızca birine
(`CalendarService.planned`) iki öneri yazdı. Talimat "önemli olanları seç" diyordu; LLM bunu "birini seç" diye okudu.

| Karar | Gerekçe |
|---|---|
| Talimat "her eksik için en az 1, en fazla 2 öneri; hiçbirini atlama" oldu | Ajana verilen sekiz metot zaten kapsam raporuna göre en önemlileri; LLM'in ikinci bir eleme yapmasına gerek yok |
| Önerisiz eksik kalırsa istek bir kez, yalnızca o eksikler sayılarak yinelenir | Senaryo üretimindeki yaklaşımın aynısı: LLM'in çıktısı denetlenir, eksikse tamamlatılır; ikinci yanıttan yalnızca istenen eksiklerin önerileri alınır, böylece aynı metoda ikinci kez öneri eklenmez |

**Dördüncü CI bulgusu:** LLM zorunlu hâle geldikten sonraki ilk çalıştırmada senaryo isteği Groq'un dakikalık sınırına
takıldı (HTTP 429) ve aşama kırıldı. Ajan 3 ve 6 saniye bekleyerek üç kez denemişti; dakikalık sınır bu sürede
sıfırlanmıyor. Hemen ardından çalışan eksik test analizi başarılı oldu, yani günlük kota dolmamıştı.

| Karar | Gerekçe |
|---|---|
| 429'da bekleme 30 sn'den başlayıp 60 sn'ye çıkar, deneme sayısı 4 | Dakikalık pencere en geç bir dakikada sıfırlanır; en kötü durumda iş 2,5 dakika uzar, iş zaman aşımı (20 dk) içinde kalır. LLM zorunlu olduğuna göre geçici bir sınır pipeline'ı durdurmamalı |
