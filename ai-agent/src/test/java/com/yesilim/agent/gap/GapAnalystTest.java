package com.yesilim.agent.gap;

import com.fasterxml.jackson.databind.ObjectMapper;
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

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

class GapAnalystTest {

    @RegisterExtension
    static final WireMockExtension LLM = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private static final ObjectMapper JSON = new ObjectMapper();

    @TempDir
    Path dir;

    static String completion(String content) {
        return JSON.createObjectNode().set("choices", JSON.createArrayNode().add(JSON.createObjectNode()
                .set("message", JSON.createObjectNode().put("content", content)))).toString();
    }

    private GapAnalyst.Result analyze(String llmAnswer) throws Exception {
        LLM.stubFor(post("/v1/chat/completions").willReturn(okJson(completion(llmAnswer))));
        AgentConfig config = AgentConfig.from(Map.of("LLM_BASE_URL", LLM.baseUrl() + "/v1", "LLM_API_KEY", "test"));
        List<CoverageGap> gaps = CoverageReport.parse(GapFixtures.coverage(dir)).top(2);
        Path reports = GapFixtures.reports(dir);
        TestCatalog tests = TestCatalog.read(List.of(reports.resolve("unit"), reports.resolve("it")));
        return new GapAnalyst(new LlmClient(config, Duration.ZERO))
                .analyze(gaps, tests, GapFixtures.sources(dir), "## Sulama kuralları\nYağmurda ertelenir.");
    }

    @Test
    void keepsGroundedSuggestionsMostImportantFirst() throws Exception {
        GapAnalyst.Result result = analyze("""
                {"missingTests":[
                  {"ref":"G02","priority":"ORTA","case":"Önbellek doluyken yeni kayıt","why":"Satır 26 hiç çalışmadı",
                   "test":"CalendarServiceTest.fullCacheEvictsOldest","technique":"SINIR_DEGER"},
                  {"ref":"G01","priority":"YUKSEK","case":"Geçmiş tarihli sulama atlanır","why":"Satır 11 dalı",
                   "test":"CalendarServiceTest.pastWateringIsSkipped","technique":"KARAR_TABLOSU"}],
                 "summary":"En riskli eksik takvimde."}""");

        assertThat(result.findings()).extracting(GapFinding::ref).containsExactly("G01", "G02");
        assertThat(result.findings().get(0)).isEqualTo(new GapFinding("G01", "YUKSEK", "Geçmiş tarihli sulama atlanır",
                "Satır 11 dalı", "CalendarServiceTest.pastWateringIsSkipped", "KARAR_TABLOSU"));
        assertThat(result.summary()).isEqualTo("En riskli eksik takvimde.");
        assertThat(result.rejected()).isZero();
    }

    @Test
    void dropsSuggestionsThatAreNotGroundedInAGivenGap() throws Exception {
        GapAnalyst.Result result = analyze("""
                {"missingTests":[
                  {"ref":"G09","priority":"YUKSEK","case":"Uydurma eksik","test":"X.y"},
                  {"priority":"YUKSEK","case":"Kimliksiz öneri"},
                  {"ref":"G01","priority":"YUKSEK","case":"   "},
                  {"ref":"G01","priority":"ORTA","case":"Gerçek eksik"}]}""");

        assertThat(result.findings()).extracting(GapFinding::missingCase).containsExactly("Gerçek eksik");
        assertThat(result.rejected()).isEqualTo(3);
    }

    @Test
    void dropsSuggestionsThatProposeAnotherClassesTest() throws Exception {
        // Ollama (Qwen 2.5 7B) denemesinde görüldü: doğru kimlik, ama başka bir sınıfın testi. G02 önerisiz kalır;
        // ek istek boş döner.
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(containing("Ek istek")).atPriority(1)
                .willReturn(okJson(completion("{\"missingTests\":[]}"))));
        GapAnalyst.Result result = analyze("""
                {"missingTests":[
                  {"ref":"G02","case":"Boylam -180 ile 180 arasında olmalı","test":"AccountApiControllerTest.checkLongitude"},
                  {"ref":"G01","case":"Geçmiş tarih atlanır","test":"CalendarApiIT.pastDatesAreSkipped"},
                  {"ref":"G01","case":"Adı verilmemiş test"}]}""");

        assertThat(result.findings()).extracting(GapFinding::missingCase)
                .containsExactly("Geçmiş tarih atlanır", "Adı verilmemiş test");
        assertThat(result.rejected()).isEqualTo(1);
    }

    @Test
    void aTestBelongsToTheClassWhoseNameStemItCarries() throws Exception {
        CoverageGap calendar = CoverageReport.parse(GapFixtures.coverage(dir)).top(1).get(0);

        assertThat(GapAnalyst.belongsTo("CalendarServiceTest.x", calendar)).isTrue();
        assertThat(GapAnalyst.belongsTo("CalendarApiIT.x", calendar)).isTrue();
        assertThat(GapAnalyst.belongsTo("CalendarServiceTest", calendar)).isTrue();
        assertThat(GapAnalyst.belongsTo("", calendar)).isTrue();
        assertThat(GapAnalyst.belongsTo("TodayServiceTest.x", calendar)).isFalse();
        assertThat(TestCatalog.stem("AccountApiController")).isEqualTo("Account");
        assertThat(TestCatalog.stem("Service")).isEqualTo("Service");
    }

    @Test
    void gapsWithoutSuggestionAreRequestedOnceMoreAndOnlyTheirSuggestionsAreTaken() throws Exception {
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(containing("Ek istek")).atPriority(1)
                .willReturn(okJson(completion("""
                        {"missingTests":[{"ref":"G01","case":"tekrar"},{"ref":"G02","case":"ikinci eksik"}]}"""))));

        GapAnalyst.Result result = analyze("""
                {"missingTests":[{"ref":"G01","case":"ilk eksik"}],"summary":"özet"}""");

        assertThat(result.findings()).extracting(GapFinding::ref, GapFinding::missingCase)
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("G01", "ilk eksik"),
                        org.assertj.core.groups.Tuple.tuple("G02", "ikinci eksik"));
        assertThat(result.rejected()).isZero();
        assertThat(result.summary()).isEqualTo("özet");
        LLM.verify(postRequestedFor(urlEqualTo("/v1/chat/completions"))
                .withRequestBody(containing("şu eksikler için öneri yoktu: G02")));
    }

    @Test
    void failedFollowUpKeepsTheFirstSuggestions() throws Exception {
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(containing("Ek istek")).atPriority(1)
                .willReturn(aResponse().withStatus(413)));

        GapAnalyst.Result result = analyze("""
                {"missingTests":[{"ref":"G01","case":"ilk eksik"}]}""");

        assertThat(result.findings()).singleElement().extracting(GapFinding::ref).isEqualTo("G01");
    }

    @Test
    void limitsSuggestionsPerGap() throws Exception {
        GapAnalyst.Result result = analyze("""
                {"missingTests":[{"ref":"G01","case":"a"},{"ref":"G01","case":"b"},{"ref":"G01","case":"c"}]}""");

        assertThat(result.findings()).hasSize(GapAnalyst.MAX_PER_GAP);
        assertThat(result.rejected()).isEqualTo(1);
    }

    @Test
    void unknownPriorityAndTechniqueFallBackToSafeValues() throws Exception {
        GapAnalyst.Result result = analyze("""
                {"missingTests":[{"ref":"G01","priority":"ACIL","case":"a","technique":"SEZGI"}]}""");

        assertThat(result.findings().get(0).priority()).isEqualTo("ORTA");
        assertThat(result.findings().get(0).technique()).isEqualTo("DIGER");
        assertThat(result.summary()).isEmpty();
    }

    @Test
    void messageCarriesCodeExistingTestsAndRulesAndPromptCarriesTheLimit() throws Exception {
        analyze("{\"missingTests\":[]}");

        LLM.verify(postRequestedFor(urlEqualTo("/v1/chat/completions"))
                .withRequestBody(containing("G01 · CalendarService.planned"))
                .withRequestBody(containing("12 ✗     kod(12);"))
                .withRequestBody(containing("Mevcut testler (CalendarServiceTest, 2): overdueWateringIsMarkedOnToday"))
                .withRequestBody(containing("Yağmurda ertelenir"))
                .withRequestBody(containing("toplamda en fazla " + GapAnalyst.MAX_FINDINGS + " öneri")));
    }

    @Test
    void gapWithoutRelatedTestsSaysSo() throws Exception {
        List<CoverageGap> gaps = List.of(CoverageReport.parse(GapFixtures.coverage(dir)).top(4).get(3));

        String message = GapAnalyst.message(gaps, new TestCatalog(Map.of()), dir, "kurallar");

        assertThat(message).contains("CurrentUser.id", "İlgili mevcut test sınıfı yok", "kaynak dosya bulunamadı");
    }

    @Test
    void longTestListsAreShortened() throws Exception {
        List<String> many = java.util.stream.IntStream.range(0, 20).mapToObj(i -> "test" + i).toList();
        List<CoverageGap> gaps = CoverageReport.parse(GapFixtures.coverage(dir)).top(1);

        String message = GapAnalyst.message(gaps, new TestCatalog(Map.of("CalendarServiceTest", many)), dir, "");

        assertThat(message).contains("(CalendarServiceTest, 20): test0", "test14, …").doesNotContain("test15");
    }
}
