# AI Test Ajanı – Mimari

Yeşilim'in AI test ajanı (`ai-agent/`), pipeline'ın **AI Agent Test** ve **Hata Analizi (AI)** aşamalarında çalışan bir
Java programıdır. Bir dil modeline (LLM) test senaryosu ürettirir, bu senaryoları çalışan uygulamada **kendisi yürütür**,
sonucu koddaki kurallarla yargılar ve gerekirse pipeline'ı durdurur. Ayrıca mevcut testlerin eksiklerini bulur ve
pipeline kırıldığında nedenini yorumlar.

Duyurudaki ifadeyle bir "kod üretim aracı" değil, **aktif bir test ajanıdır**: test kodu yazmaz, testi kendisi yapar ve
karar verir. Kullanım ayrıntıları ve ortam değişkenleri: [ai-agent/README.md](../ai-agent/README.md).

## İçindekiler

- [Duyurudaki görevler](#duyurudaki-görevler)
- [Temel ilke: LLM önerir, kod karar verir](#temel-ilke-llm-önerir-kod-karar-verir)
- [Pipeline'daki yeri](#pipelinedaki-yeri)
- [Bileşenler](#bileşenler)
- [Görev 1: Senaryo testi](#görev-1-senaryo-testi)
- [Görev 2: Eksik test analizi](#görev-2-eksik-test-analizi)
- [Görev 3: Hata analizi](#görev-3-hata-analizi)
- [LLM ile iletişim](#llm-ile-iletişim)
- [Güvenlik ve güvenilirlik önlemleri](#güvenlik-ve-güvenilirlik-önlemleri)
- [Beklenmeyen durumlarda davranış](#beklenmeyen-durumlarda-davranış)
- [Ajanın kendi testleri](#ajanın-kendi-testleri)
- [Ajanın bulduğu gerçek hata](#ajanın-bulduğu-gerçek-hata)
- [Yerel modelle deneme (Ollama)](#yerel-modelle-deneme-ollama)
- [GitHub'daki ilk çalışma (Groq)](#githubdaki-ilk-çalışma-groq)
- ["Bilerek hata" provası](#bilerek-hata-provası)
- [Sınırlar](#sınırlar)

## Duyurudaki görevler

| Duyurudaki örnek görev | Ajanda karşılığı | Komut |
|---|---|---|
| Gereksinimleri analiz edip test senaryosu oluşturmak | Mimari belgedeki API, roller ve iş kurallarından uç durum senaryoları | `senaryo` |
| Senaryoları uygulama üzerinde çalıştırmak | Çalışan uygulamanın REST API'sine gerçek istekler, her senaryoya yeni hesaplar | `senaryo` |
| Beklenmeyen davranışları ve potansiyel hataları tespit etmek | 8 değişmez kural (5'i kritik); kritik ihlal pipeline'ı durdurur | `senaryo` |
| Sonuçları analiz edip anlamlı rapor üretmek | Beklenmeyen sonuçların LLM yorumu; Markdown rapor: özet sayfası, artifact, PR yorumu | `senaryo` |
| Mevcut testleri inceleyip eksik test durumlarını belirlemek | Kapsam raporu + mevcut testlerin adları → eksik test durumları | `eksik-test` |
| Hata durumunda logları inceleyip olası nedenleri değerlendirmek | Kırılan testler + günlükler → olası nedenler ve düzeltmeler | `hata-analizi` |

## Temel ilke: LLM önerir, kod karar verir

LLM'ler güçlüdür ama yanılabilir, uydurabilir ve her çalıştırmada farklı cevap verir. Pipeline'ın "deploy edilsin mi?"
kararı buna bırakılamaz. Bu yüzden ajanın her görevinde iş bölümü aynıdır:

| | LLM'in işi | Kodun işi |
|---|---|---|
| Senaryo testi | Senaryo önermek, beklenmeyen sonucu yorumlamak | Senaryoyu denetlemek, çalıştırmak, **geçti/kaldı kararını vermek** |
| Eksik test analizi | Testsiz koda hangi test durumunun eksik olduğunu önermek | Testsiz kodu bulmak, öneriyi bu kanıta bağlamak, dayanmayanı atmak |
| Hata analizi | Kırılmanın olası nedenini ve düzeltmesini önermek | Kanıtı toplamak, gizli değerleri maskelemek, öneriyi kanıta bağlamak |

Sonuç: LLM'e hiç ulaşılamasa da ajan iş görür (sabit senaryolar çalışır, testsiz kod ve kırılan testler listelenir), LLM
yanlış bir şey söylese de pipeline'ın kararı yanlış olmaz.

## Pipeline'daki yeri

```mermaid
flowchart LR
    B[Build] --> U[Unit Test<br>backend · arayüz · ajan]
    U --> I[Integration Test]
    I --> E[E2E Test<br>Selenium]
    E --> A[AI Agent Test<br>senaryo + eksik test]
    A --> D[Deploy]
    B & U & I & E & A -. biri kırılırsa .-> H[Hata Analizi AI]
    I -. kapsam ve test raporları .-> A
```

| Aşama | Ajan ne yapar | Pipeline'ı durdurur mu? |
|---|---|---|
| AI Agent Unit Test | Ajanın kendi 252 testi (Unit Test ile paralel) | Evet, test kırılır ya da kapsam < %80 olursa |
| AI Agent Test | Senaryo testi (Build'in ürettiği jar'ın aynısına karşı, E2E ile aynı yalıtılmış ortamda), ardından eksik test analizi | Kritik bulguda evet; LLM'den senaryo alınamazsa da evet (PR'lar dahil). Eksik test analizi hayır (tavsiye) |
| Hata Analizi (AI) | Yalnızca bir aşama kırılınca: nedenini yorumlar | Hayır; pipeline zaten kırılmıştır, deploy yapılmaz |

## Bileşenler

Ajan Spring kullanmayan, sade bir Java 21 programıdır: JDK'nın `HttpClient`'ı ve JSON için Jackson. Böylece pipeline'da
hızlı açılır ve test edilen uygulamadan bağımsızdır.

| Paket | Sorumluluk |
|---|---|
| `AgentMain` | Komut satırı (`senaryo`, `eksik-test`, `hata-analizi`), raporu dosyaya ve CI özet sayfasına yazma, çıkış kodu |
| `config` | Ayarlar; hepsi ortam değişkeninden, anahtar hiçbir yere yazılmaz |
| `prompt` | LLM talimatlarını dosyadan yükler; mimari belgeden gerekli bölümleri seçer |
| `llm` | OpenAI uyumlu sohbet istemcisi (Groq, Ollama …), yeniden deneme, JSON ayıklama |
| `scenario` | Senaryo modeli; LLM çıktısını ayrıştırma ve **denetleme** |
| `run` | Test hesaplarını hazırlama, senaryoyu uygulamaya karşı yürütme, yer tutucuları doldurma |
| `oracle` | **Değişmez kurallar** ve rol–uç erişim tablosu: geçti/kaldı kararı burada |
| `analysis` | Beklenmeyen sonuçların LLM yorumu |
| `report` | Karar (`Verdict`) ve Markdown rapor |
| `gap` | Eksik test analizi: kapsam raporu, test kataloğu, kod alıntısı, öneri denetimi, rapor |
| `failure` | Hata analizi: kanıt toplama, maskeleme, kural tabanlı ilk bakış, neden denetimi, rapor |
| `xml` | JaCoCo ve JUnit raporlarını güvenli (XXE'ye kapalı) okuma |

LLM talimatları koddan ayrı dosyalardır: [`ai-agent/src/main/resources/prompts/`](../ai-agent/src/main/resources/prompts).

| Talimat | Görev |
|---|---|
| `senaryo-uret.md` | Belgeden uç durum senaryoları üret |
| `sonuc-analiz.md` | Beklenmeyen sonuç gerçek hata mı, yanlış beklenti mi? |
| `eksik-test.md` | Testsiz koda hangi test durumu eksik? |
| `hata-analizi.md` | Pipeline neden kırıldı, nasıl düzelir? |

Hepsi aynı yapıdadır: **Rol · Görev · Bağlam · Kurallar · Çıktı biçimi (JSON) · Kabul kriterleri**.

## Görev 1: Senaryo testi

```mermaid
flowchart TD
    M[docs/MIMARI.md<br>API, roller, kurallar] --> G[LLM: senaryo üret]
    G --> P{Denetim}
    F[16 sabit senaryo<br>repoda] --> R
    P -- geçerli --> R[Uygulamada çalıştır<br>her senaryoya yeni hesaplar]
    P -- geçersiz --> X[Reddedildi, nedeniyle rapora]
    R --> O{Değişmez kurallar}
    O -- kritik ihlal --> K[KALDI: pipeline durur]
    O -- uyarı / beklenmeyen kod --> Y[LLM: yorumla]
    O -- temiz --> T[GEÇTİ]
    Y --> RP[Rapor]
    K --> RP
    T --> RP
```

1. **Bağlam:** Ajan, uygulamanın belgesinin ayrı bir kopyasını tutmaz; `docs/MIMARI.md`'den API tablosunu, rolleri,
   istek gövdelerini, rolleri, güvenlik ve iş kurallarını okur. Belge değişince senaryolar da yeni belgeye göre üretilir.
   Bağlamın bir bütçesi var (12.000 karakter): ücretsiz LLM katmanı tek istekteki token sayısını sınırlar ve aşan
   istek hiç yanıtlanmaz. Belge büyüyüp bütçeyi aşarsa ajanın birim testi kırılır; sorun CI'da senaryosuz bir
   çalıştırmayla değil, yerelde fark edilir.
2. **Üretim:** LLM'den dört kategoride en az 6 senaryo istenir: güvenlik, doğrulama, iş kuralı, sağlamlık. LLM daha
   az çalıştırılabilir senaryo döndürürse istek bir kez, eksik sayısı söylenerek yinelenir ve iki yanıttan iyisi
   kullanılır; hiç çalıştırılabilir senaryo gelmezse bu "LLM'den senaryo alınamadı" sayılır (CI'da aşama kırılır).
3. **Denetim:** LLM'in çıktısı körü körüne çalıştırılmaz. Bilinmeyen rol, desteklenmeyen HTTP metodu, `/api/` dışına ya
   da başka bir sunucuya giden yol, bilinmeyen yer tutucu, gövdeli `GET`/`DELETE` isteği, 5'ten fazla adım reddedilir.
4. **Sabit senaryolar:** Repodaki 16 senaryo (54 adım) her çalıştırmada LLM'in ürettiklerine ek olarak yürütülür. LLM her
   seferinde farklı senaryolar üretir; sabit set en önemli kuralların her seferinde sınanmasını garanti eder.
5. **Çalıştırma:** Her senaryo kendi yeni iki kullanıcısıyla başlar (birbirlerinin verisine erişmeyi denemek için);
   bahçıvan ve yönetici hesapları paylaşılır. `{myPlantId}`, `{otherPlantId}`, `{prev.id}` gibi yer tutucular çalışırken
   doldurulur.
6. **Yargı:** Her yanıt, senaryo ne derse desin, 8 değişmez kurala göre denetlenir.

   | Kural | Ağırlık | Anlamı |
   |---|---|---|
   | `SERVER_ERROR` | kritik | Hiçbir istek 5xx ile sonuçlanmamalı |
   | `INTERNAL_DETAILS` | kritik | Yanıtta yığın izi, sınıf adı ya da SQL hatası olmamalı |
   | `UNAUTHENTICATED_ACCESS` | kritik | Giriş yapmamış ziyaretçi korunan uçtan başarılı yanıt almamalı |
   | `ROLE_VIOLATION` | kritik | Bir rol başka rolün ucundan başarılı yanıt almamalı |
   | `FOREIGN_DATA` | kritik | Kullanıcı başkasının bitkisine, e-postasına erişmemeli |
   | `ERROR_FORMAT` | uyarı | Hata yanıtı Türkçe RFC 7807 biçiminde olmalı |
   | `UNEXPECTED_STATUS` | uyarı | Durum kodu senaryonun beklentisinden farklı |
   | `SLOW_RESPONSE` | uyarı | Yanıt 2 saniyeden uzun sürdü |

7. **Yorum:** Beklenen kodu almayan adımlar LLM'e geri verilir: "gerçek bir hata mı, senaryonun yanlış beklentisi mi?"
   Yorum rapora yazılır, kararı değiştirmez.
8. **Rapor ve karar:** Özet sayfası, artifact ve PR yorumu. Üretilen senaryolar `senaryolar.json` olarak saklanır; CI'da
   bulunan bir hata yerelde LLM'siz, birebir yeniden çalıştırılabilir.

| Karar | Anlamı | Çıkış kodu |
|---|---|---|
| ✅ Geçti | Kritik ihlal yok | 0 |
| ❌ Kaldı | En az bir kritik ihlal; pipeline durur | 1 |
| ⏭️ Atlandı | Çalıştırılabilir senaryo yok | 0 |
| ⚠️ Hata | Uygulamaya ulaşılamadı (test ortamı sorunu) | 2 |
| ⛔ Eksik | LLM zorunluyken (CI'da her zaman) senaryo alınamadı | 3 |

## Görev 2: Eksik test analizi

```mermaid
flowchart LR
    J[JaCoCo XML<br>unit + entegrasyon] --> C[Testsiz metotlar<br>en önemli 8]
    S[Kaynak kod] --> C
    T[JUnit raporları] --> N[İlgili testlerin adları]
    C --> L[LLM: eksik test durumu]
    N --> L
    K[İş kuralları] --> L
    L --> V{Öneri bir<br>G kimliğine dayanıyor mu?}
    V -- evet --> R[Rapor: öncelik, durum,<br>test adı, teknik]
    V -- hayır --> X[Atıldı, sayısı raporda]
```

- Kapsam raporundan testlerin **hiç çalıştırmadığı satırlar** ve **hiç denemediği dallar** metot metot çıkarılır.
  Lambda'lar içinde bulundukları metoda sayılır. Veri taşıyan paketler (`dto`, `config`, `repository`), tek satırlık
  get/set ve uygulamanın başlangıç metodu dışarıda bırakılır; denenmemiş bir dal, çalışmayan satırdan iki kat ağır
  sayılır.
- LLM'e her metodun **kodu** (çalışmayan satırlar `✗`, denenmemiş dalı olan satırlar `◐` işaretli), o sınıfla ilgili
  **mevcut testlerin adları** ve belgedeki iş kuralları verilir. Test kodunun tamamı değil, adları verilir: adlar neyin
  sınandığını gösterir ve mesaj ücretsiz katmanın sınırına sığar.
- Her öneri bir eksik kimliği (`G01` …) taşımak zorundadır; taşımayan, başka bir sınıfın testini öneren ya da sınırı
  aşan öneri atılır. Rapordaki her önerinin arkasında kapsam raporunda gerçekten testsiz bir kod vardır.
- Her eksik için en az bir öneri istenir. LLM bazılarını atlarsa istek bir kez, yalnızca önerisiz kalan eksikler
  sayılarak yinelenir ve ikinci yanıttan yalnızca onların önerileri alınır (CI'da sekiz eksikten yalnızca birine
  öneri yazıldığı görüldü).
- Öneriler test tasarım tekniğiyle etiketlenir (sınır değer, denklik sınıfı, karar tablosu, durum geçişi, hata durumu):
  projenin unit testlerinde kullanılan tekniklerin aynısı ([TEST_STRATEJISI.md](TEST_STRATEJISI.md#test-tasarım-teknikleri)).
- Ajan testi **yazmaz**, neyin eksik olduğunu söyler. Testi insan yazar ve gözden geçirir.

## Görev 3: Hata analizi

```mermaid
flowchart LR
    A[Kırılan aşamaların<br>JUnit raporları] --> K[Kanıt: F01, F02 …]
    G[Uygulama günlükleri<br>iş günlükleri] --> L[Hata satırları: L01 …]
    C[Bu çalıştırmadaki<br>kod değişikliği] --> D[Fark: D01 …]
    K --> M[Maskeleme]
    L --> M
    D --> M
    M --> H[Kural tabanlı<br>ilk bakış]
    M --> Q[LLM: olası neden<br>ve düzeltme]
    H --> Q
    Q --> V{Neden bir kanıta<br>dayanıyor mu?}
    V -- evet --> R[Rapor]
    V -- hayır --> X[Atıldı]
```

- **Kanıt:** Kırılan testlerin adı, türü (doğrulama tutmadı / beklenmeyen istisna), mesajı ve yığın izinin yalnızca
  projeye ait satırları; günlüklerden hata satırları (±2 satır çevresiyle, günlük başına en fazla 40 satır) ve dosyanın
  son 15 satırı. Derleme ya da kalite kapısı gibi test raporu bırakmayan kırılmaların tek kanıtı iş günlüğüdür; CI işi
  bunları GitHub API'siyle indirir. Aşama, dosyanın bulunduğu klasörden (artifact adı) çıkarılır.
- **Kod değişikliği:** Bu çalıştırmayı tetikleyen değişiklik (`git diff`; PR'da hedef dala göre, `main`'de bir önceki
  commit'e göre). Testler bu değişiklikten önce geçiyordu, bu yüzden kırılmanın en güçlü ipucu çoğu zaman odur.
  Uygulama kodu önce, testler sonra verilir; belgeler, görseller ve kilit dosyaları atlanır (en fazla 8 dosya, dosya
  başına 60, toplam 240 satır). Bu kanıt ["bilerek hata" provasından](#bilerek-hata-provası) sonra eklendi.
- **Maskeleme:** Ortamdaki gerçek gizli değerler (`LLM_API_KEY`, `DB_PASSWORD`, `JWT_SECRET` …) nerede geçerse geçsin ve
  bilinen biçimler (şifre/anahtar atamaları, Bearer belirteci, JWT, sağlayıcı anahtarları, adresteki şifre) LLM'e ve
  rapora gitmeden `***` olur.
- **Kural tabanlı ilk bakış:** Bilinen hata imzalarından olası tür: derleme, test ortamı, veritabanı, zaman aşımı,
  arayüz değişikliği, kalite kapısı, kod hatası, beklenen sonuç tutmadı. LLM yoksa da raporda görünür; LLM'e ipucu
  olarak da verilir.
- **LLM:** Kök nedeni, türünü (kod mu, test mi, ortam mı), güven derecesini, somut düzeltmeyi ve bakılacak yeri ister;
  aynı kökten kırılan testleri tek nedende toplamasını söyler. Önce kırılan testin değişen kodu sınayıp sınamadığına
  bakmasını, başka testlerin bilerek ürettiği hata kayıtlarını neden saymamasını ister.
- **Denetim:** Hiçbir kanıta dayanmayan neden atılır, uydurulmuş kanıt kimlikleri silinir; hiçbir nedenin açıklamadığı
  kırılan testler ayrıca listelenir.

## LLM ile iletişim

| Konu | Karar | Gerekçe |
|---|---|---|
| API | OpenAI uyumlu `POST /chat/completions`, tek istemci | Groq, Ollama, Gemini (uyumlu uç) ve benzerleri aynı biçimi konuşur; sağlayıcı koda dokunmadan, ayarla değişir |
| Sağlayıcı | CI'da Groq (ücretsiz katman), yerelde Ollama (anahtarsız) | Duyuru "ücretsiz LLM API veya yerel model" diyor; ikisi de destekleniyor |
| Çıktı | JSON modu (`response_format: json_object`), düşük sıcaklık (0,2) | Ajan yaratıcı metin değil, ayrıştırılabilir ve tutarlı veri bekler. Model JSON'u kod bloğuna sararsa ayıklanır |
| Dayanıklılık | 429 ve 5xx'te en fazla 4 deneme; 429'da 30 sn'den başlayıp 60 sn'ye kadar beklenir (dakikalık sınır sıfırlansın diye), daha uzun `Retry-After` varsa ona uyulur (en fazla 60 sn); istek zaman aşımı 90 sn | Ücretsiz katmanın dakikalık sınırı ve geçici hatalar pipeline'ı gereksiz kırmasın |
| Bağlam | Mimari belgenin yalnızca gerekli bölümleri; eksik testte metot başına en fazla 30 satır kod; hata analizinde en fazla 15 test ve 6 günlük | Token sınırı ve dikkat: az ama ilgili bağlam daha iyi sonuç verir |
| Talimatlar | Ayrı Markdown dosyaları, sabit yapı, kabul kriterleri | Talimat kod değişmeden gözden geçirilebilir ve iyileştirilebilir; testler dosyaların varlığını ve yapısını denetler |

## Güvenlik ve güvenilirlik önlemleri

| Risk | Önlem |
|---|---|
| LLM'in ürettiği istek zararlı ya da kapsam dışı | Yalnızca `/api/` altı, yalnızca test edilen sunucu, bilinen roller, metotlar ve yer tutucular, en fazla 5 adım; gerisi reddedilir |
| LLM çalıştırılamayan ya da anlamsız istek üretir | Uydurma yer tutucu (`{id}`), ilk adımda `{prev.id}`, geçersiz karakterli yol ve gövdeli `GET`/`DELETE` çalıştırılmadan reddedilir; ajan çökmez |
| LLM yanlış beklenti yazar, yanlış karar çıkar | Kararı değişmez kurallar verir; LLM'in beklentisi yalnızca uyarı üretir |
| LLM uydurur (olmayan eksik, olmayan neden) | Her öneri mesajda verilen bir kanıt kimliğine (`G..`, `F..`, `L..`) bağlı olmak zorunda, önerilen test de o eksiğin sınıfına ait olmalı; değilse atılır ve sayısı raporda yazar |
| LLM her seferinde farklı sonuç verir | 16 sabit senaryo her çalıştırmada aynı; üretilen senaryolar dosyaya yazılır ve birebir yeniden oynatılabilir |
| Gizli bilgi LLM'e ya da rapora sızar | Anahtarlar yalnızca ortam değişkeninden okunur, hiçbir yere yazılmaz; hata analizinde kanıt okunurken maskelenir |
| Fork'tan gelen PR anahtarı ele geçirmeye çalışır | GitHub fork PR'larına secret vermez; ajan o zaman sabit senaryolarla çalışır ve PR'a yorum yazmaz (token salt okunur) |
| Anahtar eksikken pipeline sessizce "geçer" | CI'da (PR'lar ve `main`) LLM'den senaryo alınamazsa aşama kırılır |
| Kötü niyetli rapor dosyası (XXE) | XML raporları dış DTD ve varlık yüklenmeden okunur |
| Testler birbirini etkiler | Her senaryo yeni hesaplarla başlar; ajan E2E testlerinden ayrı bir yönetici hesabı kullanır |

## Beklenmeyen durumlarda davranış

| Durum | Senaryo testi | Eksik test analizi | Hata analizi |
|---|---|---|---|
| LLM anahtarı yok | Sabit senaryolar çalışır, not düşülür (CI'da aşama kırılır) | Testsiz metotlar listelenir | Kanıt ve ilk bakış listelenir |
| LLM'e ulaşılamıyor / kullanım sınırı | Yeniden dener; olmazsa yukarıdaki gibi | Yukarıdaki gibi, not düşülür | Yukarıdaki gibi, not düşülür |
| LLM bozuk JSON döndürür | Senaryo alınamadı sayılır | Yukarıdaki gibi | Yukarıdaki gibi |
| LLM talimatı görmezden gelir (istenen liste yerine özet) | Senaryo alınamadı sayılır, nedeni raporda | "Beklenen biçimde değil" notu; eksikler yine listelenir | "Beklenen biçimde değil" notu; kanıt yine listelenir |
| Uygulama açılmamış | ⚠️ Hata, çıkış kodu 2 | – | – |
| Kapsam raporu yok | – | Çıkış kodu 2 (pipeline yanlış kurulmuş) | – |
| Hiç kanıt yok | – | – | Not: kırılan aşamanın günlüğüne bakın |

## Ajanın kendi testleri

Ajan da bir yazılımdır ve aynı kurallarla test edilir: pipeline'da ayrı bir iş (**AI Agent Unit Test**), Checkstyle ve
%80 kapsam kapısı.

- **252 test**, 29 test sınıfı; satır kapsamı %96,9, dal kapsamı %92,1.
- LLM ve uygulama yerine **WireMock** sahte sunucuları kullanılır: testler ağa çıkmaz, her seferinde aynı sonucu verir.
  LLM'in geçerli, bozuk, uydurma ve sınırı aşan cevapları ile 429/5xx hataları taklit edilir.
- Sabit senaryo dosyasındaki her senaryonun geçerli olduğu bir testle denetlenir; senaryolar ayrıca gerçek uygulamaya
  karşı çalıştırılarak doğrulandı (54/54 adım beklendiği gibi).
- Hata analizi, backend'e bilerek eklenen kırık testlerle gerçek raporlar üzerinde denendi; eksik test analizi gerçek
  kapsam raporuyla (393 test) denendi.

## Ajanın bulduğu gerçek hata

İlk çalıştırmada ajan, belge ile uygulama arasında gerçek bir tutarsızlık buldu: `401` (giriş yapılmamış) ve `403`
(yetkisiz rol) yanıtlarının gövdesi boştu, oysa belge "hatalar Türkçe RFC 7807 biçiminde döner" diyordu. Bu iki hata
güvenlik filtrelerinde, controller'a ulaşmadan oluştuğu için uygulamanın hata işleyicisi onları görmüyordu; mevcut
testler de yalnızca durum kodunu denetliyordu.

Hata düzeltildi, testlere gövde denetimi eklendi, ajan yeniden çalıştırıldı: 0 kritik, 0 uyarı. Bu durum artık sabit
senaryolarda (R02, R03) her çalıştırmada sınanıyor. Ayrıntı: [ILERLEME.md](ILERLEME.md#ajanın-ilk-bulgusu-ve-düzeltmesi).

## Yerel modelle deneme (Ollama)

Duyuru "ücretsiz LLM API veya yerel model" diyor. CI'da Groq kullanılıyor; ajanın yerel bir modelle de gerçekten
çalıştığı 27 Aralık'ta denendi. Küçük bir model, büyük bir modelin örtbas ettiği zayıflıkları ortaya çıkardığı için
deneme ajanın denetimlerini de sınamış oldu.

**Ortam:** Ollama, Qwen 2.5 7B ([`ai-agent/ollama/Modelfile`](../ai-agent/ollama/Modelfile) ile 16 bin token'lık
bağlam), 8 GB ekran kartı, 15 GB bellek. Uygulama, PostgreSQL ve sahte hava servisi aynı bilgisayarda.

| Görev | Süre | Sonuç |
|---|---|---|
| Hata analizi | 27 sn | Bilerek kırılan 2 testin ikisinde de doğru tür (kod hatası / beklenen sonuç tutmadı) ve doğru dosya satırı |
| Eksik test analizi | ~110 sn | 8 öneriden 5'i rapora girdi, 3'ü denetimde atıldı |
| Senaryo testi | 93–339 sn | Her çalıştırmada 12 senaryo üretildi (0–2'si denetimde reddedildi); hepsinde 0 kritik bulgu |

### Denemenin ortaya çıkardıkları

| Görülen | Etkisi | Düzeltme |
|---|---|---|
| Ollama, varsayılan 4 bin token'lık pencereye sığmayan mesajın başını kesti; talimatı görmeyen model öneri listesi yerine bir özet döndürdü | Eksik test raporu sessizce "0 öneri" çıktı | `Modelfile` ile 16 bin token; istenen biçimde olmayan cevap artık raporda not olarak görünüyor |
| Model, talimattaki örnek öneriyi kelimesi kelimesine kopyaladı | Koda dayanmayan bir öneri | Örnek başka bir alandan (indirim hesabı) alındı; "örnek yalnızca biçimi gösterir" kuralı eklendi |
| Doğru eksik kimliğiyle başka bir sınıfın testini önerdi (`ResilientWeatherService` eksiği için `AccountApiControllerTest`) | Geliştiriciyi yanlış yere yönlendiren öneri | Önerilen test, eksiği olan sınıfa ait değilse atılıyor |
| `GET` isteğine gövde koyup "geçersiz tarih" denedi; aynı senaryoyu yalnızca tarihi değiştirerek 8 kez yazdı | Sunucu `GET` gövdesini okumadığı için 8 boş uyarı | Gövdeli `GET`/`DELETE` reddediliyor; talimata "benzer senaryoları birleştir" kuralı eklendi |
| Yolda uydurma bir yer tutucu kullandı (`/api/questions/{id}`) | **Ajan rapor yazamadan çöktü**; CI'da aşama nedeni görünmeden kırılırdı | Bilinmeyen yer tutucu, ilk adımda `{prev.id}` ve geçersiz karakterli yol çalıştırılmadan reddediliyor |

Her düzeltme bir testle geldi; denemede görülen cevaplar testlerde sahte LLM cevabı olarak tekrar ediliyor.

**Değişmez kurallar işini yaptı.** Küçük modelin yanlış beklentileri (ör. giriş kilidinin bir deneme erken gelmesini
beklemesi) yalnızca uyarı üretti. Uygulamada hata yokken hiçbir çalıştırma kritik bulgu bildirmedi, pipeline
durmadı. LLM'in kapanış yorumu ("uygulama kurallara uymuyor") abartılıydı; yorum kararı etkilemediği için zararsız
kaldı. "LLM önerir, kod karar verir" ilkesinin pratikteki karşılığı bu.

**Bellek.** Uygulama, veritabanı, model ve geliştirme araçları 15 GB'lık bilgisayarda birlikte çalışınca bellek doldu;
bazı yanıtlar 10 saniyeye uzadı (`SLOW_RESPONSE` uyarısı), bir çalıştırmada da uygulamaya ulaşılamadı. Ajan bunu
"test ortamı hatası" (çıkış kodu 2) olarak raporladı; yanlışlıkla "geçti" ya da "hata buldu" demedi. Yerel model
sunumda gösterilecekse önce gereksiz programlar kapatılmalı.

**Groq ile karşılaştırma.** Groq anahtarı yalnızca GitHub Secrets'ta durduğu için iki model yan yana CI'daki ilk
çalıştırmada karşılaştırılacak.

## GitHub'daki ilk çalışma (Groq)

Günler 29 Aralık'ta Pull Request'lerle `main`'e alınırken ajan ilk kez GitHub Actions'ta gerçek LLM'le (Groq) çalıştı.
Yerel denemelerde görülmeyen beş durum çıktı; hepsi düzeltildi ve testle sabitlendi:

| Görülen | Etkisi | Düzeltme |
|---|---|---|
| Varsayılan model `llama-3.3-70b-versatile` Groq'un ücretsiz katmanında 16 Ağustos 2026'da kapatılmıştı (HTTP 404) | PR'larda ajan LLM'siz, yalnızca sabit senaryolarla çalıştı; `main`'de LLM zorunlu olduğu için aşama **doğru biçimde** kırıldı | Model `openai/gpt-oss-120b` (Groq'un önerdiği yerine geçen); önce koda dokunmadan `LLM_MODEL` değişkeniyle, sonra varsayılan olarak |
| LLM'in senaryosunda önceki adım kimlik döndürmedi; `{prev.id}` doldurulamadı | Ajan bozuk adresle istek atmaya çalışıp çöktü, bütün senaryo testi kırıldı | Doldurulamayan adım gönderilmiyor, "çalıştırılamadı" uyarısıyla raporlanıyor |
| Hata analizi kırılan işin günlüğünü indiremedi: `gh` 2.100+ renk kodlu (ANSI) yanıtı açık izin olmadan yazmıyor | Analiz "kanıt yok" dedi | Betik seçenek destekleniyorsa `--allow-escape-sequences` veriyor |
| Groq, modelin geçerli JSON üretemediği cevapta HTTP 400 `json_validate_failed` döndürdü | `main`'de bir kez senaryo alınamadı, aşama kırıldı | Bu kod geçici hata sayılıp yeniden deneniyor; hata mesajına servisin kodu (metni değil) yazılıyor |
| Senaryo isteğinin hemen ardından gelen eksik test istekleri dakikalık sınıra takıldı (HTTP 429) | Eksik test analizi LLM'siz listeye düştü (tavsiye niteliğinde olduğu için pipeline etkilenmedi) | `Retry-After` beklemesi 30 yerine en çok 60 saniye |

Aynı gün E2E aşamasında da bir zamanlama sorunu görüldü: GitHub'ın makinesi "Bugün" panelini açılış animasyonu
sürerken okudu ve Selenium yarı saydam yazıyı boş döndürdü. Test tarayıcısı artık animasyonları azaltma ayarıyla
açılıyor ve yazılar ancak görünür olunca okunuyor.

**Ders:** LLM'li bir aşamanın güvenilirliği yalnızca modele değil, sağlayıcının sınırlarına ve hata biçimlerine de
bağlı. Ajanın "LLM yoksa sabit senaryolarla devam et, `main`'de ise dur" kuralı ilk gün işe yaradı: model kapandığında
AI testi sessizce atlanmadı.

## "Bilerek hata" provası

Pipeline'ın hatayı yakalayıp durduğunu göstermek için 30 Aralık'ta bilerek hatalı bir PR açıldı (birleştirilmedi):
uygulama kodunda yağmur eşiği karşılaştırması `>=` yerine `>` yapıldı; tam 5,0 mm yağmurda sulama artık ertelenmiyordu.

**Pipeline beklendiği gibi davrandı:** Unit Test'teki sınır değer testi (`rainThresholdBoundary`, 4,9 / 5,0 mm)
kırıldı ("expected: RAIN but was: NORMAL"); Integration, E2E, AI Agent Test ve Deploy çalışmadı; branch korumasındaki
zorunlu kontroller nedeniyle birleştirme kilitlendi.

**Hata analizi ise nedeni yanlış buldu.** Kırılan testi doğru gösterdi ama kök nedeni "testte hava servisi
mock'lanmamış" diye yüksek güvenle tahmin etti. Sebep: analiz yalnızca test raporlarını ve günlükleri görüyordu,
kodda neyin değiştiğini görmüyordu. Unit Test günlüğünde, hava servisinin çöküşünü deneyen başka bir testin bilerek
yazdığı "servis çöktü" satırları vardı; LLM kırılmayı onlara bağladı.

**Düzeltme:** Hata analizine bu çalıştırmadaki kod değişikliği (`D01` …) kanıt olarak eklendi ve talimata iki kural
yazıldı: önce kırılan testin değişen kodu sınayıp sınamadığına bak; başka testlerin bilerek ürettiği hata kayıtlarını
neden sayma. Farkta hangi satırın eski, hangisinin yeni hâl olduğu da açıkça söylendi.

**Yerel deneme:** Aynı hata, aynı test raporu ve günlükle yerel modelle (Ollama, `qwen2.5:7b`) beş kez denendi.
Beşinde de en olası neden doğru bulundu: yüksek güvenle, kanıt olarak kırılan test ve değişen satır (`F01`, `D01`),
tür "beklenen sonuç tutmadı". Küçük model düzeltme cümlesini ise her seferinde doğru kuramadı (bazen "`>=`'yi `>` ile
değiştirin" gibi ters yazdı); eski ve yeni satırı ayırt etme kuralı bunun üzerine eklendi.

**CI'da yeniden prova:** Düzeltme `main`'e girdikten sonra prova PR'ı aynı hatayla yeniden çalıştırıldı
([çalıştırma](https://github.com/ilgingol/yesilim/actions/runs/53275750095)). Pipeline yine Unit Test'te durdu;
hata analizi (`openai/gpt-oss-120b`) bu kez tek bir neden gösterdi ve doğruydu: 🔴 yüksek güven, tür "kod hatası",
kanıt `D01` + `F01`; "`isRainy` metodundaki karşılaştırma `>=` yerine `>` yapılmış; yağış tam eşikteyken RAIN yerine
NORMAL dönüyor". Önerilen düzeltme doğru yöndeydi (satırı `>=` hâline geri döndürmek) ve değişen dosyanın yolunu
verdi; iş kuralı gerçekten değiştiyse testi güncelleme seçeneğini de ekledi. Önceki yanlış neden (hava servisi
mock'u) artık listede yoktu.

| | İlk prova | Düzeltmeden sonra |
|---|---|---|
| En olası neden | Testte hava servisi mock'lanmamış (yanlış) | Yağmur eşiği `>=` → `>` değişmiş (doğru) |
| Kanıt | `F01`, `L01` (başka testin bilerek yazdığı günlük) | `D01` (değişen satır), `F01` (kırılan test) |
| Düzeltme önerisi | Teste mock eklemek | `WateringScheduler.java`'da `>=`'ye geri dönmek |

**Ders:** Bir kırılmanın nedenini bulmak için "ne bozuldu" kadar "ne değişti" de gerekir; bir insan geliştirici de
önce son değişikliğe bakar. Günlükteki her `ERROR` satırı hatanın nedeni değildir, hata durumlarını deneyen testler
bilerek hata kaydı üretir. Prova, tam olarak bu tür bir zayıflığı ortaya çıkarmak için yapıldı.

## Sınırlar

Ajanın neyi yapmadığını bilmek, ne yaptığını bilmek kadar önemlidir:

- **Yalnızca API'yi sınar.** Arayüzü Selenium E2E testleri sınar; ajan arayüze tıklamaz.
- **Test kodu yazmaz.** Eksik test analizi neyin eksik olduğunu söyler; testi insan yazar. Bu bilinçli bir seçim:
  duyuru bir test ajanı istiyor ve LLM'in yazdığı testin gözden geçirilmeden repoya girmesi güvenilir değil.
- **Hata analizi bir öneridir.** Kök nedeni kesin olarak bilemez; güven derecesi ve kanıtı gösterir, düzeltmeyi insan
  yapar.
- **LLM'e bağlı kalite.** Yerel 7B'lik model denemede yüzeysel ve tekrarlı senaryolar üretti, adım sınırını zaman
  zaman aştı ([yukarıda](#yerel-modelle-deneme-ollama)). Denetimler kötü öneriyi ayıklar ama yerine daha iyisini
  koyamaz; değişmez kurallar her modelde aynı çalışır.
- **Ücretsiz katman sınırları.** Groq'un dakikalık istek ve token sınırları var; ajan bu yüzden bağlamı kısa tutar ve
  sınıra takılınca dakikalık pencere sıfırlanana kadar bekleyip yeniden dener. Yine de senaryo alınamazsa aşama
  kırılır (PR'lar ve `main`); iş yeniden çalıştırılır.
