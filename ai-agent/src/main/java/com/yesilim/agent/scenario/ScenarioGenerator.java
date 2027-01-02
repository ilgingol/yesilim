package com.yesilim.agent.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import com.yesilim.agent.llm.LlmClient;
import com.yesilim.agent.llm.LlmException;
import com.yesilim.agent.prompt.PromptLibrary;

import java.time.LocalDate;
import java.util.Map;

/**
 * Uygulamanın belgesini LLM'e verip uç durum senaryoları ürettirir.
 *
 * <p>LLM talimattaki "en az {@value #MIN_SCENARIOS} senaryo" kuralına her zaman uymaz (CI'da bir kez yalnızca iki senaryo
 * döndü). Çalıştırılabilir senaryo sayısı bunun altında kalırsa istek bir kez, eksik sayısı söylenerek yinelenir ve iki
 * yanıttan daha çok çalıştırılabilir senaryo içeren kullanılır. İkinci istek başarısız olursa (ör. dakikalık kullanım
 * sınırı) ilk yanıtla devam edilir; ilk yanıt hiç senaryo içermiyorsa hata yukarı iletilir.
 */
public class ScenarioGenerator {

    /** Talimatta istenen en az senaryo sayısı. */
    public static final int MIN_SCENARIOS = 6;

    private final LlmClient llm;

    public ScenarioGenerator(LlmClient llm) {
        this.llm = llm;
    }

    /** LLM'in ham yanıtı; hem ayrıştırılır hem de yeniden çalıştırmak için dosyaya yazılır. */
    public JsonNode generate(String documentation, int maxScenarios, LocalDate today) {
        String system = PromptLibrary.load("senaryo-uret", Map.of(
                "maxScenarios", String.valueOf(maxScenarios),
                "today", today.toString()));
        String user = "# Uygulamanın belgesi\n\n" + documentation;
        JsonNode first = llm.completeJson(system, user);
        int usable = usable(first, maxScenarios);
        if (usable >= MIN_SCENARIOS) {
            return first;
        }
        JsonNode second;
        try {
            second = llm.completeJson(system, user + "\n\n# Ek istek\n\nÖnceki yanıtında yalnızca " + usable
                    + " çalıştırılabilir senaryo vardı. Kurallara uyarak en az " + MIN_SCENARIOS + ", en fazla "
                    + maxScenarios + " senaryo üret.");
        } catch (LlmException e) {
            if (usable == 0) {
                throw e;
            }
            return first;
        }
        return usable(second, maxScenarios) > usable ? second : first;
    }

    private static int usable(JsonNode reply, int maxScenarios) {
        return ScenarioParser.parse(reply, maxScenarios).accepted().size();
    }
}
