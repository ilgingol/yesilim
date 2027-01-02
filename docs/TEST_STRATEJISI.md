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
| Unit (arayüz) | Tek bir bileşen veya modül | API (`fetch`) | Vitest, Testing Library | `*.test.ts(x)` | `npm test` |
| Integration | Controller → Service → Repository → DB zinciri; dış servislerle HTTP konuşması | Dış servisler (Mockito ya da WireMock) | Spring Boot Test, MockMvc, Testcontainers (PostgreSQL 17), WireMock | `*IT.java` | `mvn verify -DskipUnitTests=true` (Docker açık olmalı) |
| E2E | Tarayıcıdan kullanıcı akışları, çalışan uygulamanın tamamı | Yalnızca dış hava ve şehir arama servisleri (WireMock) | Selenium WebDriver, JUnit 5, Page Object | `*E2ETest.java` | `mvn test` (`e2e-tests/`; uygulama açık olmalı, [ayrıntı](../e2e-tests/README.md)) |
| AI Agent | LLM'in ürettiği senaryolar, çalışan uygulamaya karşı | Yalnızca LLM (ajanın kendi testlerinde WireMock) | Ücretsiz LLM API (Groq) / Ollama, değişmez kurallar | `ai-agent/` | `mvn compile exec:java -Dexec.args="senaryo"` (`ai-agent/`, [ayrıntı](../ai-agent/README.md)) |

## Mevcut testler (540)

Backend 239 unit + 163 entegrasyon, arayüz 136 test, 11 uçtan uca (E2E) senaryo.

Entegrasyon testleri Docker'da çalışan **gerçek bir PostgreSQL 17**'ye bağlanır (Testcontainers, `TestDatabase`).
İmaj yerel geliştirme veritabanıyla aynıdır (`postgres:17-alpine`); şema üretimdeki Flyway migration'larıyla kurulur.
Konteyner test süreci başında bir kez açılır, tüm test sınıfları paylaşır ve süreç bitince kendiliğinden silinir;
testler geliştiricinin yerel veritabanına dokunmaz. Gereken tek şey Docker'ın açık olmasıdır.
Entegrasyon testleri gerçek güvenlik yapılandırmasıyla çalışır: kullanıcı API üzerinden kayıt olur,
giriş yapar ve aldığı gerçek JWT ile istek gönderir. Ortak hazırlık `ApiIntegrationTest` temel sınıfındadır.
Dış servis istemcileri (hava durumu, şehir arama) iki seviyede sınanır: unit testlerde `MockRestServiceServer` ile
tek sınıf olarak, `ExternalServicesIT`'de ise **WireMock** ile uygulamanın tamamı çalışırken. WireMock gerçek HTTP
konuşan sahte sunucular açar; uygulama yalnızca servis adresi değiştirilerek onlara bağlanır. Böylece gerçek
serviste kendiliğinden oluşturulamayan çökme, yavaşlık, reddedilen anahtar ve bozuk yanıt durumları her seferinde
aynı sonuçla denenir. Örnek yanıtlar gerçek servislerin biçimindedir (`src/test/resources/wiremock/__files`).
Hiçbir test gerçek ağa çıkmaz.

| Sınıf | Seviye | Sayı | Kapsadığı |
|---|---|---|---|
| `WateringSchedulerTest` | Unit | 12 | Kışın aralığın uzaması, yazın kısalması, mevsim + yağmur birlikte, en az 1 gün; normal takvim, gecikme, yağmurda erteleme, art arda yağmur, iç mekân, eşik altı yağış, sıcakta öne çekme, bugünden önceye çekmeme; her durumda planın nedeninin (`cause`) doğru olması |
| `FertilizingSchedulerTest` | Unit | 8 | Aralık yoksa plan yok, normal takvim, gecikme, hiç gübrelenmemiş, yağmurda ve sıcakta erteleme, iç mekânın havadan etkilenmemesi, erteleme üst sınırı |
| `SeasonTest` | Unit | 14 | Ay ve yarım küreye göre mevsim (parametreli), mevsimin sulama aralığına etkisi |
| `WeatherAlertServiceTest` | Unit | 9 | Don (tehlike/uyarı ve eşik sınırı), sıcak, fırtına, sağanak, yalnızca dış mekân bitkileri, tehlike önce sıralama, 4 günlük pencere, eksik veride yanlış uyarı olmaması, Türkçe gün adları |
| `CalendarServiceTest` | Unit | 8 | Planların aralıkla tekrarı, gecikenin bugüne yazılması, her tarihin mevsiminin kullanılması, gübreleme planı, aralık dışı tarihler, 12 aydan uzak ayın reddi; bu ayda yapılan ve planlananların tarih sırasıyla birleşmesi, geçmiş ayın yalnızca kayıtlardan, gelecek ayın yalnızca plandan okunması |
| `StatisticsServiceTest` | Unit | 10 | Zamanında sulama (tolerans ve kış aralığı), yüzde yuvarlama; grafik biriminin döneme göre seçilmesi, günlük sütunlar, haftalık ve aylık sütunların dönemin başında ve sonunda kırpılması; dönem sınırları (7–365 gün); dönem içi sayılar, zamanında oranı, geciken bitki, sağlık dağılımı ve bitki bazında özetin birlikte hesaplanması |
| `ImageTypeTest` | Unit | 2 | JPEG/PNG/WebP'nin içerikten tanınması; SVG, PDF, WAVE ve kesik dosyaların reddi |
| `TodayServiceTest` | Unit | 9 | İlgi bekleyen bitkilerin (önce hasta) listelenmesi, anlık havanın eklenmesi ve alınamazsa boş kalması, hava uyarıları ve mevsim, bugün/yaklaşan ayrımı, gecikenlerin işaretlenip öne alınması, gübrelemenin ayrı iş olması, günün havası, bugünün tahmini yoksa boş hava |
| `PlantServiceTest` | Unit | 13 | Katalogda olmayan türün reddi, bakım geçmişine kayıt, aynı gün tekrarın tek kayıt olması, başkasının bitkisinin geçmişi, "Suladım", "Gübreledim", olmayan/başkasının bitkisi, sahip atama, güncelleme, kullanıcının şehrine göre tahmin, varsayılan konum, bitki yoksa hava servisinin çağrılmaması |
| `ResilientWeatherServiceTest` | Unit | 11 | Anlık havada yedeğe geçiş, hepsi çökünce boş anlık hava, anlık havanın daha kısa önbelleği; ana servis, yedeğe geçiş, hepsi çökünce boş tahmin, devre dışı sağlayıcı, önbellek süresi, hataların önbelleğe alınmaması, şehir bazlı önbellek, yakın koordinatlar |
| `OpenWeatherMapProviderTest` | Unit | 8 | Anlık havanın okunması (rüzgâr km/s'e) ve doğru adrese istek; 3 saatlik verinin yerel güne göre toplanması (saat dilimi, yağmur + kar, en düşük sıcaklık, rüzgârın km/s'e çevrilmesi), istek parametreleri, geçersiz anahtar (anahtar mesajda görünmez), boş yanıt, anahtarsız devre dışı |
| `OpenMeteoWeatherProviderTest` | Unit | 7 | Anlık havanın okunması; en düşük sıcaklık ve rüzgârın okunması, eski biçimdeki yanıt, eksik veri; HTTP seviyesinde 7 günlük istek parametreleri, sunucu hatası ve boş tahminin dış servis hatasına dönüşmesi, anlık havanın istenmesi ve eksik verinin hata sayılması |
| `CitySearchClientTest` | Unit | 3 | Şehir sonuçları, sonuç yok, servis hatası |
| `NearestProvinceServiceTest` | Unit | 9 | 81 ilin eksiksiz ve benzersiz olması, her il merkezinin kendi iline bağlanması, ilçelerin iline bağlanması (parametreli), kullanıcının yuvarlanmış koordinatının dönmesi, yurt dışında sonuç olmaması, uzaklık hesabı |
| `AdminAccountServiceTest` | Unit | 3 | İlk yöneticinin ortam değişkeninden belirlenmesi, açılışta yükseltme, Türkçe yerel ayarda e-posta eşleşmesi |
| `AdminServiceTest` | Unit | 6 | Yöneticinin kendi rolünü değiştirememesi, rolün zorunlu olması, ortalama yanıt süresi (yanıt yoksa boş); kullanıcı listesinin bitki sayısı ve son bakımla kullanıcı başına sorgu olmadan birleşmesi, başka kullanıcının rolünün değişmesi ve olmayan kullanıcı, son 30 günün genel özeti (eksik sağlık durumlarının 0 olması, katalogdan silinmiş türün "?" görünmesi) |
| `AdviceServiceTest` | Unit | 18 | "Bahçıvana sor": sorunun kırpılması, bitki başına tek açık soru, boş ve 1000 karakteri aşan soru (sınırın kendisi kabul), yalnızca yanıtsız sorunun geri çekilmesi, başkasının sorusuna erişilememesi, önerinin sulama aralığını değiştirmesi, okundu işaretinin yalnızca yanıtlılara konması; bahçıvan yanıtı (kırpma, zorunlu alanlar, 1–60 gün sınırı, olmayan soru), bahçıvan listesinde adın ve şehrin olup e-postanın olmaması, son 10 bakım ve sahibinin şehrine göre tahmin, fotoğraf |
| `PlantJournalServiceTest` | Unit | 11 | Notun kırpılması ve sağlık durumunu güncellemesi, sağlıksız notun durumu değiştirmemesi, boş ve 500 karakteri aşan not, başkasının bitkisine dokunulmaması, notun yalnızca kendi bitkisinden silinmesi, zorunlu sağlık durumu; fotoğrafın içerikten tanınan türle kaydı, eskisinin yerine geçmesi, boş/2 MB'tan büyük/tanınmayan dosyanın reddi, okuma ve silme |
| `RoleAccessTest` | Unit | 4 | Rolün token'dan değil veritabanından okunması, rol değişince aynı token'la hemen geçerli olması, silinmiş kullanıcı ve başka rolün reddi, JWT olmayan isteğin veritabanına gidilmeden reddi |
| `PlantQuestionTest` | Unit | 4 | Sorunun bir kez yanıtlanması, önerinin bir kez uygulanıp bitkiyi değiştirmesi, önerisiz yanıtın uygulanamaması, yanıtsız sorunun okundu sayılmaması |
| `CatalogServiceTest` | Unit | 7 | Türkçe karakterli adlardan adres adı (slug), çakışan adres adına numara, bitkisi olan türün silinmemesi, içerik değişince katalog sürümünün değişmesi |
| `UserServiceTest` | Unit | 9 | Yeni hesabın Kullanıcı, yapılandırılmış adresin Yönetici olarak açılması; E-posta normalizasyonu ve BCrypt özeti, varsayılan konum, aynı e-postayla kayıt, Türkçe yerel ayardan bağımsızlık, konum değiştirme, adın kırpılarak değişmesi, şifre özetinin değişmesi, olmayan kullanıcı |
| `AuthServiceTest` | Unit | 10 | Doğru bilgiyle token, yanlış şifre, kayıtsız e-postada aynı hata; art arda hatalı denemede kilit (doğru şifre de reddedilir), kayıtsız e-postaların da sayılması, başarılı girişin sayacı sıfırlaması; şifre değiştirme, yanlış mevcut şifrenin alan hatası olması, aynı şifrenin reddi, yanlış mevcut şifrelerin giriş kilidine sayılması |
| `LoginAttemptGuardTest` | Unit | 10 | Sınırın altında kilit olmaması, 5. denemede kilit, kilidin 15 dk sonra açılması, sonra sayımın baştan başlaması, pencere dışındaki denemelerin unutulması, başarılı girişte sıfırlama, büyük/küçük harf, diğer hesapların etkilenmemesi, eski kayıtların temizlenmesi |
| `TokenServiceTest` | Unit | 5 | Token süresinin uygulama saatiyle doğrulanması, token içeriği ve süresi, başka anahtarla imzalı token reddi, kısa anahtar reddi, anahtar yoksa rastgele anahtar |
| `PlantApiIT` | Integration | 13 | Bakım geçmişi (günde bir kayıt, sıralama), geçmişin gizliliği ve bitkiyle silinmesi, ekle + listele, hava tahmininin plana etkisi, doğrulama hataları, güncelle + sula + sil, token'sız erişim, kullanıcılar arası izolasyon, gübreleme takvimi ve "Gübreledim", geçersiz gübreleme aralığı, tahminin kullanıcının şehri için istenmesi |
| `AccountApiIT` | Integration | 11 | Şehir seçildi bilgisi ve varsayılanın onaylanması, en yakın il ucu (yurt dışında 404, geçersiz koordinatta 400); Varsayılan şehir, şehir arama, kısa aramanın dış servise gitmemesi, arama servisi kapalıyken 503, konum değiştirme, geçersiz koordinat, tahmin ucu, token zorunluluğu |
| `AuthApiIT` | Integration | 8 | Kayıt (şifre özeti dönmez), tekrar kayıt (409), geçersiz kayıt (400), giriş + `/me`, hatalı girişte aynı yanıt, değiştirilmiş token, süresi dolmuş token, 5 hatalı denemeden sonra `429` + `Retry-After` |
| `RoleSeparationIT` | Integration | 14 | Yönetici ve bahçıvanın kullanıcı uçlarını kullanamaması (parametreli: bitkiler, bugün, takvim, istatistik, konum, sorular…), kullanıcının kendi uçları, her rolün kendi hesabını ve kataloğu okuması, her rolün adını ve şifresini değiştirmesi, rollerin birbirinin paneline girememesi, rol değişiminin yeniden giriş gerektirmemesi |
| `ProfileApiIT` | Integration | 7 | Adın kırpılarak değişmesi, boş/uzun adın alan hatası, şifre değişince yalnızca yeni şifrenin çalışması, yanlış mevcut şifrede şifrenin değişmemesi, kısa ve aynı yeni şifrenin reddi, tahmin denemesinde `429`, token zorunluluğu |
| `ApiErrorsIT` | Integration | 7 | Bozuk JSON, yanlış alan tipi (ayrıştırıcı ayrıntısı sızmaz), sayısal olmayan yol ve sorgu parametresi için Türkçe RFC 7807 yanıtı; olmayan adreste Türkçe `404`, desteklenmeyen metotta Türkçe `405` ve `Allow` başlığı, JSON olmayan gövdede `415` |
| `AdminApiIT` | Integration | 9 | Yönetici uçlarında Kullanıcıya 403, token'sıza 401; rolün `/me`'de görünmesi; kullanıcı listesinde bitki sayısı ama bitkilerin olmaması; yetki verilip alınınca aynı token'la hemen geçerli olması; bahçıvan atanması ve yöneticinin kataloğu düzenleyememesi; kendi rolünü değiştirememe; genel özet |
| `CatalogEditApiIT` | Integration | 6 | Katalog düzenlemede Kullanıcı ve Yöneticiye 403, token'sıza 401; bahçıvanın tür ekleyip düzenleyip silmesi ve herkesin kataloğunda görünmesi; doğrulama ve aynı ad; bitkisi olan türün silinememesi (409) |
| `AdviceApiIT` | Integration | 7 | Sorudan önerinin uygulanmasına tam akış (e-postanın bahçıvana gitmemesi, sonraki sulamanın değişmesi, yönetici sayıları); Kullanıcı ve Yöneticiye 403; kullanıcıların birbirinin sorusuna erişememesi; bitki başına tek açık soru ve geri çekme; doğrulama; fotoğraf; silinen bitki ve bahçıvan |
| `CatalogApiIT` | Integration | 5 | Değişmeyen kataloğun ETag ile yeniden indirilmemesi; 119 türün Türkçe alfabetik sırada listelenmesi ve önbellek başlığı, bitkinin türe bağlanıp bağlantının kaldırılması, olmayan türde alan hatası, token zorunluluğu |
| `PlantJournalApiIT` | Integration | 13 | Notların eklenmesi/sıralanması/silinmesi, sağlık durumunun notla ve doğrudan değişmesi, formdan değiştirilememesi, Bugün panelinde görünmesi, fotoğrafın içerikten tanınan türle kaydı ve ETag/304, değiştirme, betikli/büyük/eksik dosya reddi, silme, başka kullanıcının erişememesi, bitki silinince notların ve fotoğrafın da silinmesi, token zorunluluğu |
| `TodayApiIT` | Integration | 7 | Anlık havanın yanıtta yer alması, dış mekân bitkisi için don uyarısı ve mevsim, yeni kullanıcı, geciken ve yaklaşan işler, sulayınca işin listeden çıkması, günün havası, token zorunluluğu |
| `InsightsApiIT` | Integration | 9 | Bu ayın yapılan/planlanan bakımları, geçmiş ay, geçersiz ve uzak ay, 30 ve 7 günlük istatistik (sayılar, zamanında oranı, günlük grafik, bitki bazında), 90 günde haftalık ve 365 günde aylık grafik, geçersiz dönem, kullanıcı ayrımı, token zorunluluğu |
| `DatabaseSchemaIT` | Integration | 8 | Gerçek PostgreSQL 17'de çalışıldığı, tüm migration dosyalarının eksiksiz ve başarıyla uygulandığı (sürüm dosyalardan okunur), kataloğun 119 türü ve benzersiz kısa adları, bahçıvan türlerinin 1000'den başlaması; veritabanı kurallarının uygulamadan bağımsız olarak doğrudan SQL ile denenmesi: sulama aralığı 60/61 sınırı, aynı e-postayla ikinci hesap, bilinmeyen rol, günde tek bakım kaydı, kullanıcı silinince bitki ve bakım geçmişinin silinmesi |
| `ExternalServicesIT` | Integration | 11 | WireMock ile: tahminin sağlıklı ana servisten alınması (gönderilen enlem/boylam, birim ve anahtar; 3 saatlik kayıtların güne toplanması), ana servis 500 verince, anahtar reddedilince (401), 5 sn zaman aşımını geçince ve JSON yerine HTML döndürünce Open-Meteo'ya geçiş, iki servis de çökükken uygulamanın boş tahminle çalışmaya devam etmesi, konum başına önbellek (ikinci istekte dış servise gidilmemesi), anlık havanın kaynağıyla birlikte gösterilmesi ve yedeğe geçmesi, şehir aramasında Türkçe sorgu, servis çökünce iç ayrıntı sızdırmayan 503 |
| `ActuatorIT` | Integration | 9 | Sağlık ucunun girişsiz ve gerçek veritabanıyla `UP` dönmesi, ayrıntı vermemesi; sürüm ucunun commit'i göstermesi; ortam değişkenleri, yapılandırma, metrikler, heap dökümü gibi uçların kapalı olması (`404`) |
| `FrontendIT` | Integration | 18 | Arayüz adreslerinin index.html'e yönlendirilmesi, güvenlik başlıkları (CSP vb.), API'nin hâlâ token istemesi, olmayan dosyada 404 |
| `format.test.ts` | Frontend unit | 21 | Şehre göre Türkçe ek ("İstanbul'dayım", "İzmir'deyim", "Muş'tayım"), su seviyesi, gün ekleme ve anlık havanın türü; Ay kaydırma ve pazartesiden başlayan takvim ızgarası; Tür alt başlığının tekrar etmemesi, Göreli tarih ("Yarın", "3 gün önce"), ay/yıl ve yaz saati geçişi, hava eşikleri (don ve rüzgâr dahil) |
| `api.test.ts` | Frontend unit | 7 | Süresi dolmuş/bozuk token, Bearer başlığı, RFC 7807 hatalarının okunması, 401'de oturum kapatma, ağ hatası, URL kodlama |
| `questions.test.ts` | Frontend unit | 11 | Bekleme ve ortalama yanıt süresinin yazımı; girişten sonra açılacak sayfa (role, istenen adrese ve seçilen role göre) |
| `today.test.ts` | Frontend unit | 5 | Bugün başlığının uyarı, iş ve ilgi bekleyen bitkilerle çelişmemesi |
| `PlantsPage.test.tsx` | Frontend unit | 3 | Bitki listesinde filtre, sıralama ve liste görünümü |
| `QuestionsPage.test.tsx` | Frontend unit | 4 | Soru gönderme ve eksik alanlar, bitki sayfasından gelince seçili bitki, yanıtın okunması ve önerinin uygulanması, bildirim |
| `GardenerPanel.test.tsx` | Frontend unit | 7 | Sorunun bitki dosyasıyla gösterilip yanıtlanması, boş gelen kutusu, başka rollerin girememesi, girişten sonra doğru sayfa |
| `AdminPanel.test.tsx` | Frontend unit | 6 | Yönetici olmayana yetki mesajı (veri istenmeden), genel özet, kullanıcıyı bahçıvan yapma ve kendi satırında rol seçimi olmaması, bitkisi olan kullanıcının rolünün onaysız değişmemesi, arama, şehrin yalnızca Kullanıcı rolünde gösterilmesi |
| `CatalogEditorPage.test.tsx` | Frontend unit | 4 | Kullanıcı ve Yöneticinin katalog sayfasına girememesi, bahçıvanın tür eklemesi ve sunucu alan hatası, kullanılan türün silinememesi |
| `RegisterPage.test.tsx` | Frontend unit | 3 | Üç adımda hesap + şehir + ilk bitki, kayıtlı e-postada ilk adımda kalma, adımların atlanabilmesi (şehir atlanınca varsayılan şehrin söylenmesi) |
| `LoginPage.test.tsx` | Frontend unit | 8 | Başarılı giriş ve yönlendirme, hatalı girişte mesaj, rol seçimi, ziyaretçiye yönetici seçeneğinin gösterilmemesi, yönetici paneline gitmek isteyen ziyaretçide sekmenin yine Kullanıcı gelmesi, yöneticinin sekme seçmeden ve uyarı almadan kendi paneline alınması, bahçıvanın "Kullanıcı" seçse de kendi panelinde başlaması, kullanıcı sayfasına giden bahçıvanın kendi paneline yönlendirilmesi |
| `TodayPage.test.tsx` | Frontend unit | 16 | Havanın hangi bitkiyi nasıl etkilediğinin hem hava bölümünde hem bitki kartında görünmesi, havanın planı değiştirmediği haftada bunun söylenmesi, işlerin bitkilerin önüne alınması; haftalık plan, "Hepsini yaptım", bitki kartları; İlgi bekleyen bitkiler; Şu anki sıcaklık, hissedilen ve günlük aralık; anlık veri yokken günlük en yüksek; hava uyarıları, etkilenen bitkiler ve mevsim; uyarı yoksa alanın gizlenmesi; işlerin listelenmesi, "Suladım" sonrası yenileme, bitkisiz kullanıcı, tahmin yokken mesaj, hata sonrası tekrar deneme |
| `CalendarPage.test.tsx` | Frontend unit | 4 | Ay ızgarası ve erişilebilir gün etiketleri, gün ayrıntısı, aylar arası gezinme, 12 ay sınırı |
| `StatisticsPage.test.tsx` | Frontend unit | 6 | Özet kutuları ve bitki tablosu, dönem değişimi ve gecikme uyarısı, 1 ayda günlük grafik (etiket, ipucu, tablo görünümü), 1 yılda aylık grafik ve kırpılmış ilk ay, sütun ve eksen adları, eksen üst sınırı |
| `photo.test.ts` | Frontend unit | 3 | Küçük fotoğrafın olduğu gibi, büyüğün küçültülerek gönderilmesi; desteklenmeyen biçim ve küçültülemeyen fotoğrafın reddi |
| `PlantDetailPage.test.tsx` | Frontend unit | 5 | Sağlık durumunun tek seçiciden değişmesi ve yeni notun o anki durumla etiketlenmesi, boş notun gönderilmemesi, fotoğrafın gösterilmesi/yüklenmesi ve fotoğraf olmayan dosyanın reddi; Katalog bakım bilgisi ve evcil hayvan uyarısı, katalogsuz bitkide kartın olmaması, geçmiş |
| `LocationBanner.test.tsx` | Frontend unit | 6 | Şehrini seçmiş kullanıcıya görünmemesi, varsayılanı onaylama, "Konumumu bul" ile en yakın il ve yuvarlanmış koordinat, yurt dışında "Konumum", izin verilmemesi, konum desteklenmiyorsa düğmenin gizlenmesi |
| `ThemeToggle.test.tsx` | Frontend unit | 1 | Tema değişimi ve tercihin hatırlanması |
| `SettingsPage.test.tsx` | Frontend unit | 6 | Adın kaydedilmesi (değişmemişken düğmenin kapalı olması), eşleşmeyen yeni şifrelerin sunucuya gitmemesi, yanlış mevcut şifrenin alanın altında gösterilmesi, başarılı değişimde formun temizlenmesi, seçilmemiş şehrin "varsayılan" diye belirtilmesi, bahçıvan panelinde "Hesabım" sayfası ve konum ayarının olmaması |
| `looks.test.tsx` | Frontend unit | 4 | Migration'lardaki 119 türün her birinin çizim tarifi olması, hiçbir iki türün aynı tarifi paylaşmaması, her tarifin çizilebilmesi, tarifi olmayan türde çizimin kararlı ve türe göre farklı olması |
| `PlantFormPage.test.tsx` | Frontend unit | 6 | Katalogdan seçince değerlerin dolması ve türün gönderilmesi, kullanıcının yazdığı adın korunması, formun API isteğine çevrilmesi, gübreleme alanları, sunucu alan hatalarının gösterimi, kaydedip yönlendirme |

Frontend testleri Vitest + Testing Library ile, sahte `fetch` kullanılarak çalışır (`cd frontend && npm test`).

### E2E senaryoları

E2E testleri ayrı bir Maven modülündedir (`e2e-tests/`) ve uygulamayı yalnızca adresinden tanır: yayına çıkacak
paketin aynısı (React arayüzü jar'a gömülü) gerçek bir PostgreSQL ile açılır, Chrome bir kullanıcı gibi kullanır.
Sahte olan yalnızca dış servislerdir: hava tahmini ve şehir arama WireMock konteynerinden gelir, tarihleri "bugüne"
göre üretilir (Rize'de her gün yağmur, diğer şehirlerde kuru hava). Sayfalar Page Object sınıflarıyla modellenir,
öğeler `data-testid` ile bulunur, sabit bekleme yerine koşul beklenir. Her test kendi tarayıcısı ve kendi
kullanıcısıyla başlar. Her senaryonun tarayıcı ekranı adım adım kaydedilip GIF olur (CI'da `e2e-browser-recordings`);
başarısız senaryonun ekran görüntüsü ve sayfa HTML'i ayrıca kaydedilir.

| Sınıf | Sayı | Senaryolar |
|---|---|---|
| `UserJourneyE2ETest` | 2 | Üç adımlı kayıt (hesap → şehir araması → katalogdan ilk bitki), çıkış ve tekrar giriş; formdan bitki ekleme, gecikmiş sulamanın "Bugün" panelinde nedeniyle görünmesi, "Suladım" ile listeden düşmesi ve bakım geçmişinde "Sulandı · Bugün" olarak görünmesi |
| `WeatherE2ETest` | 2 | Yağmurlu şehirde dış mekân bitkisinin "Yağmur: ertelendi", iç mekân bitkisinin ertelenmemesi; kuru havada dış mekân bitkisinin ertelenmemesi |
| `FormValidationE2ETest` | 3 | Boş ad ve 0 günlük aralıkta sunucu mesajlarının alanların altında görünmesi ve sayfanın değişmemesi; yanlış şifre; kayıtlı e-postayla tekrar kayıt |
| `AskGardenerE2ETest` | 1 | Üç rol tek akışta: kullanıcı bitkisi için soru sorar ("Yanıt bekliyor"); bahçıvan gelen kutusunda soranın adını ve şehrini görür ama e-postasını görmez, bitki dosyasına bakıp teşhis, yanıt ve 10 günlük sulama önerisi gönderir; kullanıcı menüde 1 yeni yanıt görür, öneriyi uygular ve bitkinin sulama planı "Her 10 günde bir" olur |
| `RoleAccessE2ETest` | 3 | Giriş yapmamış ziyaretçinin giriş sayfasına yönlendirilmesi ve sayfada yalnızca Kullanıcı/Bahçıvan sekmelerinin bulunması; kullanıcının yönetim paneline girememesi; yöneticinin kullanıcıyı bahçıvan yapması ve kullanıcının sonraki girişte bahçıvan paneline düşmesi |

## Test tasarım teknikleri

Test durumları rastgele değil, bilinen test tasarım tekniklerine göre seçildi. Her teknik için projedeki örnekler
aşağıdadır; **kalın** olanlar o tekniği en iyi gösteren, sunumda açılacak "vitrin" testleridir.

| Teknik | Ne zaman kullanılır | Projedeki örnek | Test |
|---|---|---|---|
| **Sınır değer analizi** | Kural bir eşikte değişiyorsa hatalar çoğunlukla eşikte çıkar; eşiğin hemen altı, kendisi ve hemen üstü denenir | Sulama aralığı 1–60 gün: 0 ve 61 reddedilir, 1 ve 60 kabul edilir. Yağmur eşiği: 4,9 mm ertelemez, 5,0 mm erteler. Sıcaklık eşiği: 29,9°C öne çekmez, 30,0°C çeker. Ad en fazla 100 karakter. Soru en fazla 1000 karakter. 5. hatalı girişte kilit, 4.'de değil; kilit süresinin bitmesine 1 saniye kala hâlâ kilitli | **`PlantValidationTest.wateringIntervalBoundaries`**, **`WateringSchedulerTest.rainThresholdBoundary`**, `heatThresholdBoundary`, `AdviceServiceTest.tooLongQuestionIsRejectedButTheLimitItselfIsAccepted`, `LoginAttemptGuardTest.lockEndsAfterLockDuration`, `DatabaseSchemaIT.rejectsWateringIntervalOutsideOneToSixtyDays` |
| **Denklik sınıfları** | Girdiler aynı davranan gruplara ayrılır; her gruptan bir temsilci yeterlidir | Mevsim: her mevsimden bir tarih, iki yarımküre (Güney'de Aralık yazdır). Boş ad: `""`, `" "`, sekme aynı sınıf. Bilinmeyen e-posta ile yanlış şifre aynı sınıf: ikisi de aynı yanıtı alır | **`SeasonTest.seasonDependsOnMonthAndHemisphere`**, `PlantValidationTest.blankNameIsRejected`, `AuthServiceTest.unknownEmailGetsSameErrorAsWrongPassword` |
| **Karar tablosu** | Sonucu birden fazla koşulun birleşimi belirliyorsa her birleşim bir kural olarak yazılır | Sulama kararı: gecikme × iç/dış mekân × önceki gün sıcak × o gün yağmurlu → 7 kural. Tablo kuralların önceliğini de açıkça gösterir: gecikme her şeyden önce gelir, sıcak hava yağmurdan önce gelir, yağmur yalnızca dış mekânı etkiler | **`WateringSchedulerTest.decisionTable`** (tablo, testin açıklamasında) |
| **Durum geçişi** | Nesnenin durumları ve aralarındaki izinli/yasak geçişler sınanır | Soru: açık → yanıtlandı → öneri uygulandı; yanıtlanmış soru ikinci kez yanıtlanamaz ve geri çekilemez. Giriş: serbest → (5 hata) kilitli → (15 dk) serbest; başarılı giriş sayacı sıfırlar | **`PlantQuestionTest`**, **`LoginAttemptGuardTest`**, `AdviceServiceTest.onlyUnansweredQuestionsCanBeWithdrawn` |
| **Test ikizleri: stub, mock, sahte nesne** | Sınanan sınıf, dış servise ya da zamana bağımlıysa bağımlılık kontrol edilen bir ikizle değiştirilir | Sabit saat (`Clock`): testler hangi gün çalışırsa çalışsın aynı sonucu verir. Elle yazılmış sahte hava sağlayıcısı: ana servis çökünce yedeğe geçiş. Mockito: depo katmanı olmadan servis mantığı. `MockRestServiceServer`: hava servisinin HTTP yanıtı | **`ResilientWeatherServiceTest.fallsBackToNextProviderWhenPrimaryFails`**, `LoginAttemptGuardTest` (ileri alınabilen saat), `PlantServiceTest`, `OpenMeteoWeatherProviderTest` |
| **Dal (karar) kapsamı** | Her `if`'in hem doğru hem yanlış kolu en az bir kez çalışmalı | JaCoCo dal kapsamını ölçer; iş mantığında unit kapsamı %80'in altına düşerse pipeline durur | `mvn test` → `target/site/jacoco/` (aşağıda "Kod kapsamı") |
| **Hata tahmini** | Deneyime göre hatanın sık çıktığı yerler bilerek denenir | Türkçe büyük/küçük harf (`İ`/`ı`): e-posta karşılaştırması. Aynı gün iki kez sulama tek kayıt. Başkasının bitkisine erişim 404 (varlığı bile belli olmaz). Süresi dolmuş ve bozuk token | `LoginAttemptGuardTest.emailIsComparedCaseInsensitively`, `PlantServiceTest.repeatedCareOnSameDayIsRecordedOnce`, `PlantServiceTest.otherUsersPlantIsTreatedAsMissing`, `AuthApiIT.expiredTokenIsRejected` |
| **Entegrasyon testi** | Bileşenlerin birlikte, gerçeğe yakın ortamda çalışması | Gerçek PostgreSQL'de veritabanı kuralları; WireMock ile ana hava servisi çöktüğünde, yavaşladığında, anahtarı reddettiğinde yedeğe geçiş; rollerin birbirinin ucuna erişememesi | **`ExternalServicesIT`**, `DatabaseSchemaIT`, `RoleSeparationIT` |
| **Kullanıcı senaryosu (E2E)** | Uygulama, kullanıcının gözünden baştan sona | Üç rolün birlikte çalıştığı "Bahçıvana sor": kullanıcı sorar → bahçıvan yanıtlar → kullanıcı öneriyi uygular | **`AskGardenerE2ETest`**, `WeatherE2ETest`, `UserJourneyE2ETest` |
| **Keşif testi (AI ajanı)** | Önceden yazılmamış, insanın aklına gelmeyebilecek girdiler denenir | LLM belgeden uç durum senaryoları üretir; sonucu kodda yazılı kurallar yargılar. İlk çalıştırmada belge ile uygulama arasında gerçek bir tutarsızlık buldu (boş 401/403 yanıtları) | `ai-agent/` ([ayrıntı](../ai-agent/README.md)) |

## İlkeler

- **Deterministik testler:** "Bugün" `Clock` ile sabitlenir, dış hava servisi sahtesiyle değiştirilir.
  Entegrasyon testlerinde de uygulamanın saati sabit bir ilkbahar gününe (15 Nisan 2026) ayarlanır; token süresi
  aynı saatle doğrulandığından sonuçlar testin çalıştığı güne ve mevsime bağlı değildir.
  Test her gün, her makinede aynı sonucu verir.
- **Her test kendi verisini hazırlar:** Entegrasyon testleri başta veritabanını temizler.
- **Sınır değerler test edilir:** Örneğin yağış eşiğinin hemen altı (4.9 mm) erteleme yapmamalı.

## Kod kapsamı (JaCoCo)

Kapsam iki aşamada ölçülür ve ikisi de pipeline'ı durdurabilir:

| Kapı | Aşama | Ölçülen | Eşik | Şu an |
|---|---|---|---|---|
| Unit kapsamı | Unit Test (`mvn test`) | İş mantığı: servisler, kurallar, model, güvenlik denetimleri, hava istemcileri | Satır ≥ %80 | %95,1 |
| Birleşik kapsam | Integration Test (`mvn verify`) | Tüm kod, unit + entegrasyon testleri birlikte | Satır ≥ %80 | %98,7 (dal %90,2) |

- **Unit ölçümüne girmeyenler:** controller'lar (`controller`) ve hata yakalayıcılar (`exception.handler`), istek/yanıt kayıtları (`dto`), yapılandırma (`config`, `SecurityConfig`),
  repository arayüzleri ve uygulamanın giriş sınıfı. Bunlar Spring bağlamı olmadan anlamlı bir davranış taşımaz;
  entegrasyon testleriyle sınanır ve birleşik kapıda ölçülür. Böylece hiçbir kod iki kapının da dışında kalmaz.
- **Raporlar:** `backend/target/site/jacoco/` (unit), `jacoco-it/` (entegrasyon), `jacoco-merged/` (birleşik);
  her birinde `index.html` ve AI ajanının okuyacağı `jacoco.csv`. CI'da artifact olarak saklanır, özet
  GitHub'daki çalıştırma sayfasında tablo olarak görünür.
- Entegrasyon işi unit testleri yeniden çalıştırmaz; Unit Test işinin ham kapsam verisini (`jacoco.exec`)
  artifact olarak alıp kendi verisiyle birleştirir.

## Kod stili (Checkstyle)

Kurallar: [`backend/config/checkstyle/checkstyle.xml`](../backend/config/checkstyle/checkstyle.xml). Maven'ın
`validate` aşamasında testler dahil tüm Java kodunda çalışır; tek ihlal derlemeyi, dolayısıyla Unit Test aşamasını
durdurur. Hata yakalayan kurallar seçildi (kullanılmayan/yıldızlı import, süslü parantezsiz blok, `equals` olup
`hashCode` olmaması, metinlerin `==` ile karşılaştırılması, boş blok, düşen `switch`), adlandırma ve boşluk kuralları
eklendi, satır en fazla 130 karakter. Javadoc zorunluluğu ve sihirli sayı gibi gürültü üreten kurallar bilerek
alınmadı. Bilinçli bir istisna `@SuppressWarnings("checkstyle:KuralAdı")` ve gerekçe yorumuyla yazılır.
