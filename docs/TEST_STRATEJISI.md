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

## Mevcut testler (95)

Entegrasyon testlerinde şema, üretimle aynı Flyway migration'larıyla oluşturulur (H2, PostgreSQL kipi).
Entegrasyon testleri gerçek güvenlik yapılandırmasıyla çalışır: kullanıcı API üzerinden kayıt olur,
giriş yapar ve aldığı gerçek JWT ile istek gönderir. Ortak hazırlık `ApiIntegrationTest` temel sınıfındadır.
Dış servis istemcileri (hava durumu, şehir arama) unit testlerde `MockRestServiceServer` ile HTTP seviyesinde
test edilir; gerçek ağa çıkılmaz.

| Sınıf | Seviye | Sayı | Kapsadığı |
|---|---|---|---|
| `WateringSchedulerTest` | Unit | 8 | Normal takvim, gecikme, yağmurda erteleme, art arda yağmur, iç mekân, eşik altı yağış, sıcakta öne çekme, bugünden önceye çekmeme |
| `FertilizingSchedulerTest` | Unit | 8 | Aralık yoksa plan yok, normal takvim, gecikme, hiç gübrelenmemiş, yağmurda ve sıcakta erteleme, iç mekânın havadan etkilenmemesi, erteleme üst sınırı |
| `PlantServiceTest` | Unit | 9 | "Suladım", "Gübreledim", olmayan/başkasının bitkisi, sahip atama, güncelleme, kullanıcının şehrine göre tahmin, varsayılan konum, bitki yoksa hava servisinin çağrılmaması |
| `ResilientWeatherServiceTest` | Unit | 8 | Ana servis, yedeğe geçiş, hepsi çökünce boş tahmin, devre dışı sağlayıcı, önbellek süresi, hataların önbelleğe alınmaması, şehir bazlı önbellek, yakın koordinatlar |
| `OpenWeatherMapProviderTest` | Unit | 6 | 3 saatlik verinin yerel güne göre toplanması (saat dilimi, yağmur + kar), istek parametreleri, geçersiz anahtar (anahtar mesajda görünmez), boş yanıt, anahtarsız devre dışı |
| `OpenMeteoWeatherProviderTest` | Unit | 2 | Hava API yanıtının okunması, eksik veri |
| `CitySearchServiceTest` | Unit | 3 | Şehir sonuçları, sonuç yok, servis hatası |
| `UserServiceTest` | Unit | 4 | E-posta normalizasyonu ve BCrypt özeti, varsayılan konum, aynı e-postayla kayıt, Türkçe yerel ayardan bağımsızlık, konum değiştirme |
| `AuthServiceTest` | Unit | 3 | Doğru bilgiyle token, yanlış şifre, kayıtsız e-postada aynı hata |
| `TokenServiceTest` | Unit | 4 | Token içeriği ve süresi, başka anahtarla imzalı token reddi, kısa anahtar reddi, anahtar yoksa rastgele anahtar |
| `PlantApiIT` | Integration | 11 | Ekle + listele, hava tahmininin plana etkisi, doğrulama hataları, güncelle + sula + sil, token'sız erişim, kullanıcılar arası izolasyon, gübreleme takvimi ve "Gübreledim", geçersiz gübreleme aralığı, tahminin kullanıcının şehri için istenmesi |
| `AccountApiIT` | Integration | 8 | Varsayılan şehir, şehir arama, kısa aramanın dış servise gitmemesi, arama servisi kapalıyken 503, konum değiştirme, geçersiz koordinat, tahmin ucu, token zorunluluğu |
| `AuthApiIT` | Integration | 7 | Kayıt (şifre özeti dönmez), tekrar kayıt (409), geçersiz kayıt (400), giriş + `/me`, hatalı girişte aynı yanıt, değiştirilmiş token, süresi dolmuş token |
| `WebSecurityIT` | Integration | 8 | Girişsiz yönlendirme, açık sayfalar, formla kayıt + giriş, tekrar kayıt hatası, yanlış şifre, CSRF'siz form reddi, web'de eklenen bitkinin izolasyonu, çıkış |
| `WebPagesIT` | Integration | 6 | Hava şeridi ve şehir, tahmin yokken bilgi mesajı, "Gübreledim" butonu, şehir arayıp seçme, arama hatası mesajı, geçersiz konumun kaydedilmemesi |

## İlkeler

- **Deterministik testler:** "Bugün" `Clock` ile sabitlenir, dış hava servisi sahtesiyle değiştirilir.
  Test her gün, her makinede aynı sonucu verir.
- **Her test kendi verisini hazırlar:** Entegrasyon testleri başta veritabanını temizler.
- **Sınır değerler test edilir:** Örneğin yağış eşiğinin hemen altı (4.9 mm) erteleme yapmamalı.
- **Hedef:** Satır kapsamı ≥ %80 (Gün 6'dan itibaren pipeline bunu zorunlu tutacak).
