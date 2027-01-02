# Geliştirme Planı

**Süre:** 20 Aralık 2026 – 6 Ocak 2027 (teslim: 6 Ocak 2027)
**Çalışma kuralı:** Her iş bir GitHub Issue'dur, ayrı bir branch'te yapılır ve Pull Request ile `main`'e girer.
`main`'e CI testlerinden geçmemiş kod giremez. Her aşama bitince durum bu tabloya ve
[ILERLEME.md](ILERLEME.md)'ye işlenir.

## Hedef: teslimde

- **Uygulama:** Kayıt/giriş, "Bugün" paneli, şehre göre 7 günlük hava durumu, hava durumuna göre
  sulama ve gübreleme takvimi, bakım geçmişi, React arayüzü, internette canlı.
- **CI/CD:** `Build + Kod kalitesi → Unit → Integration → E2E → AI Agent → Deploy → Sağlık kontrolü`,
  herhangi bir aşama kırılırsa deploy yapılmaz.
- **AI test ajanı:** Gereksinimden senaryo üretir, API'ye karşı çalıştırır, sonuçları doğrular,
  eksik testleri bulur, rapor yazar, hata loglarını yorumlar.

Duyurudaki her maddenin projede nerede karşılandığı: [GEREKSINIMLER.md](GEREKSINIMLER.md)

## Aşamalar

| Gün | Tarih | Aşama | İçerik | Durum |
|---|---|---|---|---|
| 1 | 20–21 Ara | 0. Temel | Proje iskeleti, sulama kuralları, unit + integration testler, CI (Unit → Integration), klasör yapısı, belgeler, GitHub, branch koruma, Issues/Project panosu | ✅ (Issues panosu ertelendi) |
| 2 | 22 Ara | 1a. Veritabanı | PostgreSQL + Flyway migration'ları, docker-compose ile yerel ortam | ✅ 20 Ara |
| 3 | 23 Ara | 1b. Güvenlik | Kayıt/giriş (Spring Security + JWT), kullanıcı yalnızca kendi bitkilerini görür | ✅ 20 Ara |
| 4 | 24 Ara | 1c. Özellikler | Hava durumu: OpenWeatherMap (ana) + Open-Meteo (yedek, otomatik geçiş); şehir seçimi; gübreleme takvimi | ✅ 20 Ara |
| 5 | 25 Ara | 1d. Özellikler + Arayüz | Bakım geçmişi, "Bugün" paneli, React arayüzü | ✅ 21 Ara |
| 5b | 21 Ara | 1e. Zenginleştirme | Bitki kataloğu + tasarım ✅, hava uyarıları + mevsime göre sulama ✅, notlar/sağlık/fotoğraf ✅, takvim + istatistik ✅ | ✅ |
| 5c | 21 Ara | 1f. Roller | Kullanıcı / Bahçıvan / Yönetici rolleri (V9, V10): bahçıvan kataloğu, yönetici kullanıcıları ve rolleri yönetir; yetki testleri. Üç sütunlu giriş, üç adımlı kayıt | ✅ |
| 5d | 21 Ara | 1g. Danışma + görünüm | "Bahçıvana sor" (V11), ayrı bahçıvan ve yönetici panelleri, girişte rol seçimi, konum seçimi ("Konumumu bul", V12), yeni renkler, haftalık plan, bitki filtreleri. **Özellik geliştirme burada bitti** | ✅ |
| 5e | 22–23 Ara | 1h. Gözden geçirme | Giriş denemesi sınırı, Türkçe hata yanıtları, tam rol ayrımı, Bugün'de "hava ve bitkiler" bölümü, kullanıcının isteğiyle 119 türlük resimli katalog (V13) ve hesap ayarları (ad, şifre), tek sağlık seçici, döneme göre istatistik grafiği | ✅ (V13 PostgreSQL'de Gün 7'de doğrulandı) |
| 6 | 26 Ara | 2a. Unit test + kalite | Unit testlerin tamamlanması, JaCoCo kapsam eşiği (%80), Checkstyle | ✅ 24 Ara |
| 7 | 27 Ara | 2b. Integration | Testcontainers (gerçek PostgreSQL), WireMock (hava servisi) | ✅ 24 Ara |
| 8–9 | 28–29 Ara | 3. E2E | `e2e-tests/` modülü, Selenium, Page Object deseni, headless Chrome, hata anında ekran görüntüsü | ✅ 24 Ara |
| 10 | 24 Ara | 4a. AI ajanı | `ai-agent/` modülü: LLM ile senaryo üretme, denetleme, uygulamada çalıştırma, değişmez kurallarla yargılama, rapor. İlk bulgusu (boş 401/403 yanıtları) düzeltildi | ✅ 24 Ara |
| 11 | 25 Ara | 4b. Pipeline'ı tamamlama | Ayrı **Build** aşaması (paket bir kez üretilir; E2E, AI ve Deploy aynı paketi kullanır); Unit ve Integration aşamalarında geçen/kırılan testlerin özet sayfasında tablosu; **AI Agent Test** aşaması; repoda sabit senaryo seti (LLM'e ulaşılamasa da AI aşaması test yapar), `main`'de LLM anahtarı yoksa aşama kırılır; E2E ve ajanın GitHub'da ilk çalışması; Groq ile gerçek deneme | ✅ 29 Ara: GitHub'da çalıştı; Build ayrı aşama, Unit ve Integration sonuç tabloları, AI aşaması Groq ile |
| 12 | 26 Ara | 4c. Eksik test analizi | Ajan JaCoCo raporunu ve test adlarını okuyup eksik test durumlarını listeler; rapor PR'a yorum olarak da yazılır | ✅ 29 Ara: GitHub'da Groq ile çalıştı, öneriler PR yorumunda (ör. 7 eksik test önerisi); yerelde Ollama ile de denendi |
| 13 | 27 Ara | 4d. Hata günlüğü analizi | Bir aşama kırıldığında ayrı bir iş, o aşamanın test raporlarını ve günlüğünü LLM'e verip olası nedeni özet sayfasına yazar; "bilerek hata" ile denenir | ✅ 29 Ara: GitHub'da çalıştı · 2 Oca: "bilerek hata" provası nedeni yanlış bulduğunu gösterdi; kod değişikliği (`git diff`) kanıt olarak eklendi |
| 14 | 28 Ara | 5. Deploy | Dockerfile, Render'a otomatik deploy (yalnızca `main`'de ve tüm aşamalar yeşilse), deploy sonrası sağlık kontrolü, branch korumasında zorunlu kontroller | ✅ 29 Ara: canlı (https://yesilim.onrender.com); ilk kurulum için imaj Render ayarlarından önce gönderiliyor · 30 Ara: branch korumasında 7 zorunlu kontrol |
| 15 | 29 Ara | 6. Belgeler | `docs/AI_AJAN.md` (ajan mimarisi), "Araç seçimleri ve alternatifler" (GitHub Actions/Jenkins, Selenium/Playwright, Groq/Gemini/Ollama …), GEREKSINIMLER.md'nin son hâli, kalan işlerin Issue kayıtları | ✅ 27 Ara: AI_AJAN.md, ARAC_SECIMLERI.md, GEREKSINIMLER.md ve sunum notları · 29 Ara: her gün Issue + PR ile GitHub'a alındı |
| 16 | 30 Ara | 7. Vitrin | README rozetleri, şemalar, demo GIF, "bilerek hata" provası | ✅ 27 Ara: README yenilendi (rozetler, pipeline şeması, AI ajanı özeti, 6 ekran görüntüsü); duyuruya karşı kontrol · 30 Ara: "bilerek hata" provası GitHub'da (Unit Test kırıldı, sonrası durdu, birleştirme kilitlendi) |
| — | 31 Ara–5 Oca | Yedek | Duyuruya karşı son kontrol, sunum provası, son düzeltmeler | ⏳ |
| — | 6 Oca | Teslim | | |

## Hedef klasör yapısı

```
yesilim/
├── backend/          Spring Boot REST API + unit ve integration testler
├── frontend/         React arayüzü
├── e2e-tests/        Selenium testleri (Page Object)
├── ai-agent/         AI test ajanı
├── docs/             Plan, ilerleme, mimari, test stratejisi, CI/CD, AI ajanı, sunum notları
├── .github/workflows/ci.yml
├── docker-compose.yml
├── CLAUDE.md
└── README.md
```

Her klasör pipeline'daki bir aşamaya karşılık gelir.

## Bilerek kapsam dışı bırakılanlar

- Mobil uygulama, push bildirimi, e-posta gönderimi (süreye sığmaz; test sürecine katkısı az).
- Çoklu dil desteği.
