#!/usr/bin/env bash
# Deploy sonrası sağlık kontrolü: yeni sürüm gerçekten yayında ve çalışıyor mu?
#
# 1. Bekler: /actuator/info'daki commit beklenen commit olana ve /actuator/health "UP" diyene kadar. Barındırma
#    servisi yeni sürüm sağlıklı olana kadar eskisini sunmaya devam eder; yalnızca "UP" görmek eski sürümün
#    ayakta olduğunu da gösterebileceği için commit de karşılaştırılır.
# 2. Duman testi: arayüz açılıyor mu, API korumalı mı (giriş yapmadan 401 ve Türkçe hata gövdesi)?
#
# Kullanım: saglik_kontrolu.sh <adres> <beklenen-commit> [bekleme-süresi-sn]
# İsteğe bağlı: SAGLIK_ARALIK (deneme aralığı, sn; varsayılan 15), GITHUB_STEP_SUMMARY.
set -uo pipefail

url="${1%/}"
expected="$2"
timeout="${3:-600}"
interval="${SAGLIK_ARALIK:-15}"
started=$(date +%s)
summary="${GITHUB_STEP_SUMMARY:-/dev/null}"

field() { grep -o "\"$1\":\"[^\"]*\"" | head -1 | cut -d'"' -f4; }

attempt=0
while :; do
  attempt=$((attempt + 1))
  commit=$(curl -fsS --max-time 10 "$url/actuator/info" 2>/dev/null | field commit)
  health=$(curl -fsS --max-time 10 "$url/actuator/health" 2>/dev/null | field status)
  elapsed=$(( $(date +%s) - started ))
  echo "Deneme $attempt (${elapsed} sn): sürüm ${commit:-yanıt yok}, sağlık ${health:-yanıt yok}"
  if [ "$commit" = "$expected" ] && [ "$health" = "UP" ]; then
    break
  fi
  if [ "$elapsed" -ge "$timeout" ]; then
    echo "::error::Yeni sürüm $timeout saniyede yayına çıkmadı (yayındaki: ${commit:-yanıt yok}, sağlık: ${health:-yanıt yok})"
    {
      echo "### 🚀 Deploy"
      echo
      echo "❌ Yeni sürüm (${expected:0:7}) $timeout saniyede sağlıklı olarak yayına çıkmadı."
      echo "Yayındaki sürüm: \`${commit:-yanıt yok}\` · sağlık: \`${health:-yanıt yok}\`"
    } >> "$summary"
    exit 1
  fi
  sleep "$interval"
done

failures=0
check() {
  local name="$1" result="$2"
  if [ "$result" = "ok" ]; then
    echo "| $name | ✅ |" >> "$rows"
  else
    echo "| $name | ❌ $result |" >> "$rows"
    echo "::error::Duman testi: $name ($result)"
    failures=$((failures + 1))
  fi
}
rows="$(mktemp)"

page=$(curl -sS --max-time 15 -w '\n%{http_code}' "$url/")
code="${page##*$'\n'}"
if [ "$code" = "200" ] && grep -q 'id="root"' <<< "$page"; then check "Arayüz açılıyor (GET /)" ok
else check "Arayüz açılıyor (GET /)" "HTTP $code"; fi

api=$(curl -sS --max-time 15 -w '\n%{http_code}' "$url/api/plants")
code="${api##*$'\n'}"
if [ "$code" = "401" ] && grep -q '"title"' <<< "$api"; then check "API korumalı (GET /api/plants → 401, RFC 7807)" ok
else check "API korumalı (GET /api/plants → 401, RFC 7807)" "HTTP $code"; fi

hidden=$(curl -sS --max-time 15 -o /dev/null -w '%{http_code}' "$url/actuator/env")
if [ "$hidden" = "404" ]; then check "İç bilgi kapalı (GET /actuator/env → 404)" ok
else check "İç bilgi kapalı (GET /actuator/env → 404)" "HTTP $hidden"; fi

elapsed=$(( $(date +%s) - started ))
{
  echo "### 🚀 Deploy"
  echo
  echo "| Adres | Sürüm | Sağlık | Yayına çıkma süresi |"
  echo "|---|---|---|---|"
  echo "| $url | \`${expected:0:7}\` | UP | ${elapsed} sn |"
  echo
  echo "| Duman testi | Sonuç |"
  echo "|---|---|"
  cat "$rows"
} >> "$summary"
cat "$rows"
rm -f "$rows"

if [ "$failures" -gt 0 ]; then
  echo "Yeni sürüm yayında ama $failures duman testi başarısız."
  exit 1
fi
echo "Yeni sürüm (${expected:0:7}) yayında ve sağlıklı."
