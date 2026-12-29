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
| E2E Test | ✅ | Integration Test'ten sonra: Docker Compose ile geçici PostgreSQL ve WireMock (sahte hava/şehir servisleri) başlatır, Build aşamasının jar'ını açar, hazır olmasını bekler ve 11 Selenium senaryosunu headless Chrome'da çalıştırır; senaryo sonuçlarını tablo olarak özetler | Pipeline durur; başarısız senaryonun ekran görüntüsü, sayfa HTML'i ve uygulama günlüğü saklanır |
| AI Agent Test | ✅ | E2E'den sonra aynı yalıtılmış ortamda Build jar'ını açar. Ajan LLM'e (varsayılan Groq) uygulamanın belgesini verip senaryo ürettirir, bunları repodaki 16 sabit senaryoyla birlikte çalışan uygulamada yürütür, 8 değişmez kuralla yargılar, sapmaları LLM'e yorumlatır ve raporu özet sayfasına yazar. Ardından **eksik test analizi**: Integration ve Unit aşamalarının kapsam ve test raporlarını alır, testsiz kalan metotları koduyla ve ilgili testlerin adlarıyla LLM'e verip eksik test durumlarını önerttirir. PR'larda iki rapor PR'a tek bir yorum olarak yazılır ve her commit'te güncellenir ([ai-agent/README.md](../ai-agent/README.md)) | **Kritik bulgu** (500, iç hata ayrıntısı, girişsiz erişim, rol ihlali, başkasının verisi) varsa durur. Eksik test analizi tavsiye niteliğindedir, durdurmaz. `main`'de (deploy öncesi) LLM'den senaryo alınamazsa da durur; PR'larda bu durumda yalnızca sabit senaryolar çalışır ve not düşülür |
| Hata Analizi (AI) | ✅ | Yalnızca yukarıdaki aşamalardan biri kırılırsa çalışır. Kırılan aşamaların test raporlarını, E2E ve AI aşamalarının hata kanıtlarını ve kırılan işlerin günlüklerini (GitHub API) toplar. AI ajanı gizli değerleri maskeler, kural tabanlı bir ilk bakış yapar ve LLM'e olası nedenleri, türlerini (kod / test / ortam) ve düzeltmeleri sorar; her öneri bir kanıta dayanmak zorunda. Rapor özet sayfasına ve PR'a ayrı bir yorum olarak yazılır ([ai-agent/README.md](../ai-agent/README.md#hata-analizi)) | Pipeline zaten kırılmıştır; bu iş deploy'u etkilemez, yalnızca nedeni bulmaya yardım eder |
| Deploy | ⏳ Gün 14 | Docker imajı → Render; ardından sağlık kontrolü | Sağlık kontrolü başarısızsa kırmızı |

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
| `e2e-failure-artifacts` | Yalnızca E2E başarısız olursa: ekran görüntüleri, sayfa HTML'leri, uygulama günlüğü |
| `ai-agent-report` | AI ajanının raporları (`rapor.md`, `eksik-testler.md`) ve LLM'in ürettiği senaryolar (`senaryolar.json`; yerelde yeniden oynatılabilir) |
| `ai-agent-app-log` | Yalnızca AI Agent Test başarısız olursa: uygulamanın günlüğü |
| `failure-analysis-report` | Yalnızca bir aşama kırılırsa: AI ajanının hata analizi (`hata-analizi.md`) |

Eşikler ve neyin ölçüldüğü: [TEST_STRATEJISI.md](TEST_STRATEJISI.md#kod-kapsamı-jacoco).

## Branch koruma

`main` dalına doğrudan push yapılmaz. Değişiklik bir branch'te yapılır, PR açılır, pipeline yeşil
olmadan PR birleştirilemez.

## Gizli bilgiler

API anahtarları koda yazılmaz; GitHub → Settings → Secrets and variables → Actions içinde saklanır ve
pipeline'a ortam değişkeni olarak verilir. Uygulamalar anahtarları günlüğe ya da rapora yazmaz.

| Ad | Tür | Kullanan | Not |
|---|---|---|---|
| `LLM_API_KEY` | Secret | AI Agent Test, Hata Analizi | Groq anahtarı. Fork'tan gelen PR'lara verilmez; o zaman yalnızca sabit senaryolar çalışır |
| `LLM_BASE_URL`, `LLM_MODEL` | Variable (isteğe bağlı) | AI Agent Test, Hata Analizi | Sağlayıcıyı ve modeli koda dokunmadan değiştirmek için (ör. Gemini); boşsa Groq ve `llama-3.3-70b-versatile` |

Test aşamaları gerçek hava servisine bağlanmaz (WireMock), bu yüzden OpenWeatherMap anahtarı yalnızca Deploy'da
gerekir.
