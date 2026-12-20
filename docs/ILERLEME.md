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
