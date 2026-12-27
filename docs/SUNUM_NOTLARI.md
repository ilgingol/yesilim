# Sunum Notları

## Proje özeti

**Yeşilim**, bitkilerin sulama takvimini hava durumuna göre otomatik ayarlayan bir web uygulamasıdır.
Projenin odağı, bu uygulamanın her değişiklikte otomatik olarak test edilip yayına alındığı bir
CI/CD hattı ve bu hatta çalışan yapay zekâ destekli bir test ajanıdır.

## Demo akışı (yaklaşık 3 dakika)

| # | Bölüm | Gösterilen |
|---|---|---|
| 1 | Uygulama | Bitki ekleme; yağmurlu günde sulamanın ertelenmesi; "Bugün" paneli |
| 2 | Pipeline | Build → Unit → Integration → E2E → AI Agent Test → Deploy; kırılırsa Hata Analizi ([CI_CD.md](CI_CD.md)) |
| 3 | Başarılı çalıştırma | Küçük bir değişikliğin push edilmesi; GitHub Actions'ta aşamaların sırayla tamamlanması |
| 4 | Hata senaryosu | Sulama kuralına kasıtlı hata eklenmesi; unit testin hatayı yakalaması ve deploy'un **yapılmaması** |
| 5 | AI test ajanı | Ürettiği senaryolar ve raporu, eksik test önerileri, kırılan aşamanın hata analizi ([AI_AJAN.md](AI_AJAN.md)) |
| 6 | Süreç | Pull Request'ler ve PR'daki ajan yorumu, commit geçmişi, canlı uygulama |

## Sık sorulan sorular

**Unit test ile integration test arasındaki fark nedir?**
Unit test tek bir sınıfı, bağımlılıklarını sahte nesnelerle (mock) değiştirerek izole biçimde test eder.
Integration test gerçek Spring uygulamasını başlatır; controller, servis, repository ve veritabanı
birlikte çalışır.

**Testlerde hava durumu servisi neden sahte nesneyle değiştirildi?**
Gerçek servis her gün farklı veri döndürür ve ağ bağlantısına bağlıdır. Testlerin deterministik olması,
yani her çalıştırmada aynı sonucu vermesi gerekir.

**Testlerde "bugün" nasıl sabitlendi?**
`Clock` nesnesi Spring bean'i olarak tanımlandı; testlerde `Clock.fixed(...)` ile sabit bir tarih kullanılır.

**Hava durumu servisi yanıt vermezse ne olur?**
Uygulama çalışmaya devam eder: OpenWeatherMap'e ulaşılamazsa Open-Meteo'ya geçilir; o da yanıt vermezse
hata loglanır ve takvim hava durumu olmadan, temel kurala göre hesaplanır.

**Biri kendini yönetici yapabilir mi?**
Hayır. Giriş sayfasında yönetici sekmesi yok; yeni hesaplar her zaman "Kullanıcı" olarak açılır. Yöneticiler sunucu
ayarında (`YESILIM_ADMIN_EMAILS`) tanımlanır, bahçıvan rolünü yalnızca yönetici verir. Yetkiyi sunucu, her istekte
hesabın veritabanındaki rolüne bakarak verir; yetkisiz istek `403` alır. AI ajanının sabit senaryolarından biri (R08)
kullanıcının kendine yönetici rolü verememesini her çalıştırmada sınar.

**Yönetici kullanıcıların bitkilerini görebilir mi?**
Hayır. Roller tamamen ayrıdır: yönetici ve bahçıvan kullanıcı uçlarına istek atarsa `403` alır; yönetici yalnızca
sayıları görür. Bu kural sunucuda uygulanır ve `RoleSeparationIT` her kullanıcı ucunu iki rol için tek tek dener.

**119 bitkinin görselleri nereden geliyor?**
Fotoğraf kullanılmadı (telif, boyut ve dış adres bağımlılığı). Her türün bir çizim tarifi var; tek bir çizim motoru
tarifi SVG'ye dönüştürür. Bir test, iki türün aynı tarifi paylaşmadığını ve migration'lardaki her türün tarifi
olduğunu denetler; bahçıvanın sonradan eklediği tür, kategorisinin çizimini alır.

**Pipeline'da bir test başarısız olursa ne olur?**
Sonraki aşamalar `needs:` bağımlılığı nedeniyle çalışmaz, deploy yapılmaz ve Pull Request birleştirilemez.

**AI test ajanını geleneksel testlerden ayıran nedir?**
Geleneksel testler önceden yazılmış senaryoları çalıştırır. Ajan ise senaryoları gereksinimlerden kendisi
üretir, uç durumları dener, eksik testleri tespit eder ve hata loglarını yorumlar.

**LLM yanlış bir şey söylerse ya da uydurursa ne olur?**
Pipeline'ın kararını LLM vermez. Senaryoları LLM önerir, ama geçti/kaldı kararını koddaki 8 değişmez kural verir.
Eksik test ve hata analizinde LLM'in her önerisi verilen bir kanıta (testsiz bir koda ya da kırılan bir teste) bağlı
olmak zorunda; bağlı değilse atılır ve raporda kaç önerinin atıldığı yazar.

**LLM'e ulaşılamazsa ne olur?**
Repodaki 16 sabit senaryo yine çalışır, eksik testler ve kırılan testler LLM'siz listelenir. Yalnızca `main`'de (deploy
öncesi) LLM'den senaryo alınamazsa aşama kırılır; böylece AI testi sessizce atlanıp deploy yapılamaz.

**Şifreler ya da anahtarlar LLM'e gidiyor mu?**
Hayır. Anahtarlar yalnızca GitHub Secrets'tan ortam değişkeni olarak gelir ve hiçbir yere yazılmaz. Hata analizinde
günlükler LLM'e gitmeden önce taranır; şifre, anahtar ve belirteçler `***` ile maskelenir.

**Neden Jenkins değil de GitHub Actions, neden Playwright değil de Selenium?**
Kısaca: GitHub Actions kurulum ve sunucu gerektirmiyor, kodla aynı yerde; Selenium duyurunun gereği ve Java'da
standart. Bütün araçların karşılaştırması: [ARAC_SECIMLERI.md](ARAC_SECIMLERI.md).

**Deploy'un başarılı olduğunu nasıl anlıyorsunuz?**
Deploy aşaması Render'a "yayına al" deyip bitmiyor. Uygulamanın `/actuator/info` ucundaki commit kimliği yeni commit
olana ve `/actuator/health` "UP" diyene kadar bekliyor, sonra arayüzün açıldığını ve API'nin giriş istediğini
deniyor. Render yeni sürüm sağlıklı olana kadar eskisini sunduğu için yalnızca "UP" görmek yetmez; eski sürüm hâlâ
yayındaysa aşama kırılır ([CI_CD.md](CI_CD.md#deploy)).

**Yayına çıkan paket, test edilen paketin aynısı mı?**
Evet. Jar Build aşamasında bir kez üretiliyor; E2E ve AI ajanı bu jar'ı sınıyor, Docker imajı da bu jar'dan,
yeniden derlenmeden üretiliyor. Render imajı kendisi derlemiyor, pipeline'ın gönderdiği imajı çekiyor.

**İnternet olmadan AI ajanı çalışır mı?**
Evet, yerel modelle (Ollama, Qwen 2.5 7B). Ajan sağlayıcıyı yalnızca ayarla değiştiriyor. Yerel modelle yapılan
denemede küçük modelin hataları ajanın beş yeni denetimine dönüştü; ayrıntı:
[AI_AJAN.md](AI_AJAN.md#yerel-modelle-deneme-ollama).
