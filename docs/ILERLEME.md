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
