#!/usr/bin/env bash
# AI ajanının raporlarını Pull Request'e tek bir yorum olarak yazar. Aynı PR'a yeni commit gelince yeni yorum
# açılmaz, ajanın önceki yorumu güncellenir (yorum, başındaki gizli işaretle tanınır). Ajanın senaryo/eksik test
# yorumu ile hata analizi yorumu ayrı işaretler taşır; biri diğerinin üstüne yazmaz.
#
# Kullanım: pr_yorumu.sh <pr-numarası> <rapor.md> [<rapor.md> ...]
# Gerekenler: gh (GitHub CLI), GH_TOKEN (pull-requests: write), GITHUB_REPOSITORY.
# İsteğe bağlı: YORUM_ISARETI (varsayılan yesilim-ai-ajan), YORUM_COMMIT (yorumun ait olduğu commit), GITHUB_RUN_ID.
set -euo pipefail

pr="$1"; shift
marker="<!-- ${YORUM_ISARETI:-yesilim-ai-ajan} -->"
body="$(mktemp)"

{
  echo "$marker"
  for report in "$@"; do
    if [ -f "$report" ]; then
      cat "$report"
      echo
    fi
  done
  if [ -n "${GITHUB_RUN_ID:-}" ]; then
    echo "---"
    commit="${YORUM_COMMIT:+ · commit ${YORUM_COMMIT:0:7}}"
    echo "_AI ajanı${commit} · [çalıştırmanın ayrıntıları](${GITHUB_SERVER_URL:-https://github.com}/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID) · her yeni çalıştırmada güncellenir_"
  fi
} > "$body"

# GitHub yorum sınırı 65 536 karakter; ayrıntı bölümleri uzarsa kırpılır.
if [ "$(wc -c < "$body")" -gt 60000 ]; then
  head -c 60000 "$body" > "$body.kisa"
  printf '\n\n_… rapor kısaltıldı; tamamı çalıştırmanın özet sayfasında ve ai-agent-report artifact'"'"'ında._\n' >> "$body.kisa"
  mv "$body.kisa" "$body"
fi

existing="$(gh api "repos/$GITHUB_REPOSITORY/issues/$pr/comments" --paginate \
  --jq ".[] | select(.body | startswith(\"$marker\")) | .id" | head -n 1)"

if [ -n "$existing" ]; then
  gh api --method PATCH "repos/$GITHUB_REPOSITORY/issues/comments/$existing" -F "body=@$body" > /dev/null
  echo "PR #$pr: ajanın yorumu güncellendi"
else
  gh api --method POST "repos/$GITHUB_REPOSITORY/issues/$pr/comments" -F "body=@$body" > /dev/null
  echo "PR #$pr: ajanın yorumu eklendi"
fi
