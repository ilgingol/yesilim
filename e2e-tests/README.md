# Yeşilim – E2E testleri (Selenium)

Gerçek bir Chrome, çalışan uygulamayı bir kullanıcı gibi kullanır: sayfaları açar, forma yazar, düğmelere tıklar ve
sonucu ekranda doğrular. Testler uygulamanın koduna bağlı değildir, yalnızca adresini bilir (kara kutu).

## Senaryolar (11)

| Grup | Senaryo |
|---|---|
| Kullanıcı yolculuğu | Yeni kullanıcı üç adımda kayıt olur (hesap → şehir → ilk bitki); çıkıp tekrar girdiğinde bitkisi yerindedir |
| | Sulaması geciken bitki "Bugün" panelinde görünür; "Suladım" denince listeden düşer ve bakım geçmişine yazılır |
| Hava durumuna göre sulama | Yağmur beklenen şehirde dış mekân bitkisinin sulaması ertelenir, iç mekân bitkisininki ertelenmez |
| | Kuru havada dış mekân bitkisinin sulaması ertelenmez |
| Hatalı form girişleri | Boş ad ve 0 günlük sulama aralığı kaydedilmez; iki alanın altında da sunucunun mesajı görünür |
| | Yanlış şifreyle giriş yapılamaz |
| | Kayıtlı e-postayla ikinci kez kayıt olunamaz |
| Bahçıvana sor | Kullanıcı soru sorar; bahçıvan yanıtlayıp yeni sulama aralığı önerir; kullanıcı öneriyi uygulayınca bitkinin planı değişir (üç rol birlikte) |
| Oturum ve rol yetkileri | Giriş yapmamış ziyaretçi korunan sayfadan giriş sayfasına yönlendirilir |
| | Kullanıcı yönetim paneline giremez |
| | Yönetici bir kullanıcıyı bahçıvan yapar; o kullanıcı sonraki girişinde bahçıvan paneline düşer |

## Yapı

```
src/test/java/com/yesilim/e2e/
├── *E2ETest.java        Senaryolar: yalnızca Page Object metotlarını çağırır, Selenium ayrıntısı içermez
├── pages/               Page Object'ler: her sayfanın öğeleri ve kullanıcı işlemleri (LoginPage, TodayPage, QuestionsPage …)
└── support/             Tarayıcı, ayarlar, hata anında ekran görüntüsü, ön koşulları kuran API istemcisi
wiremock/                Hava tahmini ve şehir arama servislerinin sahte yanıtları
docker-compose.yml       Geçici PostgreSQL + WireMock
```

- **Page Object deseni:** Bir sayfa değişirse yalnızca onun sınıfı güncellenir; senaryolar okunduğu gibi kalır.
- **Öğeler `data-testid` ile bulunur:** Metin, renk ya da düzen değişse de testler kırılmaz.
- **Sabit bekleme yok:** Her işlem öğenin hazır olmasını bekler (`WebDriverWait`, en fazla 10 sn).
- **Her test bağımsız:** Kendi tarayıcısıyla başlar ve kendi kullanıcısını oluşturur (benzersiz e-posta).
  Sınanmayan ön koşullar (hazır kullanıcı, konum, bitki) REST API ile kurulur; sınanan akış her zaman tarayıcıdan yürür.
- **Belirlenimci hava:** Hava tahmini WireMock'tan gelir ve tarihleri "bugüne" göre üretilir. Rize'de her gün
  yağmur (≥ 5 mm), diğer şehirlerde kuru hava. Sulama hesapları mevsimden bağımsız olarak aynı sonucu verir.
- **Hata anında kanıt:** Başarısız senaryonun ekran görüntüsü ve sayfa HTML'i
  `target/e2e-artifacts/<Sınıf>/<test>.png|.html` dosyasına yazılır; CI bunları artifact olarak saklar.

## Yerelde çalıştırma

Gerekenler: Docker, Java 21, Maven, Chrome. ChromeDriver'ı Selenium Manager kendisi bulur.

1. Geçici ortamı başlatın (kök dizinde):

   ```powershell
   docker compose -f e2e-tests/docker-compose.yml up -d --wait
   ```

2. Uygulamayı arayüzüyle paketleyip bu ortama bağlı olarak başlatın (`backend/` içinde):

   ```powershell
   mvn package -Pfrontend -DskipTests
   ```

   ```powershell
   $env:PORT='8090'; $env:DB_URL='jdbc:postgresql://localhost:5434/yesilim'; $env:DB_USERNAME='yesilim'; $env:DB_PASSWORD='yesilim'; $env:YESILIM_ADMIN_EMAILS='e2e-yonetici@ornek.com,ai-yonetici@ornek.com'; $env:OPENWEATHERMAP_API_KEY=''; java -jar target/yesilim-0.1.0.jar --yesilim.weather.open-meteo.base-url=http://localhost:8089 --yesilim.geocoding.base-url=http://localhost:8089
   ```

   OpenWeatherMap anahtarı boş bırakılır; uygulama yedek servis olan Open-Meteo'yu, yani WireMock'u kullanır.

3. Testleri çalıştırın (`e2e-tests/` içinde):

   ```powershell
   mvn test -De2e.baseUrl=http://localhost:8090
   ```

   Tarayıcıyı görerek izlemek için `-De2e.headless=false` ekleyin.

4. Ortamı kapatın: `docker compose -f e2e-tests/docker-compose.yml down` (veritabanı bellekte tutulduğu için silinir).

## Ayarlar

| Sistem özelliği | Ortam değişkeni | Varsayılan | Anlamı |
|---|---|---|---|
| `e2e.baseUrl` | `E2E_BASE_URL` | `http://localhost:8080` | Test edilen uygulamanın adresi |
| `e2e.headless` | `E2E_HEADLESS` | `true` | Penceresiz tarayıcı |
| `e2e.kayit` | `E2E_KAYIT` | `true` | Her senaryonun tarayıcı kaydı (`target/e2e-kayitlar/<Sınıf>/<test>.gif`) |
| `e2e.adminEmail` | `E2E_ADMIN_EMAIL` | `e2e-yonetici@ornek.com` | Uygulamanın `YESILIM_ADMIN_EMAILS` ayarıyla aynı olmalı |

## CI

`E2E Test (Selenium)` işi Integration Test'ten sonra çalışır: ortamı başlatır, uygulamayı yayına çıkacak paketle
(`-Pfrontend`) açar ve senaryoları headless Chrome'da yürütür. Bir senaryo bile başarısız olursa pipeline durur.
Sonuçlar çalıştırma sayfasında tablo olarak görünür; başarısızlıkta ekran görüntüleri ve uygulama günlüğü
`e2e-failure-artifacts` olarak indirilebilir.

## Tarayıcı kayıtları

CI'da tarayıcının penceresi yoktur (headless); ne yaptığı yine de görülebilsin diye her senaryo kaydedilir
([`BrowserRecorder`](src/test/java/com/yesilim/e2e/support/BrowserRecorder.java)). Selenium'un olay dinleyicisi her
sayfa açılışında ve her tıklamadan hemen önce ekran görüntüsü alır; tıklanacak öğe kırmızı çerçeveyle işaretlenir,
karenin altına adım yazılır ("3. tıklanıyor: \"Suladım\""). Senaryo bitince son durum da eklenir ve kareler GIF olur:
`target/e2e-kayitlar/<Sınıf>/<test>.gif` (başarısızsa adı `-BASARISIZ` ile biter). CI'da `e2e-browser-recordings`
artifact'ı olarak indirilir; çalıştırma sayfasında hangi senaryonun kaydı olduğu tablo olarak listelenir.

Kayıt testin sonucunu değiştirmez: ekran görüntüsü alınamazsa adım atlanır. Alan içerikleri (ör. şifre) karenin
altına yazılmaz; ekranda şifre alanı zaten noktalarla görünür.
