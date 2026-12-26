package com.yesilim.agent.report;

/** Ajanın vardığı sonuç ve pipeline'a döndürdüğü çıkış kodu. */
public enum Verdict {
    /** Senaryolar çalıştı, kritik bulgu yok. */
    PASSED(0, "✅ Kritik bulgu yok"),
    /** En az bir değişmez kural ihlal edildi; pipeline durur. */
    FAILED(1, "❌ Kritik bulgu var, pipeline durduruldu"),
    /** LLM'e ulaşılamadı ya da kullanılabilir senaryo üretilmedi; uygulama sınanmadı. */
    SKIPPED(0, "⏭️ Atlandı"),
    /** Uygulamaya ulaşılamadı ya da test ortamı kurulamadı. */
    ERROR(2, "⚠️ Test ortamı hatası"),
    /**
     * LLM'den senaryo alınamadı ve bu çalıştırmada LLM zorunlu ({@code AGENT_REQUIRE_LLM}, CI'da {@code main}).
     * Sabit senaryolar yine çalışır ve raporlanır, ama aşama eksik kaldığı için pipeline durur ve deploy yapılmaz.
     */
    INCOMPLETE(3, "⛔ Eksik: LLM'den senaryo alınamadı, pipeline durduruldu");

    private final int exitCode;
    private final String label;

    Verdict(int exitCode, String label) {
        this.exitCode = exitCode;
        this.label = label;
    }

    public int exitCode() {
        return exitCode;
    }

    public String label() {
        return label;
    }
}
