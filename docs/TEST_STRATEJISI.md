# Test Stratejisi

## Test piramidi

```
            ▲   AI Agent   – LLM'in ürettiği uç durum senaryoları
           ▲▲▲  E2E        – Selenium, kullanıcı gözünden (az, yavaş, gerçekçi)
         ▲▲▲▲▲  Integration – katmanlar birlikte, gerçek veritabanı
      ▲▲▲▲▲▲▲▲  Unit       – tek sınıf, izole (çok, hızlı)
```

Altta çok sayıda hızlı test, yukarı çıktıkça daha az ama daha gerçekçi test.

## Seviyeler

| Seviye | Ne test edilir | Sahte (mock) olan | Araç | Dosya adı | Komut |
|---|---|---|---|---|---|
| Unit | Tek bir sınıf | Tüm bağımlılıklar | JUnit 5, Mockito, AssertJ | `*Test.java` | `mvn test` |
| Integration | Controller → Service → Repository → DB zinciri | Yalnızca dış hava servisi | Spring Boot Test, MockMvc, H2 (→ Testcontainers) | `*IT.java` | `mvn verify -DskipUnitTests=true` |
| E2E | Tarayıcıdan kullanıcı akışları | Yalnızca dış hava servisi | Selenium | `e2e-tests/` | _Gün 8_ |
| AI Agent | LLM'in ürettiği senaryolar | – | Ücretsiz LLM API / Ollama | `ai-agent/` | _Gün 10_ |

## Mevcut testler (19)

Entegrasyon testlerinde şema, üretimle aynı Flyway migration'larıyla oluşturulur (H2, PostgreSQL kipi).

| Sınıf | Seviye | Sayı | Kapsadığı |
|---|---|---|---|
| `WateringSchedulerTest` | Unit | 8 | Normal takvim, gecikme, yağmurda erteleme, art arda yağmur, iç mekân, eşik altı yağış, sıcakta öne çekme, bugünden önceye çekmeme |
| `PlantServiceTest` | Unit | 3 | "Suladım", olmayan bitki, takvimin hava tahminiyle hesaplanması |
| `OpenMeteoWeatherServiceTest` | Unit | 2 | Hava API yanıtının okunması, eksik veri |
| `PlantApiIT` | Integration | 6 | Ekle + listele, hava tahmininin plana etkisi, geçersiz veri (400), çok uzun isim (400), sula + sil + 404, ana sayfa |

## İlkeler

- **Deterministik testler:** "Bugün" `Clock` ile sabitlenir, dış hava servisi sahtesiyle değiştirilir.
  Test her gün, her makinede aynı sonucu verir.
- **Her test kendi verisini hazırlar:** Entegrasyon testleri başta veritabanını temizler.
- **Sınır değerler test edilir:** Örneğin yağış eşiğinin hemen altı (4.9 mm) erteleme yapmamalı.
- **Hedef:** Satır kapsamı ≥ %80 (Gün 6'dan itibaren pipeline bunu zorunlu tutacak).
