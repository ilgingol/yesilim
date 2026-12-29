# Yeşilim – AI test ajanı

Pipeline'ın **AI Agent Test** aşaması. Bir LLM'e uygulamanın belgesini verip uç durum test senaryoları ürettirir,
bu senaryoları çalışan uygulamada yürütür ve sonucu **sabit kurallarla** yargılar. Kritik bir sapma bulursa pipeline
durur, deploy yapılmaz.

## Nasıl çalışır

```
docs/MIMARI.md ──► LLM: senaryo üret ──► denetle ──► uygulamada çalıştır ──► değişmez kurallar ──► rapor
 (API, roller,      (prompts/            (geçersiz       (her senaryoya        (kritik → pipeline     (Markdown,
  kurallar)          senaryo-uret.md)     olan atılır)    yeni kullanıcılar)    durur)                 CI özeti)
                                                                    │
                                              beklenmeyen kodlar ──► LLM: yorumla (prompts/sonuc-analiz.md)
```

1. **Bağlam:** Ajan ayrı bir kopya tutmaz; `docs/MIMARI.md`'den API tablosunu, rolleri, güvenlik ve iş kurallarını okur.
   Belge güncellendikçe senaryolar da güncel belgeye göre üretilir.
2. **Senaryo üretimi:** LLM'den dört kategoride senaryo istenir: `GUVENLIK`, `DOGRULAMA`, `IS_KURALI`, `SAGLAMLIK`.
3. **Denetim:** LLM'in ürettiği şey körü körüne çalıştırılmaz. Bilinmeyen rol, desteklenmeyen metot, `/api/` dışına ya
   da başka sunucuya giden yol, 5'ten fazla adım reddedilir ve raporda nedeniyle gösterilir.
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
7. **Rapor:** `target/ai-agent/rapor.md`; CI'da çalıştırmanın özet sayfasına da eklenir. Üretilen senaryolar
   `senaryolar.json` dosyasına yazılır, aynı senaryolar LLM'siz yeniden çalıştırılabilir.

## LLM talimatları

Talimatlar koda gömülü değil, ayrı dosyalardır: [`src/main/resources/prompts/`](src/main/resources/prompts).
Her biri aynı yapıdadır: **Rol · Görev · Bağlam · Kurallar · Çıktı biçimi · Kabul kriterleri**.

## LLM sağlayıcısı

OpenAI uyumlu her sohbet API'siyle çalışır; sağlayıcı yalnızca ayarla değişir.

| | `LLM_BASE_URL` | `LLM_MODEL` | `LLM_API_KEY` |
|---|---|---|---|
| Groq (varsayılan, CI) | `https://api.groq.com/openai/v1` | `llama-3.3-70b-versatile` | GitHub Secrets'ta |
| Ollama (yerel) | `http://localhost:11434/v1` | ör. `qwen2.5:7b` | gerekmez |

Anahtar yalnızca ortam değişkeninden okunur; hiçbir dosyaya, günlüğe ya da rapora yazılmaz.
Anahtar yoksa veya LLM'e ulaşılamazsa aşama **atlandı** olarak raporlanır ve pipeline'ı durdurmaz (ör. anahtarın
paylaşılmadığı dış katkı PR'ları).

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

Çıkış kodu: `0` geçti ya da atlandı, `1` kritik bulgu, `2` test ortamı hatası.

## Ajanın kendi testleri

```powershell
mvn test
```

95 test; LLM servisi ve uygulama yerine WireMock sahte sunucuları kullanılır, testler ağa çıkmaz. Checkstyle ve
%80 kapsam kapısı backend ile aynıdır.
