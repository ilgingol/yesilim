package com.yesilim.agent.failure;

import java.util.List;

/**
 * Hata analizinin sonucu.
 *
 * @param evidence     toplanan (maskelenmiş) kanıt
 * @param failedStages kırılan aşamalar (CI verir)
 * @param causes       denetlenmiş neden önerileri
 * @param summary      LLM'in genel yorumu
 * @param rejected     atılan öneri sayısı
 * @param unexplained  hiçbir nedenin açıklamadığı kırılan testler
 * @param source       yorumun kaynağı ("api.groq.com · model" ya da "LLM yok")
 * @param note         LLM kullanılamadıysa açıklama
 */
public record FailureReport(FailureEvidence evidence, List<String> failedStages, List<FailureCause> causes,
                            String summary, int rejected, List<String> unexplained, String source, String note) {

    public FailureReport {
        failedStages = List.copyOf(failedStages);
        causes = List.copyOf(causes);
        unexplained = List.copyOf(unexplained);
    }

    public String headline() {
        if (evidence.isEmpty()) {
            return "ℹ️ Kırılan test ya da hata satırı bulunamadı";
        }
        String what = evidence.totalFailed() > 0 ? evidence.totalFailed() + " kırılan test"
                : "Kırılan test yok, " + evidence.logs().size() + " günlükte hata satırı";
        return causes.isEmpty() ? "🩺 " + what + " (LLM yorumu yok)" : "🩺 " + what + " · " + causes.size() + " olası neden";
    }
}
