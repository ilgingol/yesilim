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
