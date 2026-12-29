#!/usr/bin/env bash
# Bu çalıştırmada kırılan işlerin adlarını ve günlüklerini toplar (hata analizinin kanıtı). Derleme ya da kalite
# kapısı gibi test raporu üretmeyen kırılmaların tek kanıtı iş günlüğüdür. GitHub, gizli değerleri günlüklerde
# zaten *** ile gizler; ajan da LLM'e göndermeden önce ayrıca maskeler.
#
# Kullanım: hata_kanitlari.sh <klasör>
# Gerekenler: gh (GitHub CLI), GH_TOKEN (actions: read), GITHUB_REPOSITORY, GITHUB_RUN_ID, GITHUB_RUN_ATTEMPT.
# GITHUB_ENV tanımlıysa kırılan işlerin adları sonraki adımlara AGENT_FAILED_STAGES olarak aktarılır.
set -euo pipefail

dir="$1"
mkdir -p "$dir"

jobs="$(gh api "repos/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID/attempts/${GITHUB_RUN_ATTEMPT:-1}/jobs" \
  --paginate --jq '.jobs[] | select(.conclusion == "failure") | [.id, .name] | @tsv')"

# Günlükler renk kodu (ANSI kaçış dizisi) içerir; gh 2.100 ve sonrası bunları ancak açıkça izin verilince yazar.
esc=()
if gh api --help 2>/dev/null | grep -q -- '--allow-escape-sequences'; then
  esc=(--allow-escape-sequences)
fi

names=()
while IFS=$'\t' read -r id name; do
  [ -n "${id:-}" ] || continue
  names+=("$name")
  file="$dir/$(printf '%s' "$name" | tr '/\\:*?"<>|' '_________').log"
  if ! gh api "${esc[@]}" "repos/$GITHUB_REPOSITORY/actions/jobs/$id/logs" > "$file"; then
    echo "$name: günlük alınamadı"
    rm -f "$file"
  fi
done <<< "$jobs"

stages="$(IFS=,; echo "${names[*]:-}")"
echo "Kırılan işler: ${stages:-yok}"
if [ -n "${GITHUB_ENV:-}" ]; then
  echo "AGENT_FAILED_STAGES=$stages" >> "$GITHUB_ENV"
fi
