# 🌿 Yeşilim – Bitki Bakım ve Takip Sistemi

[![CI/CD](https://github.com/ilgingol/yesilim/actions/workflows/ci.yml/badge.svg)](https://github.com/ilgingol/yesilim/actions/workflows/ci.yml)
![Testler](https://img.shields.io/badge/testler-549_uygulama_%2B_241_ajan-2e7d32)
![Kapsam](https://img.shields.io/badge/kapsam-%2598.7-2e7d32)
![Java](https://img.shields.io/badge/Java-21-5382a1)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.5-6db33f)
![React](https://img.shields.io/badge/React-19-149eca)

Bitkilerin sulama ve bakım takvimini **hava durumuna göre** takip eden bir web uygulaması.
**Canlı:** https://yesilim.onrender.com
"CI/CD ve Yapay Zekâ Destekli Yazılım Test Otomasyonu" dersi için geliştirildi.

Asıl odak uygulamanın kendisi değil, onu taşıyan hat: her değişiklik otomatik olarak derlenir, dört seviyede test
edilir, **yapay zekâ destekli bir test ajanından** geçer ve ancak her şey yeşilse yayına alınır.

<p align="center"><img src="docs/gorseller/bugun.png" alt="Bugün paneli: geciken işler, yağmur yüzünden ertelenen sulama ve kış dönemi" width="900"></p>

## Bir bakışta

| | |
|---|---|
| **Pipeline** | Code Commit → Build → Unit Test → Integration Test → E2E Test → AI Agent Test → Deploy. Bir aşama kırılırsa sonrakiler çalışmaz, deploy yapılmaz; AI ajanı kırılmanın olası nedenini yazar |
| **Testler** | 239 backend unit, 163 entegrasyon (gerçek PostgreSQL, sahte hava servisleri), 136 arayüz, 11 Selenium E2E senaryosu; satır kapsamı %98,7, kapı %80 |
| **AI test ajanı** | LLM'e uç durum senaryoları ürettirir, çalışan uygulamada yürütür ve **sabit kurallarla** yargılar; eksik testleri önerir; kırılan aşamaların günlüklerini inceler. Kendi 241 testi var |
| **Deploy** | Sınanan jar'ın aynısı Docker imajına konur, Render'a yayına aldırılır; yeni sürümün yayında ve sağlıklı olduğu doğrulanır |

## Pipeline

```mermaid
flowchart LR
    C([Code Commit]) --> B[Build<br/>Checkstyle · tek jar]
    B --> U1[Unit Test<br/>backend · %80 kapı]
    B --> U2[Unit Test<br/>arayüz · Vitest]
    B --> U3[AI Agent Unit Test]
    U1 & U2 & U3 --> I[Integration Test<br/>Testcontainers · WireMock]
    I --> E[E2E Test<br/>Selenium · headless Chrome]
    E --> A[AI Agent Test<br/>LLM senaryoları · değişmez kurallar]
    A --> D[Deploy<br/>Docker · Render · sağlık kontrolü]
    A -. herhangi bir aşama kırılırsa .-> H[Hata Analizi AI<br/>olası neden ve düzeltme]
```

Her aşama sonuçlarını çalıştırmanın özet sayfasına tablo olarak yazar; Pull Request'lerde AI ajanının raporları PR'a
yorum olarak düşer. Ayrıntılar: [docs/CI_CD.md](docs/CI_CD.md)

## AI test ajanı

Kod üretme aracı değil, pipeline'ın bir aşaması olan **aktif bir test ajanı** ([ai-agent/](ai-agent)). Temel ilkesi:
**LLM önerir, kod karar verir.**

| Görev | Ne yapar | Pipeline'ı durdurur mu |
|---|---|---|
| Senaryo testi | Uygulamanın belgesini okuyup LLM'e güvenlik, doğrulama, iş kuralı ve sağlamlık senaryoları ürettirir; denetleyip gerçek uygulamada çalıştırır; 16 sabit senaryoyla birlikte 8 değişmez kuralla yargılar | Kritik bulguda evet (5xx, iç ayrıntı sızıntısı, girişsiz erişim, rol ihlali, başkasının verisi) |
| Eksik test analizi | Kapsam raporundan testsiz kodu bulur, kodu ve mevcut testleri LLM'e verip eksik test durumlarını önerir | Hayır, tavsiye |
| Hata analizi | Kırılan aşamaların test raporlarını ve günlüklerini toplar, gizli değerleri maskeler, olası nedenleri kanıtıyla sıralar | Hayır; pipeline zaten kırılmıştır |

İlk çalıştırmada belge ile uygulama arasında **gerçek bir tutarsızlık** buldu (401/403 yanıtlarının gövdesi boştu);
hata düzeltildi ve artık her çalıştırmada sınanıyor. CI'da Groq, yerelde Ollama ile çalışır. Mimari, güvenlik
önlemleri ve sınırlar: [docs/AI_AJAN.md](docs/AI_AJAN.md)

## Ekran görüntüleri

<table>
  <tr>
    <td width="50%"><img src="docs/gorseller/bitkiler.png" alt="Bitkilerim: sonraki sulama ve gübreleme"><br><sub><b>Bitkilerim:</b> her bitkinin sonraki bakımı ve nedeni</sub></td>
    <td width="50%"><img src="docs/gorseller/bitki-detay.png" alt="Bitki detayı: yağmur yüzünden ertelenen sulama"><br><sub><b>Bitki detayı:</b> yağmur bekleniyor, dış mekândaki domatesin sulaması ertelendi</sub></td>
  </tr>
  <tr>
    <td><img src="docs/gorseller/takvim.png" alt="Bakım takvimi"><br><sub><b>Takvim:</b> yapılan, planlanan ve geciken bakımlar</sub></td>
    <td><img src="docs/gorseller/istatistik.png" alt="İstatistikler"><br><sub><b>İstatistik:</b> dönem seçimiyle bakım sayıları ve grafik</sub></td>
  </tr>
</table>

<p align="center"><img src="docs/gorseller/bugun-mobil.png" alt="Telefonda Bugün paneli" width="300"><br><sub>Telefonda alt menüyle</sub></p>

## Özellikler

- Kayıt ve giriş; her kullanıcı yalnızca kendi bitkilerini görür (Spring Security, JWT, BCrypt)
- Modern, mobil uyumlu React arayüzü (telefonda alt menü)
- **"Bugün" paneli:** bugün yapılacak bakım işleri (gecikenler önce), önümüzdeki 3 günde yaklaşanlar ve
  **havanın hangi bitkiyi nasıl etkilediği** (yağmurda erteleme, sıcakta öne çekme, mevsim)
- **Hava uyarıları:** don, kavurucu sıcak, fırtına ve sağanak için dış mekân bitkilerine özel uyarı ve öneri
- **Anlık hava:** şu anki ve hissedilen sıcaklık, günün en yüksek/en düşük değerleri, rüzgâr
- **Mevsime göre sulama:** kışın sulama aralıkları uzar, yazın kısalır
- **Bitki kataloğu:** 119 tür; seçince sulama/gübreleme aralığı otomatik dolar, ışık ihtiyacı, bakım zorluğu,
  evcil hayvanlar için zehirlilik uyarısı ve bakım ipucu gösterilir
- Her katalog türü için kendine özgü çizim (fotoğraf veya dış görsel yok), açık / karanlık tema
- **Bahçıvana sor:** bitkinin fotoğrafıyla soru sorulur, bahçıvan teşhis ve sulama önerisi yazar, öneri tek tuşla plana uygulanır
- **Roller:** Kullanıcı (bitkilerine bakar), Bahçıvan (soruları yanıtlar, bitki kataloğunu düzenler), Yönetici (kullanıcıları
  ve rolleri yönetir, genel özeti görür). Roller tamamen ayrıdır; her rolün kendi paneli vardır
- **Hesap ayarları:** her rol adını ve şifresini değiştirebilir (şifre değişiminde mevcut şifre istenir)
- **Haftalık plan:** önümüzdeki 7 günün havası ve bakım işleri yan yana
- **Kolay başlangıç:** üç adımlı kayıt (hesap, şehir, ilk bitki)
- **Bakım takvimi:** ay görünümünde yapılan, planlanan ve geciken sulama/gübrelemeler
- **İstatistikler:** dönem seçimiyle (1 hafta – 1 yıl) bakım sayıları, zamanında sulama oranı, döneme göre günlük,
  haftalık veya aylık grafik, sağlık dağılımı
- **Bakım günlüğü:** notlar, sağlık durumu (sağlıklı / ilgi istiyor / hasta), bitki fotoğrafı; ilgi bekleyen bitkiler Bugün panelinde
- Bitki ekleme, düzenleme, silme; "Suladım" / "Gübreledim" ile tek tıkla kayıt
- **Bakım geçmişi:** her bitkinin sulama ve gübreleme tarihçesi
- **Konum:** "Konumumu bul" ile en yakın il (81 il); şehir seçilmediyse Bugün sayfası hangi şehrin havasının gösterildiğini söyler
- Kullanıcının seçtiği şehre göre 5 günlük hava tahmini; ana servis [OpenWeatherMap](https://openweathermap.org),
  çökerse otomatik olarak yedek servis [Open-Meteo](https://open-meteo.com) kullanılır
- Hava durumuna göre akıllı sulama takvimi:
  - Dış mekân bitkileri için yağmurlu günlerde (≥ 5 mm) sulama ertelenir
  - Sıcak havalarda (≥ 30 °C) sulama bir gün öne çekilir
- JSON REST API (`/api/auth`, `/api/plants`, …), hatalar Türkçe ve RFC 7807 biçiminde
- Gübreleme takvimi: dış mekân bitkileri yağmurlu ve aşırı sıcak günlerde gübrelenmez

## Klasör yapısı

| Klasör | İçerik | Pipeline aşaması |
|---|---|---|
| [`backend/`](backend) | Spring Boot REST API + unit ve integration testler | Unit, Integration |
| [`frontend/`](frontend) | React + TypeScript arayüzü (Vite) ve Vitest testleri | Unit |
| [`e2e-tests/`](e2e-tests) | Selenium ile uçtan uca testler (Page Object) | E2E |
| [`ai-agent/`](ai-agent) | AI test ajanı: LLM ile senaryo üretir, uygulamada çalıştırır, kurallarla yargılar, rapor yazar; eksik testleri önerir, kırılan aşamaların olası nedenini yorumlar | AI Agent, Hata Analizi |
| [`docs/`](docs) | Plan, ilerleme, mimari, test stratejisi, CI/CD, AI ajanı, araç seçimleri, sunum notları | – |
| [`.github/workflows/`](.github/workflows) | GitHub Actions pipeline'ı | Hepsi |

## Teknolojiler

Java 21 · Spring Boot 3.5 · Spring Security (JWT) · Spring Data JPA · PostgreSQL 17 · Flyway · React 19 · TypeScript · Vite · Vitest · Testing Library · Docker · Docker Compose · Maven · JUnit 5 · Mockito · AssertJ · Testcontainers · WireMock · Selenium WebDriver · JaCoCo · Checkstyle · GitHub Actions · Groq / Ollama (LLM) · Render

## Çalıştırma

Gereksinimler: Java 21, Maven 3.9+, Docker (arayüz geliştirmek için ayrıca Node.js 22)

```bash
docker compose up -d        # yerel PostgreSQL (port 5433)
cd backend
mvn package -Pfrontend      # arayüzü derleyip jar'a gömer (Node.js'i Maven kendisi indirir)
java -jar target/yesilim-0.1.0.jar   # şema ilk açılışta Flyway ile oluşturulur
```

Tarayıcıda: http://localhost:8080

Docker ile (canlı ortamdaki imajın aynısı; yukarıdaki jar'ı paketler):

```bash
docker build -t yesilim .
docker run -p 8080:8080 -e DB_URL=jdbc:postgresql://host.docker.internal:5433/yesilim \
  -e DB_USERNAME=yesilim -e DB_PASSWORD=yesilim -e JWT_SECRET=<en-az-32-karakter> yesilim
```

Arayüz üzerinde çalışırken: backend `mvn spring-boot:run` ile açıkken `cd frontend && npm install && npm run dev`
(http://localhost:5173, değişiklikler anında görünür).

| Ortam değişkeni | Varsayılan | Açıklama |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5433/yesilim` | Veritabanı bağlantısı |
| `DB_USERNAME` / `DB_PASSWORD` | `yesilim` / `yesilim` | Yalnızca yerel Docker veritabanı için |
| `PORT` | `8080` | Uygulama portu |
| `OPENWEATHERMAP_API_KEY` | _(boş)_ | OpenWeatherMap anahtarı. Boşsa doğrudan yedek servis (Open-Meteo) kullanılır |
| `JWT_SECRET` | _(boş)_ | Token imzalama anahtarı, en az 32 karakter. Boşsa yerelde geçici anahtar üretilir; canlı ortamda zorunlu |
| `YESILIM_ADMIN_EMAILS` | _(boş)_ | İlk yöneticilerin e-postaları (virgülle ayrılmış). Bu adreslerle kayıt olan hesap yönetici olur; diğer rolleri yönetici verir |

Docker Compose değerleri `.env` dosyasından da okunabilir (örnek: [.env.example](.env.example)).

## Testler

```bash
cd backend
mvn test                            # Checkstyle + unit testler + unit kapsam kapısı (%80)
mvn verify -DskipUnitTests=true     # entegrasyon testleri (Docker açık olmalı: gerçek PostgreSQL'i Testcontainers açar)
mvn verify                          # hepsi + birleşik kapsam kapısı (%80)
                                    # rapor: target/site/jacoco-merged/index.html

cd frontend
npm test                            # arayüz testleri (Vitest)

cd e2e-tests                        # uçtan uca testler (Selenium, Chrome); önce geçici ortam ve uygulama açılır:
mvn test -De2e.baseUrl=http://localhost:8090   # adımlar: e2e-tests/README.md
```

Ayrıntılar: [docs/TEST_STRATEJISI.md](docs/TEST_STRATEJISI.md)

## Durum

Uygulama, testler, pipeline ve AI ajanı tamam; uygulama Render'da canlı (https://yesilim.onrender.com) ve `main`'e her
birleştirmede, bütün aşamalar yeşilse kendiliğinden güncelleniyor. Günlük plan ve durum:
[docs/GELISTIRME_PLANI.md](docs/GELISTIRME_PLANI.md) · kararlar ve gerekçeleri: [docs/ILERLEME.md](docs/ILERLEME.md)

## Belgeler

| Belge | İçerik |
|---|---|
| [GELISTIRME_PLANI.md](docs/GELISTIRME_PLANI.md) | Günlük plan, aşamalar ve durumları |
| [GEREKSINIMLER.md](docs/GEREKSINIMLER.md) | Proje duyurusundaki her madde ve projede karşılığı |
| [ILERLEME.md](docs/ILERLEME.md) | Günlük ilerleme, kararlar ve gerekçeleri |
| [MIMARI.md](docs/MIMARI.md) | Katmanlar, veritabanı, güvenlik, sulama kuralları, REST API |
| [TEST_STRATEJISI.md](docs/TEST_STRATEJISI.md) | Test piramidi, test seviyeleri, mevcut testler |
| [CI_CD.md](docs/CI_CD.md) | Pipeline aşamaları ve durdurma kuralları |
| [AI_AJAN.md](docs/AI_AJAN.md) | AI test ajanının mimarisi: görevler, LLM'in ve kodun rolü, güvenlik önlemleri, sınırlar |
| [ARAC_SECIMLERI.md](docs/ARAC_SECIMLERI.md) | Kullanılan araçlar, alternatifleri ve seçim gerekçeleri |
| [SUNUM_NOTLARI.md](docs/SUNUM_NOTLARI.md) | Demo akışı ve sık sorulan sorular |
