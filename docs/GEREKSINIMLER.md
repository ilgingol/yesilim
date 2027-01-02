# Gereksinim Eşleştirme (İzlenebilirlik Matrisi)

Proje duyurusundaki her madde ve projede onu karşılayan parça.
Durum: ✅ tamamlandı · 🔄 kısmen · ⏳ planlandı (gün numarası [GELISTIRME_PLANI.md](GELISTIRME_PLANI.md)'ye göre)

Araçların neden seçildiği ve alternatifleri: [ARAC_SECIMLERI.md](ARAC_SECIMLERI.md) · AI ajanının mimarisi:
[AI_AJAN.md](AI_AJAN.md)

## 1. Teknolojik altyapı

| Duyurudaki madde | Projede karşılığı | Durum |
|---|---|---|
| Java | Java 21, Spring Boot 3.5 (`backend/`, `e2e-tests/`, `ai-agent/`) | ✅ |
| Web uygulaması | Spring Boot REST API + React arayüzü, tek jar; Render'da canlı | ✅ Canlı: https://yesilim.onrender.com |
| JUnit | JUnit 5 + Mockito + AssertJ | ✅ |
| Selenium | `e2e-tests/` – Selenium WebDriver, Page Object deseni | ✅ |
| CI/CD platformu ve otomasyon aracı | GitHub Actions (`.github/workflows/ci.yml`), Maven, Docker Compose; gerekçe ve alternatifler [ARAC_SECIMLERI.md](ARAC_SECIMLERI.md#cicd-platformu-github-actions) | ✅ Bütün aşamalar GitHub'da çalışıyor (29 Aralık'tan beri) |
| Ücretsiz / yerel LLM | CI'da ücretsiz Groq API, yerelde Ollama; OpenAI uyumlu tek istemci, sağlayıcı ayarla değişir | ✅ CI'da Groq (`openai/gpt-oss-120b`); Ollama ile üç görev yerelde denendi ([sonuçlar](AI_AJAN.md#yerel-modelle-deneme-ollama)) |

## 2. CI/CD aşamaları

### Genel kural

| Madde | Karşılığı | Durum |
|---|---|---|
| Akış: Code Commit → Build → Unit → Integration → E2E → AI Agent → Deploy | Pipeline'da her aşama ayrı job; sıra `needs:` ile zorunlu; paket Build'de bir kez üretilir, sonraki aşamalar aynı jar'ı sınar | ✅ Yedi aşama GitHub'da uçtan uca çalıştı; ilk canlı deploy 29 Aralık |
| Herhangi bir aşamada hata → süreç durur, deploy edilmez | `needs:` zinciri: önceki job kırılırsa sonrakiler çalışmaz; deploy en sonda ve yalnızca `main`'de | ✅ GitHub'da görüldü: `main`'de LLM'den senaryo alınamayınca AI aşaması kırıldı ve sonrası çalışmadı; Render ayarları eksikken Deploy kırıldı, yayın yapılmadı; "bilerek hata" provasında Unit Test kırılınca sonraki aşamalar çalışmadı ve branch koruma birleştirmeyi kilitledi |
| Hatanın raporlanması | GitHub Actions'ta kırmızı aşama + her aşamanın sonuç tablosu + test raporu artifact'ları + PR'a AI ajanı yorumu | ✅ PR'larda ajanın senaryo, eksik test ve hata analizi yorumları |

### 2.1 Code Commit

| Madde | Karşılığı | Durum |
|---|---|---|
| Kod değişikliklerinin Git ile yönetilmesi | Git; her aşama ayrı `feature/...` branch'i ve Pull Request ile, `main`'e doğrudan commit yok | ✅ Her gün ayrı Issue, branch ve Pull Request; CI yeşil olmadan birleştirme yok |
| Commit ve push | Conventional Commits biçiminde küçük, anlamlı commit'ler (`CLAUDE.md` kural 2) | ✅ |
| Push ile pipeline'ın otomatik tetiklenmesi | `on: push` ve `on: pull_request` (main) | ✅ |

### 2.2 Unit Test

| Madde | Karşılığı | Durum |
|---|---|---|
| Java sınıf/metotları için birim testleri | `*Test.java`: sulama kuralları, servisler, kimlik doğrulama, token, hava servisi okuma | ✅ 239 test, iş mantığında %95 kapsam |
| JUnit ile senaryolar | JUnit 5, `@DisplayName` ile Türkçe senaryo adları; test durumları sınır değer analizi, denklik sınıfları, karar tablosu ve durum geçişi ile seçildi ([TEST_STRATEJISI.md](TEST_STRATEJISI.md#test-tasarım-teknikleri)) | ✅ |
| Başarılı/başarısız sonuçların raporlanması | Her test aşaması çalıştırma sayfasına toplam/geçen/kırılan/atlanan tablosu ve kırılan testlerin adını ve nedenini yazar; Surefire raporları artifact; JaCoCo kapsam raporu | ✅ |
| Hata olursa pipeline'ın durması | `mvn test` başarısız → job kırmızı → sonraki aşamalar çalışmaz; kapsam < %80 ya da Checkstyle ihlali varsa da durur | ✅ |

### 2.3 Integration Test

| Madde | Karşılığı | Durum |
|---|---|---|
| Katmanlar arası etkileşim | `*IT.java`: Güvenlik → Controller → Service → Repository → DB gerçek Spring bağlamında | ✅ 163 test |
| Veritabanı entegrasyonu | Testcontainers ile **gerçek PostgreSQL** | ✅ Tüm entegrasyon testleri PostgreSQL 17'de; `DatabaseSchemaIT` migration'ları ve veritabanı kurallarını sınar |
| Servis entegrasyonu | Hava ve şehir arama istemcilerinin HTTP seviyesinde testi: unit testlerde MockRestServiceServer, uygulamanın tamamında WireMock (`ExternalServicesIT`); ana servis çökünce, yavaşlayınca, anahtar reddedilince ve bozuk yanıt verince yedeğe geçiş; önbellek | ✅ |
| API çağrıları ve veri akışı | MockMvc ile REST uçları: kayıt, giriş, JWT doğrulama, ekle, listele, güncelle, sula, sil, doğrulama hataları, 401/404/409 | ✅ |
| Entegrasyon hatalarının tespiti | Ayrı pipeline aşaması, ayrı rapor (Failsafe) | ✅ |

### 2.4 E2E Test

| Madde | Karşılığı | Durum |
|---|---|---|
| Kullanıcı senaryoları | 11 senaryo: üç rolün birlikte çalıştığı "Bahçıvana sor" (soru → yanıt ve öneri → öneriyi uygulama); üç adımlı kayıt → çıkış → tekrar giriş; bitki ekle → "Bugün" panelinde gör → "Suladım" → geçmişte gör; yağmurda erteleme (iç/dış mekân), kuru havada ertelememe; hatalı form, yanlış şifre, tekrar kayıt; giriş zorunluluğu, rol ayrımı, yöneticinin rol vermesi | ✅ |
| Web arayüzü işlemlerinin otomatik testi | Testler tarayıcıda gerçek arayüze tıklar, yazı yazar; yayına çıkacak paketin aynısı (arayüz jar'a gömülü) sınanır | ✅ |
| Selenium ile tarayıcı otomasyonu | Selenium WebDriver 4, Page Object deseni, CI'da headless Chrome; her senaryonun adım adım tarayıcı kaydı (GIF), hata anında ekran görüntüsü ve sayfa HTML'i | ✅ |
| Başlangıçtan sonuca doğrulama | Her senaryo uygulamanın açılışından sonucun ekranda görülmesine kadar | ✅ |

### 2.5 AI Agent Test

| Duyurudaki örnek görev | Ajanın karşılığı | Durum |
|---|---|---|
| Gereksinimleri analiz edip senaryo oluşturmak | `docs/MIMARI.md`'deki API, roller ve iş kurallarını LLM'e verir; LLM uç durum senaryolarını JSON olarak üretir, ajan geçersiz olanları eler | ✅ Gün 10 |
| Mevcut testleri inceleyip eksikleri bulmak | JaCoCo raporundan testsiz kalan metotları, JUnit raporlarından mevcut testlerin adlarını okur; kodu ve ilgili testleri LLM'e verip eksik test durumlarını önerttirir, kanıta (testsiz koda) dayanmayan önerileri atar | ✅ Gün 12 |
| Senaryoları uygulama üzerinde çalıştırmak | LLM'in senaryolarını ve 16 sabit senaryoyu çalışan uygulamanın API'sinde, her senaryo için yeni hesaplarla yürütür | ✅ Gün 10–11 |
| Beklenmeyen davranış / potansiyel hata tespiti | 8 değişmez kural (5 kritik: 500, iç hata ayrıntısı, girişsiz erişim, rol ihlali, başkasının verisi); sapmaları LLM yorumlar. İlk çalıştırmada gerçek bir hata buldu (boş 401/403 yanıtları), düzeltildi | ✅ Gün 10 |
| Sonuçları analiz edip anlamlı rapor üretmek | Markdown raporlar: çalıştırmanın özet sayfası, artifact ve PR yorumu (her commit'te güncellenir) | ✅ Gün 11–12 |
| Hata durumunda logları inceleyip nedeni değerlendirmek | Bir aşama kırılınca ayrı iş: kırılan testleri, uygulama ve iş günlüklerini toplar, gizli değerleri maskeler, LLM'e olası nedenleri ve düzeltmeleri sordurur; kanıta dayanmayan öneriyi atar | ✅ Gün 13; GitHub'da kırılan aşamalar için çalıştı. "Bilerek hata" provası nedeni yanlış bulduğunu gösterdi; kod değişikliği de kanıt olarak eklendi ([prova](AI_AJAN.md#bilerek-hata-provası)) |
| Ücretsiz LLM API veya yerel model | Groq (CI'da, ücretsiz) + Ollama (yerelde, anahtarsız); OpenAI uyumlu tek istemci, sağlayıcı ayarla değişir | ✅ CI'da Groq, yerelde Ollama; iki denemede bulunan sorunlar düzeltildi |
| "Kod üretim aracı değil, aktif test ajanı" | Ajan pipeline'ın bir aşaması: kendisi senaryo üretir, çalıştırır, karar verir; kritik bulguda pipeline durur ve deploy yapılmaz | ✅ |

### 2.6 Deploy

| Madde | Karşılığı | Durum |
|---|---|---|
| Otomatik build | Ayrı **Build** aşaması: Maven ile tek jar (React derlemesi içinde), bir kez üretilir; sonraki aşamalar aynısını sınar | ✅ |
| Paketleme ve dağıtım | `Dockerfile`: sınanan jar'ı yeniden derlemeden paketler (JRE, root olmayan kullanıcı, katmanlı); imaj `ghcr.io`'ya commit etiketiyle gönderilir | ✅ yerelde denendi (E2E ve ajan konteynere karşı geçti) |
| Test/canlı ortama deploy | Render'a otomatik deploy: yalnızca `main`'de ve tüm aşamalar yeşilse; deploy hook'una commit'e sabitlenmiş imaj verilir | ✅ https://yesilim.onrender.com |
| Deploy'un başarılı olduğunun doğrulanması | `saglik_kontrolu.sh`: yayındaki commit yeni commit mi, `/actuator/health` `UP` mı; duman testi (arayüz, API korumalı, iç bilgi kapalı). Doğrulanamazsa aşama kırılır | ✅ Canlıda: sürüm doğru, sağlık `UP`, duman testi geçti |

## 3. Kazanılması hedeflenen yetkinlikler

| Yetkinlik | Projede nerede |
|---|---|
| CI/CD pipeline tasarımı ve yönetimi | `.github/workflows/ci.yml`, [`docs/CI_CD.md`](CI_CD.md), [`docs/ARAC_SECIMLERI.md`](ARAC_SECIMLERI.md), branch koruma |
| Java ile web uygulaması | `backend/` |
| JUnit ile birim test | `backend/src/test/**/*Test.java` |
| Entegrasyon testi | `backend/src/test/**/*IT.java`, Testcontainers, WireMock |
| Selenium ile arayüz testi | `e2e-tests/` |
| Yapay zekâ ve LLM entegrasyonu | `ai-agent/` |
| AI Agent mimarisi | [`docs/AI_AJAN.md`](AI_AJAN.md) |
| Test sonuçlarının raporlanması ve analizi | Her aşamanın sonuç tablosu, test raporu artifact'ları, JaCoCo, AI ajanının senaryo, eksik test ve hata analizi raporları |
| Otomatik build, test ve deployment | Pipeline'ın tamamı |
