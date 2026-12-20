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

## Mevcut testler (49)

Entegrasyon testlerinde şema, üretimle aynı Flyway migration'larıyla oluşturulur (H2, PostgreSQL kipi).
Entegrasyon testleri gerçek güvenlik yapılandırmasıyla çalışır: kullanıcı API üzerinden kayıt olur,
giriş yapar ve aldığı gerçek JWT ile istek gönderir. Ortak hazırlık `ApiIntegrationTest` temel sınıfındadır.

| Sınıf | Seviye | Sayı | Kapsadığı |
|---|---|---|---|
| `WateringSchedulerTest` | Unit | 8 | Normal takvim, gecikme, yağmurda erteleme, art arda yağmur, iç mekân, eşik altı yağış, sıcakta öne çekme, bugünden önceye çekmeme |
| `PlantServiceTest` | Unit | 7 | "Suladım", olmayan bitki, başkasının bitkisi, sahip atama, güncellemede kimlik/sahip korunması, takvim hesabı, bitki yoksa hava servisinin çağrılmaması |
| `UserServiceTest` | Unit | 3 | E-posta normalizasyonu ve BCrypt özeti, aynı e-postayla kayıt, Türkçe yerel ayardan bağımsızlık |
| `AuthServiceTest` | Unit | 3 | Doğru bilgiyle token, yanlış şifre, kayıtsız e-postada aynı hata |
| `TokenServiceTest` | Unit | 4 | Token içeriği ve süresi, başka anahtarla imzalı token reddi, kısa anahtar reddi, anahtar yoksa rastgele anahtar |
| `OpenMeteoWeatherServiceTest` | Unit | 2 | Hava API yanıtının okunması, eksik veri |
| `PlantApiIT` | Integration | 7 | Ekle + listele, hava tahmininin plana etkisi, alan bazlı doğrulama hataları, çok uzun isim, güncelle + sula + sil + 404, token'sız erişim (401), kullanıcılar arası izolasyon |
| `AuthApiIT` | Integration | 7 | Kayıt (şifre özeti dönmez), tekrar kayıt (409), geçersiz kayıt (400), giriş + `/me`, hatalı girişte aynı yanıt, değiştirilmiş token, süresi dolmuş token |
| `WebSecurityIT` | Integration | 8 | Girişsiz yönlendirme, açık sayfalar, formla kayıt + giriş, tekrar kayıt hatası, yanlış şifre, CSRF'siz form reddi, web'de eklenen bitkinin izolasyonu, çıkış |

## İlkeler

- **Deterministik testler:** "Bugün" `Clock` ile sabitlenir, dış hava servisi sahtesiyle değiştirilir.
  Test her gün, her makinede aynı sonucu verir.
- **Her test kendi verisini hazırlar:** Entegrasyon testleri başta veritabanını temizler.
- **Sınır değerler test edilir:** Örneğin yağış eşiğinin hemen altı (4.9 mm) erteleme yapmamalı.
- **Hedef:** Satır kapsamı ≥ %80 (Gün 6'dan itibaren pipeline bunu zorunlu tutacak).
