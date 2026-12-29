package com.yesilim.agent.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

class ScenarioParserTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static JsonNode json(String text) throws Exception {
        return JSON.readTree(text.replace('\'', '"'));
    }

    private static String scenario(String id, String step) {
        return "{'id':'" + id + "','title':'Başlık','category':'guvenlik','rationale':'Neden','steps':[" + step + "]}";
    }

    private static final String VALID_STEP =
            "{'actor':'user','method':'post','path':'/api/plants','body':{'name':'Fesleğen'},'expectStatus':201}";

    @Test
    void acceptsValidScenarioAndNormalisesCase() throws Exception {
        ScenarioSet set = ScenarioParser.parse(json("{'scenarios':[" + scenario("S01", VALID_STEP) + "]}"), 10);

        assertThat(set.rejected()).isEmpty();
        Scenario scenario = set.accepted().getFirst();
        assertThat(scenario.category()).isEqualTo("GUVENLIK");
        Step step = scenario.steps().getFirst();
        assertThat(step.actor()).isEqualTo(Actor.USER);
        assertThat(step.method()).isEqualTo("POST");
        assertThat(step.body().path("name").asText()).isEqualTo("Fesleğen");
        assertThat(step.expectStatus()).isEqualTo(201);
    }

    @Test
    void nullBodyMeansNoBody() throws Exception {
        String step = "{'actor':'ANONYMOUS','method':'GET','path':'/api/plants','body':null,'expectStatus':401}";

        assertThat(ScenarioParser.parse(json("{'scenarios':[" + scenario("S01", step) + "]}"), 10)
                .accepted().getFirst().steps().getFirst().body()).isNull();
    }

    @Test
    void knownPlaceholdersAndPrevIdAfterTheFirstStepAreAccepted() throws Exception {
        String steps = "{'actor':'USER','method':'POST','path':'/api/plants/{myPlantId}/questions','expectStatus':201},"
                + "{'actor':'USER','method':'DELETE','path':'/api/questions/{prev.id}','expectStatus':204}";

        ScenarioSet set = ScenarioParser.parse(json("{'scenarios':[{'id':'S01','steps':[" + steps + "]}]}"), 10);

        assertThat(set.rejected()).isEmpty();
        assertThat(set.accepted().getFirst().steps()).hasSize(2);
    }

    @Test
    void anEmptyBodyOnGetIsHarmless() throws Exception {
        String step = "{'actor':'USER','method':'GET','path':'/api/plants','body':{},'expectStatus':200}";

        assertThat(ScenarioParser.parse(json("{'scenarios':[" + scenario("S01", step) + "]}"), 10).accepted()).hasSize(1);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
        "bilinmeyen rol;{'actor':'HACKER','method':'GET','path':'/api/plants','expectStatus':200};bilinmeyen rol",
        "desteklenmeyen metot;{'actor':'USER','method':'PATCH','path':'/api/plants','expectStatus':200};desteklenmeyen metot",
        "başka sunucu;{'actor':'USER','method':'GET','path':'/api/x?u=http://kotu.com','expectStatus':200};başka sunucuya",
        "api dışı yol;{'actor':'USER','method':'GET','path':'/actuator/env','expectStatus':200};/api/ ile başlamalı",
        "üst klasöre çıkma;{'actor':'USER','method':'GET','path':'/api/../giris','expectStatus':200};/api/ ile başlamalı",
        "metin gövde;{'actor':'USER','method':'POST','path':'/api/plants','body':'x','expectStatus':400};JSON nesnesi",
        "GET gövdesi;{'actor':'USER','method':'GET','path':'/api/plants/1','body':{'d':'x'},'expectStatus':400};GET isteği gövde",
        "DELETE gövdesi;{'actor':'USER','method':'DELETE','path':'/api/plants/1','body':{'f':1},'expectStatus':204};DELETE",
        "uydurma yer tutucu;{'actor':'USER','method':'DELETE','path':'/api/questions/{id}','expectStatus':204};'{id}'",
        "ilk adımda prev.id;{'actor':'USER','method':'GET','path':'/api/questions/{prev.id}','expectStatus':200};önceki adım",
        "geçersiz karakter;{'actor':'USER','method':'GET','path':'/api/plants/<1>','expectStatus':404};geçerli bir adres",
        "geçersiz kod;{'actor':'USER','method':'GET','path':'/api/plants','expectStatus':999};durum kodu",
        "kod yok;{'actor':'USER','method':'GET','path':'/api/plants'};durum kodu"
    })
    void rejectsUnsafeOrMalformedStepsWithReason(String name, String step, String reason) throws Exception {
        String other = scenario("S02", VALID_STEP);
        ScenarioSet set = ScenarioParser.parse(json("{'scenarios':[" + scenario("S01", step) + "," + other + "]}"), 10);

        assertThat(set.accepted()).extracting(Scenario::id).containsExactly("S02");
        assertThat(set.rejected()).singleElement().asString().startsWith("S01: 1. adım").contains(reason);
    }

    @Test
    void rejectsScenarioWithoutStepsOrWithTooManySteps() throws Exception {
        String six = String.join(",", Collections.nCopies(ScenarioParser.MAX_STEPS + 1, VALID_STEP));
        String both = scenario("S01", "") + "," + scenario("S02", six);
        ScenarioSet set = ScenarioParser.parse(json("{'scenarios':[" + both + "]}"), 10);

        assertThat(set.accepted()).isEmpty();
        assertThat(set.rejected()).containsExactly("S01: adım yok", "S02: 6 adım var, en fazla 5 olabilir");
    }

    @Test
    void runsAtMostTheConfiguredNumberOfScenarios() throws Exception {
        String three = String.join(",", scenario("S01", VALID_STEP), scenario("S02", VALID_STEP), scenario("S03", VALID_STEP));
        ScenarioSet set = ScenarioParser.parse(json("{'scenarios':[" + three + "]}"), 2);

        assertThat(set.accepted()).extracting(Scenario::id).containsExactly("S01", "S02");
        assertThat(set.rejected()).containsExactly("S03: en fazla 2 senaryo çalıştırılır");
    }

    @Test
    void missingIdAndTitleGetDefaults() throws Exception {
        ScenarioSet set = ScenarioParser.parse(json("{'scenarios':[{'steps':[" + VALID_STEP + "]}]}"), 10);

        assertThat(set.accepted().getFirst().id()).isEqualTo("S1");
        assertThat(set.accepted().getFirst().title()).isEqualTo("S1");
        assertThat(set.accepted().getFirst().category()).isEqualTo("BELIRSIZ");
    }

    @Test
    void reportsWhenResponseHasNoScenarioList() throws Exception {
        ScenarioSet set = ScenarioParser.parse(json("{'tests':[]}"), 10);

        assertThat(set.accepted()).isEmpty();
        assertThat(set.rejected()).containsExactly("Yanıtta 'scenarios' listesi yok");
    }
}
