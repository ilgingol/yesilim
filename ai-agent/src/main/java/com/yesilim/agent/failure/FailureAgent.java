package com.yesilim.agent.failure;

import com.yesilim.agent.config.AgentConfig;
import com.yesilim.agent.llm.LlmClient;
import com.yesilim.agent.llm.LlmException;

import java.util.List;

/**
 * Hata analizi: pipeline kırıldığında kanıtı (kırılan testler, günlüklerin hata satırları, bu çalıştırmadaki kod
 * değişikliği) toplar, gizli değerleri maskeler, LLM'e olası nedenleri ve düzeltmeleri sorar, denetlenmiş önerileri
 * raporlar. LLM'e ulaşılamazsa kanıt ve kural tabanlı ilk bakış yine raporlanır.
 */
public class FailureAgent {

    private final AgentConfig config;
    private final FailureConfig failureConfig;
    private final LlmClient llm;
    private final SecretMasker masker;

    public FailureAgent(AgentConfig config, FailureConfig failureConfig, LlmClient llm, SecretMasker masker) {
        this.config = config;
        this.failureConfig = failureConfig;
        this.llm = llm;
        this.masker = masker;
    }

    public FailureReport run() {
        FailureEvidence evidence = FailureEvidence.collect(failureConfig.evidence(), failureConfig.changes(), masker);
        List<String> stages = failureConfig.failedStages();
        if (evidence.isEmpty()) {
            return new FailureReport(evidence, stages, List.of(), "", 0, List.of(), "kanıt yok",
                    "Test raporlarında kırılan test, günlüklerde hata satırı bulunamadı; ayrıntı için kırılan aşamanın "
                            + "günlüğüne bakın.");
        }
        if (!config.llmAvailable()) {
            return new FailureReport(evidence, stages, List.of(), "", 0, List.of(), "LLM yok",
                    "LLM_API_KEY tanımlı değil; yalnızca kanıt ve kural tabanlı ilk bakış listelendi.");
        }
        String source = config.llmBaseUrl().replaceFirst("^https?://", "").replaceFirst("[/:].*$", "")
                + " · " + config.llmModel();
        try {
            FailureAnalyst.Result result = new FailureAnalyst(llm).analyze(evidence, stages);
            return new FailureReport(evidence, stages, result.causes(), result.summary(), result.rejected(),
                    result.unexplained(), source, "");
        } catch (LlmException e) {
            return new FailureReport(evidence, stages, List.of(), "", 0, List.of(), "LLM yok",
                    "LLM'den yorum alınamadı (" + e.getMessage() + "); yalnızca kanıt ve kural tabanlı ilk bakış listelendi.");
        }
    }
}
