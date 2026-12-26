package com.yesilim.agent.gap;

import java.util.List;

/**
 * Eksik test analizinin sonucu. Tavsiye niteliğindedir; pipeline'ın kararını değiştirmez.
 *
 * @param coverage  kapsam raporunun özeti
 * @param gaps      incelenen eksikler (en önemli olanlar, G01 …)
 * @param testCount okunan mevcut test sayısı
 * @param findings  LLM'in denetlenmiş önerileri
 * @param summary   LLM'in genel yorumu
 * @param rejected  kanıta dayanmadığı ya da sınırı aştığı için atılan öneri sayısı
 * @param source    önerileri kim üretti (LLM sağlayıcısı ve modeli ya da "LLM yok")
 * @param note      kullanıcıya not (ör. LLM'e ulaşılamadı); yoksa boş
 */
public record GapReport(
        CoverageReport coverage,
        List<CoverageGap> gaps,
        int testCount,
        List<GapFinding> findings,
        String summary,
        int rejected,
        String source,
        String note) {

    public GapReport {
        gaps = List.copyOf(gaps);
        findings = List.copyOf(findings);
    }

    public String headline() {
        if (gaps.isEmpty()) {
            return "✅ Testsiz kalan iş mantığı yok";
        }
        if (findings.isEmpty()) {
            return "ℹ️ " + gaps.size() + " testsiz metot listelendi (LLM önerisi yok)";
        }
        return "ℹ️ " + findings.size() + " eksik test durumu önerildi";
    }
}
