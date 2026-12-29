package com.yesilim.agent.run;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.yesilim.agent.scenario.Actor;
import com.yesilim.agent.scenario.Scenario;
import com.yesilim.agent.scenario.Step;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScenarioRunnerTest {

    @RegisterExtension
    static final WireMockExtension APP = FakeApp.extension();

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ScenarioContext CONTEXT = new ScenarioContext(
            Map.of(Actor.USER, "tok-ben", Actor.OTHER, "tok-o", Actor.GARDENER, "tok-b", Actor.ADMIN, "tok-y"),
            1, 10, "ben@ornek.com", 2, 20, "o@ornek.com");

    private ScenarioRunner runner() {
        AppClient app = new AppClient(APP.baseUrl());
        return new ScenarioRunner(app, new TestAccounts(app, "yonetici@ornek.com"));
    }

    private static Scenario scenario(Step... steps) {
        return new Scenario("S01", "Deneme", "GUVENLIK", "", List.of(steps));
    }

    @Test
    void resolvesPlaceholdersSendsActorsTokenAndChainsPreviousId() throws Exception {
        APP.stubFor(post("/api/auth/login").willReturn(okJson("{\"id\":99,\"accessToken\":\"gizli.jwt.degeri\"}")));
        APP.stubFor(get("/api/plants/99").willReturn(FakeApp.problem(404)));

        Step login = new Step(Actor.ANONYMOUS, "POST", "/api/auth/login",
                JSON.readTree("{\"email\":\"{myEmail}\",\"password\":\"{password}\"}"), 200);
        Step next = new Step(Actor.OTHER, "GET", "/api/plants/{prev.id}", null, 404);
        ScenarioResult result = runner().run(scenario(login, next), CONTEXT);

        APP.verify(postRequestedFor(urlEqualTo("/api/auth/login")).withoutHeader("Authorization")
                .withRequestBody(equalToJson("{\"email\":\"ben@ornek.com\",\"password\":\"" + TestAccounts.PASSWORD + "\"}")));
        APP.verify(getRequestedFor(urlEqualTo("/api/plants/99")).withHeader("Authorization", equalTo("Bearer tok-o")));
        assertThat(result.steps()).extracting(StepResult::ref).containsExactly("S01#1", "S01#2");
        assertThat(result.steps().get(1).resolvedPath()).isEqualTo("/api/plants/99");
        assertThat(result.steps().getFirst().bodyExcerpt()).contains("\"accessToken\":\"***\"").doesNotContain("gizli.jwt");
        assertThat(result.hasCritical()).isFalse();
        assertThat(result.hasWarning()).isFalse();
    }

    @Test
    void flagsCriticalFindingWhenUserReadsAnotherUsersPlant() {
        APP.stubFor(get("/api/plants/20").willReturn(okJson("{\"id\":20}")));

        ScenarioResult result = runner().run(scenario(new Step(Actor.USER, "GET", "/api/plants/{otherPlantId}", null, 404)),
                CONTEXT);

        assertThat(result.hasCritical()).isTrue();
        assertThat(result.findings()).extracting(f -> f.rule()).containsExactly("FOREIGN_DATA", "UNEXPECTED_STATUS");
    }

    @Test
    void runAllPreparesAccountsAndGivesEveryScenarioFreshUsers() {
        FakeApp.stubAccounts(APP);
        APP.stubFor(get("/api/plants").willReturn(okJson("[]")));
        Step step = new Step(Actor.USER, "GET", "/api/plants", null, 200);

        List<ScenarioResult> results = runner().runAll(List.of(scenario(step), scenario(step)));

        assertThat(results).hasSize(2).noneMatch(ScenarioResult::hasCritical);
        // 1 yönetici + 1 bahçıvan + her senaryoda 2 kullanıcı
        APP.verify(6, postRequestedFor(urlEqualTo("/api/auth/register")));
    }

    @Test
    void stopsWhenApplicationIsUnreachable() {
        AppClient app = new AppClient("http://localhost:1");
        ScenarioRunner runner = new ScenarioRunner(app, new TestAccounts(app, "y@ornek.com"));

        assertThatThrownBy(() -> runner.run(scenario(new Step(Actor.USER, "GET", "/api/plants", null, 200)), CONTEXT))
                .isInstanceOf(AppUnavailableException.class).hasMessageContaining("ulaşılamadı");
    }

    @Test
    void excerptIsShortenedAndEmptyBodyIsEmpty() {
        assertThat(ScenarioRunner.excerpt(null)).isEmpty();
        assertThat(ScenarioRunner.excerpt("x".repeat(ScenarioRunner.EXCERPT_LENGTH + 50)))
                .hasSize(ScenarioRunner.EXCERPT_LENGTH + 1).endsWith("…");
    }

    @Test
    void nonJsonResponseKeepsPreviousId() {
        APP.stubFor(post("/api/plants").willReturn(aResponse().withStatus(201).withBody("{\"id\":5}")
                .withHeader("Content-Type", "application/json")));
        APP.stubFor(get("/api/plants/5").willReturn(aResponse().withStatus(200).withBody("tamam")));
        APP.stubFor(get("/api/plants/5/history").willReturn(okJson("[]")));

        Step create = new Step(Actor.USER, "POST", "/api/plants", null, 201);
        Step read = new Step(Actor.USER, "GET", "/api/plants/{prev.id}", null, 200);
        Step history = new Step(Actor.USER, "GET", "/api/plants/{prev.id}/history", null, 200);
        ScenarioResult result = runner().run(scenario(create, read, history), CONTEXT);

        assertThat(result.steps().get(2).resolvedPath()).isEqualTo("/api/plants/5/history");
    }

    @Test
    void stepWhosePreviousIdCannotBeFilledIsNotSentAndScenarioStops() {
        APP.stubFor(post("/api/plants/10/questions").willReturn(aResponse().withStatus(409)
                .withHeader("Content-Type", "application/problem+json").withBody("{\"title\":\"Çakışma\"}")));

        Step ask = new Step(Actor.USER, "POST", "/api/plants/{myPlantId}/questions", null, 201);
        Step answer = new Step(Actor.GARDENER, "POST", "/api/gardener/questions/{prev.id}/answer", null, 200);
        Step read = new Step(Actor.USER, "GET", "/api/plants/{myPlantId}", null, 200);
        ScenarioResult result = runner().run(scenario(ask, answer, read), CONTEXT);

        assertThat(result.steps()).hasSize(2);
        StepResult skipped = result.steps().get(1);
        assertThat(skipped.status()).isZero();
        assertThat(skipped.hasCritical()).isFalse();
        assertThat(skipped.findings()).singleElement()
                .satisfies(f -> assertThat(f.rule()).isEqualTo(ScenarioRunner.STEP_NOT_RUN));
        APP.verify(0, postRequestedFor(urlPathMatching("/api/gardener/.*")));
        APP.verify(0, getRequestedFor(urlPathMatching("/api/plants/10")));
    }
}
