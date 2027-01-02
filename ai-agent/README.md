# Yeşilim – AI test ajanı

Pipeline'ın **AI Agent Test** aşaması. Bir LLM'e uygulamanın belgesini verip uç durum test senaryoları ürettirir,
bu senaryoları çalışan uygulamada yürütür ve sonucu **sabit kurallarla** yargılar. Kritik bir sapma bulursa pipeline
durur, deploy yapılmaz. Ardından kapsam raporunu ve mevcut testleri inceleyip **eksik test durumlarını** önerir
(aşağıda "Eksik test analizi"). Pull request'lerde iki rapor PR'a yorum olarak yazılır. Pipeline'ın herhangi bir
aşaması kırılırsa ayrı bir işte **hata analizi** yapar: kırılan testleri ve günlükleri inceleyip olası nedenleri ve
düzeltmeleri önerir (aşağıda "Hata analizi").

## Nasıl çalışır

```
docs/MIMARI.md ──► LLM: senaryo üret ──► denetle ──► uygulamada çalıştır ──► değişmez kurallar ──► rapor
 (API, roller,      (prompts/            (geçersiz       (her senaryoya        (kritik → pipeline     (Markdown,
  kurallar)          senaryo-uret.md)     olan atılır)    yeni kullanıcılar)    durur)                 CI özeti)
                                                                    │
                                              beklenmeyen kodlar ──► LLM: yorumla (prompts/sonuc-analiz.md)
```

1. **Bağlam:** Ajan ayrı bir kopya tutmaz; `docs/MIMARI.md`'den API tablosunu, istek gövdelerini, rolleri, güvenlik ve iş kurallarını okur
   (en çok 12.000 karakter; aşarsa birim testi kırılır).
   Belge güncellendikçe senaryolar da güncel belgeye göre üretilir.
2. **Senaryo üretimi:** LLM'den dört kategoride senaryo istenir: `GUVENLIK`, `DOGRULAMA`, `IS_KURALI`, `SAGLAMLIK`.
3. **Denetim:** LLM'in ürettiği şey körü körüne çalıştırılmaz. Bilinmeyen rol, desteklenmeyen metot, `/api/` dışına ya
   da başka sunucuya giden yol, bilinmeyen yer tutucu, gövdeli `GET`/`DELETE` isteği, 5'ten fazla adım reddedilir ve
   raporda nedeniyle gösterilir.
4. **Çalıştırma:** Her senaryo kendi yeni iki kullanıcısıyla (her birinin bir bitkisi) başlar; bahçıvan ve yönetici
   paylaşılır. Yer tutucular (`{myPlantId}`, `{otherPlantId}`, `{prev.id}` …) çalışırken doldurulur.
5. **Yargı – değişmez kurallar:** Kararı LLM değil kod verir. LLM yanlış bir beklenti yazsa bile karar güvenilirdir.

   | Kural | Ağırlık | Anlamı |
   |---|---|---|
   | `SERVER_ERROR` | kritik | Hiçbir istek 5xx ile sonuçlanmamalı |
   | `INTERNAL_DETAILS` | kritik | Yanıtta yığın izi, sınıf adı ya da SQL hatası olmamalı |
   | `UNAUTHENTICATED_ACCESS` | kritik | Giriş yapmamış ziyaretçi korunan uçtan başarılı yanıt almamalı |
   | `ROLE_VIOLATION` | kritik | Bir rol başka rolün ucundan başarılı yanıt almamalı |
   | `FOREIGN_DATA` | kritik | Kullanıcı başkasının bitkisine erişmemeli, başkasının e-postasını görmemeli |
   | `ERROR_FORMAT` | uyarı | Hata yanıtı RFC 7807 biçiminde olmalı |
   | `UNEXPECTED_STATUS` | uyarı | Durum kodu senaryonun beklentisinden farklı |
   | `SLOW_RESPONSE` | uyarı | Yanıt 2 saniyeden uzun sürdü |

6. **Yorum:** Beklenen kodu almayan adımlar LLM'e geri verilir: "gerçek hata mı, yanlış beklenti mi?" Yorum yalnızca
   rapora yazılır, kararı değiştirmez.
7. **Sabit senaryolar:** LLM'in ürettiklerine ek olarak repodaki 16 sabit senaryo her çalıştırmada yürütülür
   (aşağıda "Sabit senaryolar").
8. **Rapor:** `target/ai-agent/rapor.md`; CI'da çalıştırmanın özet sayfasına da eklenir. Üretilen senaryolar
   `senaryolar.json` dosyasına yazılır, aynı senaryolar LLM'siz yeniden çalıştırılabilir.

## LLM talimatları

Talimatlar koda gömülü değil, ayrı dosyalardır: [`src/main/resources/prompts/`](src/main/resources/prompts).
Her biri aynı yapıdadır: **Rol · Görev · Bağlam · Kurallar · Çıktı biçimi · Kabul kriterleri**.

## LLM sağlayıcısı

OpenAI uyumlu her sohbet API'siyle çalışır; sağlayıcı yalnızca ayarla değişir.

| | `LLM_BASE_URL` | `LLM_MODEL` | `LLM_API_KEY` |
|---|---|---|---|
| Groq (varsayılan, CI) | `https://api.groq.com/openai/v1` | `openai/gpt-oss-120b` | GitHub Secrets'ta |
| Ollama (yerel) | `http://localhost:11434/v1` | `yesilim-qwen` (aşağıda) | gerekmez |

Anahtar yalnızca ortam değişkeninden okunur; hiçbir dosyaya, günlüğe ya da rapora yazılmaz.
Anahtar yoksa veya LLM'e ulaşılamazsa ajan **yalnızca sabit senaryoları** çalıştırır ve bunu raporda not olarak
yazar; bu yalnızca yerel çalıştırma içindir. CI'da `AGENT_REQUIRE_LLM=true`dur (PR'lar ve `main`): LLM'den senaryo
alınamaması aşamayı **eksik** sayar; sabit senaryolar çalışır ve raporlanır, ama pipeline durur, PR birleştirilemez
ve deploy yapılmaz. Geçici kullanım sınırında (`429`) ajan dakikalık sınır sıfırlanana kadar (30–60 sn) bekleyip
yeniden dener (en fazla 4 deneme).

LLM'in cevabı istenen biçimde değilse (ör. öneri listesi yerine yalnızca bir özet) bu sessizce "bulgu yok" sayılmaz;
raporda "LLM yanıtı beklenen biçimde değil" diye not düşülür.

### Yerel model (Ollama)

Anahtar ve internet gerektirmez; veri bilgisayardan çıkmaz. Kurulum bir kez yapılır:

```powershell
ollama pull qwen2.5:7b
ollama create yesilim-qwen -f ollama/Modelfile
```

[`ollama/Modelfile`](ollama/Modelfile) aynı modeli 16 bin token'lık bağlam penceresiyle açar. Ollama'nın varsayılanı
4 bin token'dır ve sığmayan mesajın **baş tarafını keser**; kesilen kısım talimatın kendisi olduğu için model ne
istendiğini bilmeden cevap verir. Ajanın en uzun mesajı (eksik test analizi) yaklaşık 5 bin token.

```powershell
$env:LLM_BASE_URL='http://localhost:11434/v1'; $env:LLM_MODEL='yesilim-qwen'
mvn -q compile exec:java -Dexec.args="eksik-test"
```

Ölçülen süreler (Qwen 2.5 7B, 8 GB ekran kartı): hata analizi ~30 sn, eksik test analizi ~2 dk, senaryo testi 1,5–6 dk.
Ayrıntılı sonuçlar: [docs/AI_AJAN.md](../docs/AI_AJAN.md#yerel-modelle-deneme-ollama).

## Sabit senaryolar

[`senaryolar/sabit-senaryolar.json`](senaryolar/sabit-senaryolar.json): her çalıştırmada aynı olan 16 senaryo
(54 adım), kimlikleri `R` ile başlar. LLM her seferinde farklı senaryolar üretir; sabit set ise en önemli kuralların
**her seferinde mutlaka** sınanmasını garanti eder ve ajanın daha önce bulduğu hataların geri gelmesini yakalar.
Biçimi LLM çıktısıyla aynıdır. Hepsi gerçek uygulamaya karşı çalıştırılarak doğrulandı; ajanın kendi testlerinden
biri dosyadaki her senaryonun geçerli olduğunu denetler.

| Neyi garanti eder | Değişmez kural | Senaryo |
|---|---|---|
| Kullanıcı başkasının bitkisini okuyamaz, sulayamaz, silemez; notuna, sağlığına, fotoğrafına dokunamaz | `FOREIGN_DATA` | R01, R07, R11 |
| Kullanıcı başkasının sorusunu geri çekemez, önerisini uygulayamaz | `FOREIGN_DATA` | R10 |
| Bahçıvan soruyu ve soranın adını görür, e-postasını görmez | `FOREIGN_DATA` | R09 |
| Giriş yapmamış ziyaretçi korunan hiçbir uçtan veri alamaz | `UNAUTHENTICATED_ACCESS` | R02 |
| Her rol yalnızca kendi uçlarını kullanır (kullanıcı, bahçıvan, yönetici) | `ROLE_VIOLATION` | R03, R12 |
| Kullanıcı kendine yönetici rolü veremez | `ROLE_VIOLATION` | R08 |
| Kötü girdi (yanlış tür, geçersiz parametre, SQL enjeksiyonu denemesi) 500 değil 400 alır | `SERVER_ERROR`, `INTERNAL_DETAILS` | R06, R15 |
| Hatalar Türkçe RFC 7807 biçiminde döner; 401 ve 403 dahil (ajanın ilk bulgusu) | `ERROR_FORMAT` | R02, R03 ve tüm hatalı adımlar |
| Sınır değerler: sulama 1–60, gübreleme 7–180 gün, ad en fazla 100 karakter | beklenen durum kodu | R04, R16 |
| İş kuralları: bitki başına tek açık soru; öneri bir kez uygulanır | beklenen durum kodu | R05, R09 |
| Hesap: yanlış mevcut şifre, eskisiyle aynı yeni şifre, boş ad reddedilir | beklenen durum kodu | R13 |
| Giriş yanıtı hesabın var olup olmadığını sızdırmaz; aynı e-postayla ikinci kayıt reddedilir | beklenen durum kodu | R14 |

## Eksik test analizi

Duyurudaki "mevcut testleri inceleyip eksik test durumlarını belirlemek" görevi. `eksik-test` komutu:

1. **Kapsam raporunu okur** (JaCoCo XML, unit + entegrasyon birleşik): testlerin hiç çalıştırmadığı satırları ve hiç
   denemediği dalları metot metot çıkarır. Lambda'lar içinde bulundukları metoda sayılır; veri taşıyan paketler
   (`dto`, `config`, `repository`), tek satırlık get/set ve uygulamanın `main` metodu dışarıda bırakılır. Denenmemiş
   bir dal, çalışmayan bir satırdan iki kat ağır sayılır; en önemli 8 metot seçilir (`G01` …).
2. **Mevcut testlerin adlarını okur** (Surefire ve Failsafe JUnit raporları) ve her metot için ilgili test sınıflarını
   bulur (`CalendarService` → `CalendarServiceTest`, `CalendarApiIT`).
3. **LLM'e verir:** her metodun kodu (`✗` hiç çalışmayan satır, `◐` denenmemiş dalı olan satır), ilgili testlerin
   adları ve belgedeki iş kuralları. Talimat: [`eksik-test.md`](src/main/resources/prompts/eksik-test.md).
4. **Önerileri denetler:** verilen bir eksiğe (`G01` …) dayanmayan, boş, başka bir sınıfın testini öneren ya da sınırı
   aşan öneriler atılır ve sayısı raporlanır. Rapordaki her önerinin arkasında kapsam raporunda gerçekten testsiz bir kod vardır.
5. **Raporlar:** öncelik (🔴 yüksek, 🟠 orta, ⚪ düşük), nerede, eksik durum, neden önemli, önerilen test adı ve
   test tasarım tekniği. `target/ai-agent/eksik-testler.md`; CI'da özet sayfası ve PR yorumu.

Analiz tavsiye niteliğindedir, pipeline'ı durdurmaz. LLM'e ulaşılamazsa kapsam raporundaki eksikler yine listelenir.
Yalnızca kapsam raporu yoksa (pipeline yanlış kurulmuştur) çıkış kodu `2` olur.

```powershell
cd ..\backend; mvn verify; cd ..\ai-agent      # önce kapsam ve test raporları
mvn -q compile exec:java -Dexec.args="eksik-test"
```

## Hata analizi

Duyurudaki "hata durumunda logları inceleyip olası nedenleri değerlendirmek" görevi. Pipeline'da bir aşama
kırılınca **Hata Analizi (AI)** işi çalışır ve `hata-analizi` komutunu verir:

1. **Kanıtı toplar:** kırılan aşamaların JUnit raporlarından (backend unit ve entegrasyon, Vitest, Selenium, ajanın
   kendi testleri) kırılan testlerin adı, türü (doğrulama tutmadı / beklenmeyen istisna), mesajı ve yığın izinin
   projeye ait satırları; uygulama ve iş günlüklerinden hata satırları çevreleriyle ve dosyanın sonu. Derleme ya da
   kalite kapısı gibi test raporu bırakmayan kırılmaların kanıtı iş günlüğüdür
   ([`hata_kanitlari.sh`](../.github/scripts/hata_kanitlari.sh) GitHub'dan indirir). Bir de bu çalıştırmadaki kod
   değişikliği (`git diff`, `AGENT_CHANGES` ile verilen dosya): testler bu değişiklikten önce geçiyordu, bu yüzden
   kırılmanın en güçlü ipucu çoğu zaman odur. Uygulama kodu önce gelir; belgeler ve görseller atlanır.
2. **Gizli değerleri maskeler:** LLM'e ve rapora gitmeden önce ortamdaki gerçek gizli değerler (`LLM_API_KEY`,
   `DB_PASSWORD`, `JWT_SECRET` …) ve bilinen biçimler (şifre/anahtar atamaları, Bearer belirteci, JWT, sağlayıcı
   anahtarları, adresteki şifre) `***` olur; kaç değerin maskelendiği raporda yazar.
3. **Kural tabanlı ilk bakış:** bilinen hata imzalarından olası tür (derleme, test ortamı, veritabanı, zaman aşımı,
   arayüz değişikliği, kalite kapısı, kod hatası, beklenen sonuç tutmadı). LLM olmadan da raporda görünür.
4. **LLM'e sorar:** kırılan aşamalar, kod değişikliği (`D01` …), testler (`F01` …) ve günlük parçaları (`L01` …) verilir; talimat:
   [`hata-analizi.md`](src/main/resources/prompts/hata-analizi.md). İstenen: kök neden, türü (kod mu, test mi,
   ortam mı), güven derecesi, somut düzeltme ve bakılacak yer.
5. **Önerileri denetler:** verilen bir kanıta dayanmayan neden atılır, uydurulmuş kanıt kimlikleri silinir; hiçbir
   nedenin açıklamadığı kırılan testler ayrıca listelenir.

Çıktı `target/ai-agent/hata-analizi.md`; CI'da özet sayfası, `failure-analysis-report` artifact'ı ve PR yorumu
(ajanın diğer yorumundan ayrı). Pipeline zaten kırılmış olduğu için analiz her zaman `0` ile biter; deploy yine
yapılmaz.

Yerelde, bir test kırıldıktan sonra (varsayılan kanıt: backend, E2E ve arayüz test raporları ile `backend/app.log`):

```powershell
mvn -q compile exec:java -Dexec.args="hata-analizi"
```

## Çalıştırma

Uygulama açık olmalı (bkz. [e2e-tests/README.md](../e2e-tests/README.md), aynı geçici ortam kullanılır). Ajan,
E2E testlerinden ayrı bir yönetici hesabı kullanır; iki test aynı veritabanında sırayla çalışabilsin diye uygulama
iki adresle başlatılır: `YESILIM_ADMIN_EMAILS=e2e-yonetici@ornek.com,ai-yonetici@ornek.com`.

```powershell
$env:APP_BASE_URL='http://localhost:8090'; mvn -q compile exec:java -Dexec.args="senaryo"
```

Daha önce üretilmiş senaryoları LLM'siz yeniden çalıştırmak (ör. CI'da bulunan bir hatayı yerelde tekrarlamak):

```powershell
mvn -q compile exec:java -Dexec.args="senaryo --senaryolar target/ai-agent/senaryolar.json"
```

| Ortam değişkeni | Varsayılan | Anlamı |
|---|---|---|
| `APP_BASE_URL` | `http://localhost:8080` | Sınanan uygulama |
| `AGENT_ADMIN_EMAIL` | `ai-yonetici@ornek.com` | Ajanın yönetici hesabı; uygulamanın `YESILIM_ADMIN_EMAILS` ayarında olmalı |
| `AGENT_MAX_SCENARIOS` | `12` | LLM'den istenecek en fazla senaryo |
| `AGENT_DOCS` | `../docs/MIMARI.md` | Bağlam olarak okunan belge |
| `AGENT_OUTPUT_DIR` | `target/ai-agent` | Rapor klasörü |
| `AGENT_FIXED_SCENARIOS` | `senaryolar/sabit-senaryolar.json` | Sabit senaryo dosyası; boş bırakılırsa sabit senaryo çalışmaz |
| `AGENT_REQUIRE_LLM` | `false` | `true` ise LLM'den senaryo alınamaması aşamayı durdurur (CI'da her zaman `true`) |
| `AGENT_COVERAGE` | `../backend/target/site/jacoco-merged/jacoco.xml` | Eksik test analizi: kapsam raporu |
| `AGENT_TEST_REPORTS` | `../backend/target/surefire-reports,../backend/target/failsafe-reports` | Eksik test analizi: JUnit rapor klasörleri |
| `AGENT_SOURCES` | `../backend/src/main/java` | Eksik test analizi: kaynak kökü |
| `AGENT_MAX_GAPS` | `8` | Eksik test analizi: LLM'e verilecek en fazla metot |
| `AGENT_EVIDENCE` | backend/E2E/arayüz test raporları, `../backend/app.log` | Hata analizi: taranacak dosya ve klasörler (virgülle) |
| `AGENT_FAILED_STAGES` | boş | Hata analizi: kırılan aşamaların adları (CI verir) |

Çıkış kodu: `0` geçti ya da atlandı, `1` kritik bulgu, `2` test ortamı hatası, `3` LLM zorunluyken senaryo alınamadı.

## Ajanın kendi testleri

```powershell
mvn test
```

252 test; LLM servisi ve uygulama yerine WireMock sahte sunucuları kullanılır, testler ağa çıkmaz. Checkstyle ve
%80 kapsam kapısı backend ile aynıdır.
