# CI/CD Pipeline

**Araç:** GitHub Actions – [`.github/workflows/ci.yml`](../.github/workflows/ci.yml)
**Tetikleyici:** `main`'e her push ve `main`'e açılan her Pull Request.

## Akış

```
Code Commit → Build → Unit Test → Integration Test → E2E Test → AI Agent Test → Deploy
```

Her aşama bir öncekine bağlıdır (`needs:`). Bir aşama başarısız olursa sonraki aşamalar
**çalışmaz**, uygulama deploy **edilmez** ve hata GitHub'da kırmızı olarak raporlanır.

## Aşamalar

| Aşama | Durum | Ne yapar | Başarısız olursa |
|---|---|---|---|
| Code Commit | ✅ | Push / PR pipeline'ı başlatır | – |
| Build | ✅ | `mvn package -Pfrontend -DskipUnitTests=true`: Checkstyle → derleme → arayüzün tip denetimi ve üretim derlemesi → API ile arayüzü içeren **tek jar**. E2E ve AI ajan modülleri de derlenir. Jar artifact olarak saklanır; E2E ve AI Agent aşamaları (ve Deploy) bu jar'ın **aynısını** kullanır, paket bir daha üretilmez | Stil ihlali ya da derleme hatası varsa hiçbir test çalışmaz |
| Unit Test | ✅ | Üç paralel iş: **backend** `mvn test` (JUnit → JaCoCo kapsam kapısı), **frontend** `npm ci` → tip denetimi → Vitest, **AI ajan** modülünün kendi testleri (`ai-agent`, `mvn test`; LLM ve uygulama yerine WireMock). Her iş geçen/kırılan testleri özet sayfasına tablo olarak yazar; kırılan testin adı ve nedeni tabloda görünür | Başarısız test, iş mantığında unit kapsamı < %80 ya da ajan modülünün kapsamı < %80 ise pipeline durur |
| Integration Test | ✅ | Unit Test işinin kapsam verisini alır, `mvn verify -DskipUnitTests=true` ile entegrasyon testlerini çalıştırır (veritabanı: sunucunun Docker'ında Testcontainers ile gerçek PostgreSQL 17; dış servisler: WireMock), unit + entegrasyon birleşik kapsamını ölçer | Başarısız test ya da birleşik kapsam < %80 ise pipeline durur |
| E2E Test | ✅ | Integration Test'ten sonra: Docker Compose ile geçici PostgreSQL ve WireMock (sahte hava/şehir servisleri) başlatır, Build aşamasının jar'ını açar, hazır olmasını bekler ve 11 Selenium senaryosunu headless Chrome'da çalıştırır; senaryo sonuçlarını tablo olarak özetler. Tarayıcının ekranı her senaryoda adım adım kaydedilir (GIF, `e2e-browser-recordings`); test geçse de tarayıcının ne yaptığı görülür | Pipeline durur; başarısız senaryonun ekran görüntüsü, sayfa HTML'i ve uygulama günlüğü saklanır |
| AI Agent Test | ✅ | E2E'den sonra aynı yalıtılmış ortamda Build jar'ını açar. Ajan LLM'e (varsayılan Groq) uygulamanın belgesini verip senaryo ürettirir, bunları repodaki 16 sabit senaryoyla birlikte çalışan uygulamada yürütür, 8 değişmez kuralla yargılar, sapmaları LLM'e yorumlatır ve raporu özet sayfasına yazar. Ardından **eksik test analizi**: Integration ve Unit aşamalarının kapsam ve test raporlarını alır, testsiz kalan metotları koduyla ve ilgili testlerin adlarıyla LLM'e verip eksik test durumlarını önerttirir. PR'larda iki rapor PR'a tek bir yorum olarak yazılır ve her commit'te güncellenir ([ai-agent/README.md](../ai-agent/README.md)) | **Kritik bulgu** (500, iç hata ayrıntısı, girişsiz erişim, rol ihlali, başkasının verisi) varsa durur. Eksik test analizi tavsiye niteliğindedir, durdurmaz. `main`'de (deploy öncesi) LLM'den senaryo alınamazsa da durur; PR'larda bu durumda yalnızca sabit senaryolar çalışır ve not düşülür |
| Hata Analizi (AI) | ✅ | Yalnızca diğer aşamalardan biri (Deploy dahil) kırılırsa çalışır. Kırılan aşamaların test raporlarını, E2E ve AI aşamalarının hata kanıtlarını, kırılan işlerin günlüklerini (GitHub API) ve bu çalıştırmadaki kod değişikliğini (`git diff`) toplar. AI ajanı gizli değerleri maskeler, kural tabanlı bir ilk bakış yapar ve LLM'e olası nedenleri, türlerini (kod / test / ortam) ve düzeltmeleri sorar; her öneri bir kanıta dayanmak zorunda. Rapor özet sayfasına ve PR'a ayrı bir yorum olarak yazılır ([ai-agent/README.md](../ai-agent/README.md#hata-analizi)) | Pipeline zaten kırılmıştır; bu iş deploy'u etkilemez, yalnızca nedeni bulmaya yardım eder |
| Deploy | ✅ canlı: https://yesilim.onrender.com | Yalnızca `main`'e push'ta ve önceki bütün aşamalar yeşilse. Build aşamasının jar'ı Docker imajına konur (yeniden derlenmez), `ghcr.io`'ya gönderilir, Render'a bu imajı yayına alması söylenir; ardından yeni commit'in yayında ve sağlıklı olduğu doğrulanır (aşağıda "Deploy") | Ayar eksikse, Render isteği reddederse ya da yeni sürüm 15 dakikada sağlıklı olarak yayına çıkmazsa kırmızı; Hata Analizi de çalışır |

## Raporlar

Her çalıştırmanın sayfasında (Actions → çalıştırma → Summary) her aşamanın tablosu görünür: paket bilgisi, her test
grubunun toplam/geçen/kırılan/atlanan sayısı ve süresi, kırılan testlerin adı ve nedeni, kapsam oranları, E2E
senaryolarının tek tek sonucu ve AI ajanının raporu. Tabloları [`.github/scripts/test_ozeti.py`](../.github/scripts/test_ozeti.py)
JUnit XML raporlarından (Surefire, Failsafe, Vitest) üretir. İndirilebilir artifact'lar:

| Artifact | İçerik |
|---|---|
| `app-jar` | Build aşamasının ürettiği jar (API + arayüz); sonraki aşamalar bunu kullanır, 7 gün saklanır |
| `unit-test-reports` | JUnit (Surefire) sonuçları |
| `frontend-test-reports` | Arayüz testlerinin (Vitest) JUnit XML raporu |
| `agent-unit-test-reports` | AI ajan modülünün kendi testlerinin sonuçları |
| `unit-coverage-report` | Unit kapsam raporu (HTML + CSV) |
| `integration-test-reports` | Entegrasyon (Failsafe) sonuçları |
| `coverage-report` | Entegrasyon ve birleşik kapsam raporları |
| `unit-coverage-data` | Ham kapsam verisi; yalnızca Integration Test işine aktarmak için, 1 gün saklanır |
| `e2e-test-reports` | E2E (Surefire) sonuçları, Türkçe senaryo adlarıyla |
| `e2e-browser-recordings` | Her Selenium senaryosunun tarayıcı kaydı (GIF): her sayfa açılışı ve her tıklamadan önceki ekran, tıklanan öğe kırmızı çerçeveli, adım karenin altında yazılı |
| `e2e-failure-artifacts` | Yalnızca E2E başarısız olursa: ekran görüntüleri, sayfa HTML'leri, uygulama günlüğü |
| `ai-agent-report` | AI ajanının raporları (`rapor.md`, `eksik-testler.md`) ve LLM'in ürettiği senaryolar (`senaryolar.json`; yerelde yeniden oynatılabilir) |
| `ai-agent-app-log` | Yalnızca AI Agent Test başarısız olursa: uygulamanın günlüğü |
| `failure-analysis-report` | Yalnızca bir aşama kırılırsa: AI ajanının hata analizi (`hata-analizi.md`) |

Eşikler ve neyin ölçüldüğü: [TEST_STRATEJISI.md](TEST_STRATEJISI.md#kod-kapsamı-jacoco).

## Deploy

```
app-jar (Build) ──► Docker imajı ──► ghcr.io/ilgingol/yesilim:<commit> ──► Render deploy hook (imgURL) ──► sağlık kontrolü
                    (Dockerfile)      (GitHub Container Registry)          (Render yeni sürümü sağlıklı      (yeni commit yayında mı,
                                                                            olunca trafiğe açar)              çalışıyor mu?)
```

- **Sınanan paket yayına çıkar:** [`Dockerfile`](../Dockerfile) derleme yapmaz; Build aşamasının ürettiği ve bütün
  test aşamalarından geçen jar'ı paketler. Render da imajı kendisi üretmez, hazır imajı çeker.
- **İmaj:** `eclipse-temurin:21-jre-alpine` tabanlı, root olmayan kullanıcı, Spring Boot katmanları (bağımlılıklar
  ayrı katmanda; yeni sürümde yalnızca ~2,5 MB'lık uygulama katmanı değişir). Commit kimliği imaja `APP_COMMIT`
  olarak yazılır.
- **Sağlık uçları:** Yalnızca `/actuator/health` (`{"status":"UP"}`, veritabanı bağlantısı dahil, ayrıntısız) ve
  `/actuator/info` (yayındaki commit) açıktır; diğer Actuator uçları kapalıdır (`ActuatorIT`).
- **Doğrulama:** [`saglik_kontrolu.sh`](../.github/scripts/saglik_kontrolu.sh) `/actuator/info`'daki commit yeni
  commit olana ve sağlık `UP` olana kadar bekler. Render yeni sürüm sağlıklı olana kadar eskisini sunduğu için
  yalnızca `UP` görmek yetmez; eski sürüm hâlâ yayındaysa aşama kırılır. Ardından duman testi: arayüz açılıyor mu,
  API giriş istemeden veri veriyor mu (`401` beklenir), iç bilgi kapalı mı. Sonuç özet sayfasına tablo olarak
  yazılır.
- **Sıra:** Art arda iki merge'de deploy'lar sırayla yapılır (`concurrency`), yarıda kesilen deploy olmaz.
- Yerelde denendi: imaj E2E ortamına bağlanıp konteynerde çalıştırıldı; 11 Selenium senaryosu ve ajanın 16 sabit
  senaryosu (54 adım) konteynere karşı geçti, sağlık kontrolü betiği doğru sürüm / eski sürüm / kapalı sunucu
  durumlarında denendi, deploy isteği sahte bir deploy hook'una karşı CI'daki hâliyle çalıştırıldı.

### Deploy kurulumu (bir kez)

1. **İlk imaj:** Deploy aşaması imajı Render ayarlarından önce oluşturup `ghcr.io/ilgingol/yesilim`'e gönderir. Bu yüzden
   `main`'e ilk birleştirmede imaj oluşur, aşama ise "RENDER_DEPLOY_HOOK_URL tanımlı değil" diyerek kırılır (beklenen).
2. **İmajın görünürlüğü:** GitHub → Packages → `yesilim` → Package settings → Public (repo zaten açık). Ya da Render'a
   `read:packages` yetkili bir erişim anahtarıyla kayıt bilgisi eklenir.
3. **Render'da veritabanı:** PostgreSQL oluşturulur; bağlantı bilgileri web servisine ortam değişkeni olarak verilir.
4. **Render'da web servisi:** "Existing Image" → `ghcr.io/ilgingol/yesilim:latest`. Health Check Path:
   `/actuator/health`. Auto-Deploy kapalı (deploy'u pipeline yapar). Ortam değişkenleri: `DB_URL`
   (`jdbc:postgresql://…`), `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` (en az 32 karakter, rastgele),
   `OPENWEATHERMAP_API_KEY`, `YESILIM_ADMIN_EMAILS`.
5. **GitHub:** `RENDER_DEPLOY_HOOK_URL` secret'ı (Render → servis → Settings → Deploy Hook) ve `APP_URL` değişkeni
   (ör. `https://yesilim.onrender.com`). Ardından kırılan Deploy aşaması yeniden çalıştırılır.
6. **Branch koruma:** zorunlu kontrollere bütün aşamalar eklenir.

Bu ayarlar yapılmadan `main`'e gelen push'ta Deploy aşaması sessizce atlanmaz; neyin eksik olduğunu yazarak kırılır.

## Branch koruma

`main` dalına doğrudan push yapılmaz. Değişiklik bir branch'te yapılır, PR açılır, pipeline yeşil
olmadan PR birleştirilemez.

## Gizli bilgiler

API anahtarları koda yazılmaz; GitHub → Settings → Secrets and variables → Actions içinde saklanır ve
pipeline'a ortam değişkeni olarak verilir. Uygulamalar anahtarları günlüğe ya da rapora yazmaz.

| Ad | Tür | Kullanan | Not |
|---|---|---|---|
| `LLM_API_KEY` | Secret | AI Agent Test, Hata Analizi | Groq anahtarı. Fork'tan gelen PR'lara verilmez; o zaman yalnızca sabit senaryolar çalışır |
| `LLM_BASE_URL`, `LLM_MODEL` | Variable (isteğe bağlı) | AI Agent Test, Hata Analizi | Sağlayıcıyı ve modeli koda dokunmadan değiştirmek için (ör. Gemini); boşsa Groq ve `openai/gpt-oss-120b` |
| `RENDER_DEPLOY_HOOK_URL` | Secret | Deploy | Render'ın deploy hook adresi; içindeki anahtar deploy başlatma yetkisi verir |
| `APP_URL` | Variable | Deploy | Canlı adres; sağlık kontrolü ve GitHub'daki "production" ortamının bağlantısı |
| `GITHUB_TOKEN` | Otomatik | Deploy | İmajı `ghcr.io`'ya göndermek için (`packages: write`); ayrıca tanımlanmaz |

Test aşamaları gerçek hava servisine bağlanmaz (WireMock), bu yüzden OpenWeatherMap anahtarı yalnızca canlı ortamda
gerekir ve GitHub'a değil, doğrudan Render'ın ortam değişkenlerine girilir. Aynısı veritabanı şifresi ve
`JWT_SECRET` için geçerlidir: pipeline bunları hiç görmez.
