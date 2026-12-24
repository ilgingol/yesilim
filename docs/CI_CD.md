# CI/CD Pipeline

**Araç:** GitHub Actions – [`.github/workflows/ci.yml`](../.github/workflows/ci.yml)
**Tetikleyici:** `main`'e her push ve `main`'e açılan her Pull Request.

## Akış

```
Code Commit → Unit Test → Integration Test → E2E Test → AI Agent Test → Deploy
```

Her aşama bir öncekine bağlıdır (`needs:`). Bir aşama başarısız olursa sonraki aşamalar
**çalışmaz**, uygulama deploy **edilmez** ve hata GitHub'da kırmızı olarak raporlanır.

## Aşamalar

| Aşama | Durum | Ne yapar | Başarısız olursa |
|---|---|---|---|
| Code Commit | ✅ | Push / PR pipeline'ı başlatır | – |
| Unit Test | ✅ | İki paralel iş: **backend** `mvn test` (Checkstyle → derleme → JUnit → JaCoCo kapsam kapısı; test ve kapsam raporları artifact olarak saklanır) ve **frontend** `npm ci` → tip denetimi → Vitest → üretim derlemesi | Stil ihlali, başarısız test ya da iş mantığında unit kapsamı < %80 ise pipeline durur |
| Integration Test | ✅ | Unit Test işinin kapsam verisini alır, `mvn verify -DskipUnitTests=true` ile entegrasyon testlerini çalıştırır (veritabanı: sunucunun Docker'ında Testcontainers ile gerçek PostgreSQL 17; dış servisler: WireMock), unit + entegrasyon birleşik kapsamını ölçer | Başarısız test ya da birleşik kapsam < %80 ise pipeline durur |
| E2E Test | ✅ | Integration Test'ten sonra: Docker Compose ile geçici PostgreSQL ve WireMock (sahte hava/şehir servisleri) başlatır, uygulamayı arayüzüyle paketleyip (`-Pfrontend`) açar, hazır olmasını bekler ve 10 Selenium senaryosunu headless Chrome'da çalıştırır; senaryo sonuçlarını tablo olarak özetler | Pipeline durur; başarısız senaryonun ekran görüntüsü, sayfa HTML'i ve uygulama günlüğü saklanır |
| AI Agent Test | ⏳ Gün 10–12 | Ajan senaryo üretir, çalıştırır, rapor yazar | Kritik hata varsa durur; LLM'e ulaşılamazsa "atlandı" diye raporlar |
| Deploy | ⏳ Gün 13 | Docker imajı → Render; ardından sağlık kontrolü | Sağlık kontrolü başarısızsa kırmızı |

## Raporlar

Her çalıştırmanın sayfasında (Actions → çalıştırma) kapsam özeti ve E2E senaryo sonuçları tablo olarak görünür. İndirilebilir artifact'lar:

| Artifact | İçerik |
|---|---|
| `unit-test-reports` | JUnit (Surefire) sonuçları |
| `unit-coverage-report` | Unit kapsam raporu (HTML + CSV) |
| `integration-test-reports` | Entegrasyon (Failsafe) sonuçları |
| `coverage-report` | Entegrasyon ve birleşik kapsam raporları |
| `unit-coverage-data` | Ham kapsam verisi; yalnızca Integration Test işine aktarmak için, 1 gün saklanır |
| `e2e-test-reports` | E2E (Surefire) sonuçları, Türkçe senaryo adlarıyla |
| `e2e-failure-artifacts` | Yalnızca E2E başarısız olursa: ekran görüntüleri, sayfa HTML'leri, uygulama günlüğü |

Eşikler ve neyin ölçüldüğü: [TEST_STRATEJISI.md](TEST_STRATEJISI.md#kod-kapsamı-jacoco).

## Branch koruma

`main` dalına doğrudan push yapılmaz. Değişiklik bir branch'te yapılır, PR açılır, pipeline yeşil
olmadan PR birleştirilemez.

## Gizli bilgiler

API anahtarları (LLM, deploy) koda yazılmaz; GitHub → Settings → Secrets içinde saklanır ve
pipeline'a ortam değişkeni olarak verilir.
