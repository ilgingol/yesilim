package com.yesilim.agent.failure;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.yesilim.agent.config.AgentConfig;
import com.yesilim.agent.llm.LlmClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

class FailureAnalystTest {

    @RegisterExtension
    static final WireMockExtension LLM = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    @TempDir
    Path dir;

    private FailureAnalyst.Result analyze(String llmAnswer) {
        LLM.stubFor(post("/v1/chat/completions").willReturn(okJson(FailureFixtures.completion(llmAnswer))));
        AgentConfig config = AgentConfig.from(Map.of("LLM_BASE_URL", LLM.baseUrl() + "/v1", "LLM_API_KEY", "test"));
        return new FailureAnalyst(new LlmClient(config, Duration.ZERO))
                .analyze(FailureFixtures.collect(dir), List.of("Unit Test", "Integration Test"));
    }

    @Test
    void keepsCausesGroundedInTheEvidenceMostConfidentFirst() {
        FailureAnalyst.Result result = analyze("""
                {"causes":[
                  {"refs":["F03"],"category":"DOGRULAMA","confidence":"ORTA","title":"Takvim geçmiş günleri sayıyor",
                   "explanation":"F03 üç gün bekliyor, iki geliyor","fix":"planned() içindeki sınırı kontrol edin",
                   "where":"CalendarService.planned"},
                  {"refs":["F02","L01"],"category":"VERITABANI","confidence":"YUKSEK","title":"plant tablosu yok",
                   "explanation":"Migration uygulanmamış","fix":"Flyway migration'larını kontrol edin","where":"db/migration"}],
                 "summary":"Kök neden veritabanı."}""");

        assertThat(result.causes()).extracting(FailureCause::title)
                .containsExactly("plant tablosu yok", "Takvim geçmiş günleri sayıyor");
        assertThat(result.causes().get(0)).isEqualTo(new FailureCause(List.of("F02", "L01"), "VERITABANI", "YUKSEK",
                "plant tablosu yok", "Migration uygulanmamış", "Flyway migration'larını kontrol edin", "db/migration"));
        assertThat(result.summary()).isEqualTo("Kök neden veritabanı.");
        assertThat(result.rejected()).isZero();
        assertThat(result.unexplained()).as("hiçbir nedenin açıklamadığı test").containsExactly("F01");
    }

    @Test
    void dropsCausesThatCiteNoGivenEvidenceAndInventedReferences() {
        FailureAnalyst.Result result = analyze("""
                {"causes":[
                  {"refs":["F99"],"title":"Uydurma kanıt"},
                  {"title":"Kanıtsız neden"},
                  {"refs":["F01"],"title":"","explanation":""},
                  {"refs":["F01","L09","X"],"category":"UYDURMA","confidence":"KESIN","title":"Sekme kaldırıldı"}]}""");

        assertThat(result.causes()).singleElement().satisfies(cause -> {
            assertThat(cause.refs()).as("bilinmeyen atıflar silinir").containsExactly("F01");
            assertThat(cause.category()).isEqualTo(FailureHints.UNKNOWN);
            assertThat(cause.confidence()).isEqualTo("DUSUK");
        });
        assertThat(result.rejected()).isEqualTo(3);
        assertThat(result.summary()).isEmpty();
    }

    @Test
    void acceptsAtMostFiveCauses() {
        String cause = "{\"refs\":[\"F01\"],\"title\":\"neden\"}";
        FailureAnalyst.Result result = analyze("{\"causes\":[" + String.join(",", java.util.Collections.nCopies(7, cause))
                + "]}");

        assertThat(result.causes()).hasSize(FailureAnalyst.MAX_CAUSES);
        assertThat(result.rejected()).isEqualTo(2);
    }

    @Test
    void sendsMaskedEvidenceWithStagesAndRuleBasedHints() {
        analyze("{\"causes\":[]}");

        LLM.verify(postRequestedFor(urlEqualTo("/v1/chat/completions"))
                .withRequestBody(containing("Kırılan aşamalar: Unit Test, Integration Test"))
                .withRequestBody(containing("## F02 · PlantApiIT.createsPlant (Integration Test, beklenmeyen istisna, "
                        + "kural tabanlı ilk bakış: VERITABANI)"))
                .withRequestBody(containing("## L01 · app.log (E2E Test (Selenium), 2 hata satırı)"))
                .withRequestBody(containing("En fazla 5 neden")));
        assertThat(LLM.getAllServeEvents().get(0).getRequest().getBodyAsString())
                .doesNotContain(FailureFixtures.DB_PASSWORD, FailureFixtures.TOKEN);
    }

    @Test
    void theCodeChangeIsSentAsEvidenceAndCausesMayCiteIt() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(okJson(FailureFixtures.completion("""
                {"causes":[{"refs":["F01","D01","D09"],"category":"KOD_HATASI","confidence":"YUKSEK",
                  "title":"Yağmur eşiği >= yerine > oldu","explanation":"D01 tam eşikteki yağmuru dışarıda bırakıyor"}],
                 "summary":"Değişiklik eşiği kaydırdı."}"""))));
        AgentConfig config = AgentConfig.from(Map.of("LLM_BASE_URL", LLM.baseUrl() + "/v1", "LLM_API_KEY", "test"));

        FailureAnalyst.Result result = new FailureAnalyst(new LlmClient(config, Duration.ZERO))
                .analyze(FailureFixtures.collectWithChanges(dir), List.of("Unit Test"));

        assertThat(result.causes()).singleElement().satisfies(cause -> {
            assertThat(cause.refs()).as("D09 verilmedi, silinir").containsExactly("F01", "D01");
            assertThat(cause.category()).isEqualTo("KOD_HATASI");
        });
        String body = LLM.getAllServeEvents().get(0).getRequest().getBodyAsString();
        assertThat(body).contains("# Bu çalıştırmadaki kod değişikliği",
                "## D01 · backend/src/main/java/com/yesilim/service/WateringScheduler.java (uygulama kodu, +2 −1)",
                "## D02 · backend/src/test/java/com/yesilim/service/WateringSchedulerTest.java (test, +1 −0)",
                "(2 dosya daha değişti", "Önce kod değişikliğine bak")
                .doesNotContain(FailureFixtures.DB_PASSWORD);
        assertThat(body.indexOf("# Bu çalıştırmadaki kod değişikliği")).as("değişiklik testlerden önce")
                .isLessThan(body.indexOf("# Kırılan testler"));
    }

    @Test
    void messageExplainsWhenThereAreNoTestsOrLogsAndWhenTestsWereLeftOut() {
        FailureEvidence onlyMany = new FailureEvidence(List.of(new FailedTest("F01", "Unit Test", "A", "b", false, "m",
                "d")), 20, List.of(), 1, 0);
        FailureEvidence nothing = new FailureEvidence(List.of(), 0, List.of(), 0, 0);

        assertThat(FailureAnalyst.message(onlyMany, List.of())).contains("yerel çalıştırma", "19 kırılan test daha var",
                "Hata satırı içeren günlük yok");
        assertThat(FailureAnalyst.message(nothing, List.of("Build"))).contains("Kırılan aşamalar: Build.",
                "Test raporlarında kırılan test yok", "Kod değişikliği verilmedi");
    }
}
