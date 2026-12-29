# Araç Seçimleri ve Alternatifler

Projede kullanılan her araç, değerlendirilen alternatifler ve seçimin gerekçesi. Ölçütler her başlıkta aynı:
**duyurunun gereği**, **ücretsiz olması**, **pipeline'da kurulum gerektirmemesi**, **testlerin güvenilirliği** ve
**Java ekosistemiyle uyum**.

Özet:

| Alan | Seçilen | Değerlendirilen alternatifler |
|---|---|---|
| CI/CD platformu | GitHub Actions | Jenkins, GitLab CI, CircleCI |
| Dil ve çatı | Java 21 + Spring Boot 3.5 | Quarkus, Micronaut, Jakarta EE |
| Build aracı | Maven | Gradle |
| Veritabanı ve şema | PostgreSQL 17 + Flyway | MySQL, H2; Liquibase, Hibernate `ddl-auto` |
| Birim testi | JUnit 5 + Mockito + AssertJ | TestNG, Hamcrest |
| Entegrasyon testinde veritabanı | Testcontainers (gerçek PostgreSQL) | H2 bellek içi veritabanı, ortak test veritabanı |
| Dış servis taklidi | WireMock, MockRestServiceServer | MockServer, elle yazılmış sahte sınıflar |
| E2E testi | Selenium WebDriver + Page Object | Playwright, Cypress |
| Kod kapsamı | JaCoCo | OpenClover, Cobertura |
| Statik analiz | Checkstyle | SpotBugs, PMD, SonarQube |
| Arayüz testi | Vitest + Testing Library | Jest |
| LLM | Groq (CI) + Ollama (yerel) | Gemini, OpenAI, Hugging Face, LM Studio |
| AI ajan altyapısı | Sade Java (JDK HttpClient + Jackson) | LangChain4j, Spring AI |
| Paketleme ve yayın | Docker + GitHub Container Registry + Render | Railway, Fly.io, Heroku, AWS/Azure |

## CI/CD platformu: GitHub Actions

| | GitHub Actions | Jenkins | GitLab CI | CircleCI |
|---|---|---|---|---|
| Kurulum | Yok; repo ile birlikte | Sunucu kurulup bakımı yapılmalı | Repo GitLab'a taşınmalı | Ayrı hesap ve bağlantı |
| Maliyet (açık repo) | Ücretsiz | Ücretsiz yazılım, sunucu masrafı | Ücretsiz katman | Ücretsiz katman, kredi sınırı |
| Docker (Testcontainers, Compose) | Sunucularda hazır | Kurulmalı | Runner ayarına bağlı | Var |
| PR entegrasyonu | Yerel: kontroller, yorumlar, branch koruma | Eklentiyle | Yerel (GitLab'da) | Eklentiyle |
| Pipeline tanımı | Repodaki YAML (`.github/workflows/ci.yml`) | Jenkinsfile | `.gitlab-ci.yml` | `.circleci/config.yml` |

**Neden GitHub Actions:** Kod zaten GitHub'da. Kurulacak ya da bakımı yapılacak bir sunucu yok; Docker, Chrome ve Java
sunucularda hazır olduğundan Testcontainers ve Selenium ek ayar istemiyor. PR'a durum kontrolü ve yorum yazmak, branch
korumasında "testler geçmeden birleştirilemez" kuralı yerel olarak var. Pipeline'ın tanımı kodla aynı repoda, aynı
gözden geçirmeden geçiyor.

**Jenkins ne zaman daha iyi olurdu:** Kurum içi, internete kapalı bir ağda ya da kendi donanımında çalışması gereken bir
pipeline'da. Bu projede o ihtiyaç yok; Jenkins sunucusunu ayakta tutmak projenin konusu dışında bir iş olurdu.

## Dil ve çatı: Java 21 + Spring Boot 3.5

Java duyurunun gereği. Spring Boot; web, güvenlik (Spring Security + JWT), veri erişimi (Spring Data JPA) ve test
desteği (MockMvc, test dilimleri, `@SpringBootTest`) için tek ve olgun bir ekosistem. Quarkus ve Micronaut daha hızlı
açılır ve daha az bellek kullanır; ama bu projede açılış süresi sorun değil, test araçları ve kaynaklar Spring'de çok
daha yaygın. Java 21'in `record`'ları ve `switch` ifadeleri DTO'ları ve kuralları kısa tutuyor.

## Build aracı: Maven

Gradle daha esnek ve büyük projelerde daha hızlı. Maven ise bildirimsel: `pom.xml` okunması ve gözden geçirilmesi
kolay, yaşam döngüsü (validate → compile → test → package → verify) pipeline aşamalarına birebir oturuyor. Unit testler
`test`, entegrasyon testleri `verify` aşamasında (Surefire / Failsafe) çalışıyor; Checkstyle `validate`'te, kapsam
kapısı `verify`'da. Arayüzün derlemesi bile bir Maven profiliyle (`-Pfrontend`) jar'ın içine giriyor.

## Veritabanı ve şema: PostgreSQL 17 + Flyway

PostgreSQL ücretsiz barındırma servislerinde (Render dahil) hazır geliyor ve hem yerelde hem testte Docker ile aynı
sürüm çalıştırılabiliyor. Şema değişiklikleri **yalnızca** Flyway migration'larıyla yapılıyor (V1–V13); uygulanmış bir
migration asla değiştirilmiyor. Liquibase de aynı işi yapar ama XML/YAML ile; Flyway'in düz SQL dosyaları gözden
geçirmesi daha kolay. Hibernate'in `ddl-auto` özelliği şemayı koddan üretir ama değişikliklerin geçmişini tutmaz ve
canlı veritabanında veri kaybı riski taşır.

## Birim testi: JUnit 5 + Mockito + AssertJ

JUnit duyurunun gereği; JUnit 5 parametreli testler (`@ParameterizedTest`, `@CsvSource`) ile sınır değer ve karar
tablosu tekniklerini doğrudan ifade etmeyi sağlıyor. Mockito bağımlılıkları (hava servisi, repository) sahte nesneyle
değiştiriyor. AssertJ'nin akıcı doğrulamaları (`assertThat(plan.nextFertilizing()).isEqualTo(TODAY.plusDays(20))`) hata mesajlarını Hamcrest'e
göre daha okunur yapıyor. Tarih `Clock` ile sabitlendiği için testler her gün aynı sonucu veriyor.

## Entegrasyon testinde veritabanı: Testcontainers

| | Testcontainers | H2 (bellek içi) | Ortak test veritabanı |
|---|---|---|---|
| Canlıdakiyle aynı veritabanı | Evet, PostgreSQL 17 | Hayır; SQL lehçesi ve kısıtlar farklı | Evet |
| Yalıtım | Her çalıştırmaya temiz konteyner | Evet | Hayır; testler birbirini etkiler |
| Gereken | Docker | Hiçbir şey | Ayakta duran bir sunucu |

**Neden Testcontainers:** H2'de geçen bir test PostgreSQL'de kırılabilir (ör. büyük/küçük harf, `ON CONFLICT`, kısıt
adları). Migration'ların ve veritabanı kurallarının gerçekten çalıştığını ancak canlıdakiyle aynı veritabanı gösterir.
GitHub Actions sunucularında Docker hazır olduğu için maliyeti yalnızca birkaç saniyelik konteyner açılışı.

## Dış servis taklidi: WireMock ve MockRestServiceServer

Hava durumu ve şehir arama servisleri testlerde gerçek ağa çıkmıyor: gerçek servis her gün farklı veri döndürür, kota
ve ağ hatası testleri rastgele kırar. Unit testlerde Spring'in `MockRestServiceServer`'ı istemci sınıfını HTTP
seviyesinde sınıyor; uygulamanın tamamında ve E2E ortamında **WireMock** gerçek bir HTTP sunucusu gibi davranıyor.
Ana servisin çökmesi, yavaşlaması, anahtarı reddetmesi ve bozuk yanıt vermesi bu sayede tekrarlanabilir biçimde
deneniyor. AI ajanının kendi testleri de LLM'i WireMock ile taklit ediyor. MockServer benzer yetenekte; WireMock'un
JUnit 5 eklentisi ve Docker imajı hem Java testlerinde hem Compose ortamında aynı aracın kullanılmasını sağladı.

## E2E testi: Selenium WebDriver

| | Selenium | Playwright | Cypress |
|---|---|---|---|
| Duyurunun gereği | **Evet** | Hayır | Hayır |
| Java desteği | Birinci sınıf | Var | Yok (yalnızca JavaScript) |
| Tarayıcılar | Hepsi (W3C WebDriver standardı) | Chromium, Firefox, WebKit | Ağırlıkla Chromium tabanlı |
| Bekleme | Açık beklemeler gerekir | Otomatik bekleme | Otomatik bekleme |

**Neden Selenium:** Duyuru Selenium istiyor; ayrıca W3C standardı ve Java'da en yaygın araç. Playwright'ın otomatik
beklemesi ve daha hızlı çalışması gerçek avantajlar; Selenium'da bunun karşılığı olarak **Page Object** deseni ve
sayfa sınıflarında tek yerde toplanmış açık beklemeler kullanıldı. Kırılgan `Thread.sleep` yok. ChromeDriver'ı Selenium
Manager kendisi buluyor, CI'da tarayıcı penceresiz (headless) çalışıyor; hata anında ekran görüntüsü ve sayfa HTML'i
saklanıyor.

## Kod kapsamı: JaCoCo

Java'da fiilî standart: Maven eklentisi, satır ve dal kapsamı, HTML/XML/CSV rapor ve **kapsam kapısı** (`check`
hedefi) tek araçta. Unit ve entegrasyon testlerinin kapsamı ayrı ölçülüp birleştiriliyor; kapı %80'in altını kabul
etmiyor. XML raporu, AI ajanının eksik test analizinin de girdisi. OpenClover ve Cobertura daha az bakım görüyor.

## Statik analiz: Checkstyle

Checkstyle kod biçimini (satır uzunluğu, adlandırma, kullanılmayan importlar …) `validate` aşamasında denetliyor; ihlal
varsa derleme bile başlamıyor. SpotBugs ve PMD olası hataları arar, SonarQube hepsini bir panoda toplar; ama SonarQube
bir sunucu ya da hesap gerektirir. Bu projede hata yakalamanın yükünü testler ve kapsam kapısı taşıyor; Checkstyle
kodun her modülde (backend, E2E, AI ajanı) aynı biçimde kalmasını sağlıyor.

## Arayüz testi: Vitest + Testing Library

Arayüz Vite ile derlendiği için Vitest aynı ayarları (TypeScript, JSX) ek yapılandırma olmadan kullanıyor; Jest'te
bunun için ayrı dönüştürücüler gerekirdi. Testing Library bileşenleri kullanıcının gördüğü gibi (rol, etiket, metin)
sınıyor; uygulama içi ayrıntılara bağlı kırılgan testleri önlüyor. Sonuçlar JUnit XML olarak da yazılıyor; böylece
pipeline'ın sonuç tablosu ve AI ajanının hata analizi arayüz testlerini de okuyabiliyor.

## LLM: Groq (CI) + Ollama (yerel)

| | Groq | Gemini | OpenAI | Ollama (yerel) |
|---|---|---|---|---|
| Ücret | Ücretsiz katman | Ücretsiz katman | Ücretli | Ücretsiz |
| Anahtar | Gerekir | Gerekir | Gerekir | Gerekmez |
| Model | Açık modeller (ör. GPT-OSS 120B) | Gemini | GPT | Açık modeller (ör. Qwen 2.5 7B) |
| Hız | Çok hızlı | Hızlı | Hızlı | Donanıma bağlı |
| CI'da kullanım | Kolay | Kolay | Kolay | Zor (model indirme, GPU yok) |
| Veri bilgisayardan çıkar mı | Evet | Evet | Evet | Hayır |

**Neden ikisi birden:** Duyuru "ücretsiz LLM API veya yerel model" diyor. CI'da **Groq**: ücretsiz, hızlı ve büyük bir
açık model sunuyor; GitHub Actions sunucusunda yerel model çalıştırmak (GPU yok, gigabaytlarca indirme) pratik değil.
Yerelde **Ollama**: anahtar ve internet gerektirmiyor, veri bilgisayardan çıkmıyor, sunumda bağlantıdan bağımsız
çalışıyor.

**Denemede görülen:** Qwen 2.5 7B, 8 GB ekran kartında üç görevi de tamamladı (hata analizi ~30 sn, eksik test
analizi ~2 dk, senaryo testi 1,5–6 dk). İki ayar gerekti: Ollama'nın varsayılan 4 bin token'lık bağlamı talimatı
kesiyordu, 16 bin token'a çıkarıldı (`ai-agent/ollama/Modelfile`). Küçük model büyük bir modelin yapmayacağı hatalar
yaptı (uydurma yer tutucu, başka sınıfın testi); bunlar ajana yeni denetimler olarak eklendi. Ayrıntı:
[AI_AJAN.md](AI_AJAN.md#yerel-modelle-deneme-ollama). Kalite ve hız açısından CI için büyük model (Groq) doğru seçim;
Ollama yedek ve internetsiz gösterim için.

Ajan **OpenAI uyumlu** tek bir istemci kullanıyor; Groq, Ollama, Gemini'nin uyumlu ucu ve benzerleri aynı biçimi
konuştuğu için sağlayıcı koda dokunmadan, yalnızca `LLM_BASE_URL` ve `LLM_MODEL` ayarıyla değişiyor. Bir sağlayıcının
ücretsiz katmanı değişirse ya da kapanırsa projeyi etkilemiyor. OpenAI ücretli olduğu için seçilmedi.

## AI ajan altyapısı: sade Java

LangChain4j ve Spring AI; LLM istemcileri, araç çağırma (tool calling), bellek ve vektör veritabanı gibi yapı taşları
sunar. Bu ajanın ihtiyacı daha dar: bir talimat ve bağlam gönderip **JSON** cevap almak, sonra cevabı kodla denetlemek.
Bunun için JDK'nın `HttpClient`'ı ve Jackson yetti (LLM istemcisi 136 satır). Kazanç:

- Her adım görünür ve test edilebilir: LLM'e ne gittiği, ne geldiği, neyin atıldığı.
- Ajan, test ettiği uygulamadan ve bir çatının sürüm değişikliklerinden bağımsız; pipeline'da hızlı açılıyor.
- Kararı LLM'e bırakan otomatik "ajan döngüleri" yerine akış kodda sabit: [AI_AJAN.md](AI_AJAN.md#temel-ilke-llm-önerir-kod-karar-verir).

Ajan birden çok araç arasında kendi seçim yapması gereken, uzun konuşmalar yürüten bir yapıya dönüşseydi LangChain4j
gibi bir çatı mantıklı olurdu.

## Paketleme ve yayın: Docker + GitHub Container Registry + Render

Uygulama ve arayüz **tek bir jar** olarak Build aşamasında bir kez üretiliyor; E2E ve AI aşamaları bu jar'ın aynısını
sınıyor. Docker imajı bu jar'ı her ortamda aynı biçimde çalıştırıyor.

| | Render | Railway | Fly.io | Heroku | AWS / Azure |
|---|---|---|---|---|---|
| Ücretsiz web servisi | Var (boşta uyur) | Deneme kredisi | Sınırlı | Yok | Ücretsiz katman, karmaşık kurulum |
| Yönetilen PostgreSQL | Var | Var | Var | Ücretli | Var |
| Docker'dan yayın | Var | Var | Var | Var | Var |
| Kurulum zorluğu | Düşük | Düşük | Orta | Düşük | Yüksek |

**Neden Render:** Ücretsiz bir web servisi ve yönetilen PostgreSQL'i aynı yerde, Docker imajından yayınlıyor; bir
"deploy kancası" ile pipeline'ın sonunda tetiklenebiliyor. Ücretsiz servisin bir süre boşta kalınca uyuması ve ilk
istekte yavaş açılması bir ders projesi için kabul edilebilir; pipeline yayından sonra sağlık kontrolünü bu yüzden
birkaç kez dener.

**Neden imajı pipeline üretiyor, Render değil:** Render repodaki Dockerfile'dan imajı kendisi de üretebilir. Ama o
zaman yayına çıkan paket, testlerden geçen paket değil, aynı koddan yeniden derlenmiş bir başkası olurdu. Bu yüzden
imaj CI'da, Build aşamasının sınanan jar'ından üretiliyor, commit kimliğiyle etiketlenip GitHub Container Registry'ye
(açık repolar için ücretsiz, ayrı hesap gerektirmiyor) gönderiliyor ve Render'a deploy hook'uyla tam olarak hangi
imajı yayına alacağı söyleniyor. Docker Hub da kullanılabilirdi; ayrı hesap ve anahtar gerektirdiği için seçilmedi.

## Hava durumu servisleri: OpenWeatherMap + Open-Meteo

İki bağımsız servis kullanılıyor: OpenWeatherMap ana servis, Open-Meteo (anahtar istemez) yedek. Ana servis çökerse,
yavaşlarsa ya da anahtarı reddederse uygulama yedeğe geçiyor; ikisi de yanıt vermezse sulama takvimi hava durumu
olmadan, temel kurala göre hesaplanıyor. Bu dayanıklılık entegrasyon testlerinde WireMock ile tek tek sınanıyor.
