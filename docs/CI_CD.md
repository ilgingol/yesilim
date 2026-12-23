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
| Unit Test | ✅ | İki paralel iş: **backend** `mvn test` (derleme + JUnit; rapor artifact olarak saklanır) ve **frontend** `npm ci` → tip denetimi → Vitest → üretim derlemesi | İkisinden biri kırmızıysa pipeline durur |
| Integration Test | ✅ | `mvn verify -DskipUnitTests=true`: entegrasyon testleri | Pipeline durur |
| E2E Test | ⏳ Gün 8–9 | Uygulamayı başlatır, Selenium ile headless Chrome'da senaryoları çalıştırır, hata anında ekran görüntüsü | Pipeline durur |
| AI Agent Test | ⏳ Gün 10–12 | Ajan senaryo üretir, çalıştırır, rapor yazar | Kritik hata varsa durur; LLM'e ulaşılamazsa "atlandı" diye raporlar |
| Deploy | ⏳ Gün 13 | Docker imajı → Render; ardından sağlık kontrolü | Sağlık kontrolü başarısızsa kırmızı |

## Branch koruma

`main` dalına doğrudan push yapılmaz. Değişiklik bir branch'te yapılır, PR açılır, pipeline yeşil
olmadan PR birleştirilemez.

## Gizli bilgiler

API anahtarları (LLM, deploy) koda yazılmaz; GitHub → Settings → Secrets içinde saklanır ve
pipeline'a ortam değişkeni olarak verilir.
