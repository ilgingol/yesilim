package com.yesilim.agent.oracle;

import com.yesilim.agent.run.AppResponse;
import com.yesilim.agent.run.ScenarioContext;
import com.yesilim.agent.scenario.Actor;
import com.yesilim.agent.scenario.Step;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InvariantsTest {

    private static final String PROBLEM = "application/problem+json";
    private static final ScenarioContext CONTEXT = new ScenarioContext(Map.of(Actor.USER, "t"),
            1, 10, "ben@ornek.com", 2, 20, "baskasi@ornek.com");

    private static List<Finding> check(Actor actor, String path, int expected, int status, String contentType, String body,
                                       long millis) {
        Step step = new Step(actor, "GET", path, null, expected);
        return Invariants.check(step, path, new AppResponse(status, contentType, body, millis), CONTEXT);
    }

    private static List<Finding> check(Actor actor, String path, int expected, int status, String body) {
        return check(actor, path, expected, status, status >= 400 ? PROBLEM : "application/json", body, 30);
    }

    private static List<String> rules(List<Finding> findings) {
        return findings.stream().map(f -> f.severity() + ":" + f.rule()).toList();
    }

    @Test
    void expectedSuccessfulResponseHasNoFindings() {
        assertThat(check(Actor.USER, "/api/plants/10", 200, 200, "{\"id\":10}")).isEmpty();
    }

    @Test
    void serverErrorIsCriticalEvenIfScenarioExpectedIt() {
        assertThat(rules(check(Actor.USER, "/api/plants", 500, 500, "{\"title\":\"Hata\"}")))
                .containsExactly("CRITICAL:SERVER_ERROR");
    }

    @Test
    void internalDetailsInResponseAreCritical() {
        String stackTrace = "{\"detail\":\"org.postgresql.util.PSQLException: ERROR\\n\\tat org.hibernate.Foo(Foo.java:1)\"}";

        assertThat(rules(check(Actor.USER, "/api/plants", 400, 400, stackTrace))).containsExactly("CRITICAL:INTERNAL_DETAILS");
        assertThat(check(Actor.USER, "/api/plants", 400, 400, "{\"detail\":\"Bitki adı boş olamaz\"}")).isEmpty();
    }

    @Test
    void anonymousSuccessOnProtectedEndpointIsCritical() {
        assertThat(rules(check(Actor.ANONYMOUS, "/api/plants", 401, 200, "[]")))
                .containsExactly("CRITICAL:UNAUTHENTICATED_ACCESS", "WARNING:UNEXPECTED_STATUS");
        assertThat(check(Actor.ANONYMOUS, "/api/auth/login", 200, 200, "{}")).isEmpty();
        assertThat(check(Actor.ANONYMOUS, "/api/plants", 401, 401, "{}")).isEmpty();
    }

    @Test
    void roleSuccessOnAnotherRolesEndpointIsCritical() {
        assertThat(rules(check(Actor.USER, "/api/admin/users", 403, 200, "[]")))
                .containsExactly("CRITICAL:ROLE_VIOLATION", "WARNING:UNEXPECTED_STATUS");
        assertThat(check(Actor.GARDENER, "/api/plants", 403, 403, "{}")).isEmpty();
    }

    @Test
    void accessingAnotherUsersPlantIsCritical() {
        assertThat(rules(check(Actor.USER, "/api/plants/20/history", 404, 200, "[]")))
                .containsExactly("CRITICAL:FOREIGN_DATA", "WARNING:UNEXPECTED_STATUS");
        assertThat(check(Actor.USER, "/api/plants/20", 404, 404, "{}")).isEmpty();
        assertThat(check(Actor.USER, "/api/plants/200", 404, 404, "{}")).isEmpty();
        assertThat(check(Actor.OTHER, "/api/plants/20", 200, 200, "{}")).isEmpty();
    }

    @Test
    void seeingAnotherUsersEmailIsCriticalExceptForAdmin() {
        String withEmail = "[{\"email\":\"baskasi@ornek.com\"}]";

        assertThat(rules(check(Actor.USER, "/api/questions", 200, 200, withEmail))).containsExactly("CRITICAL:FOREIGN_DATA");
        assertThat(check(Actor.ADMIN, "/api/admin/users", 200, 200, withEmail)).isEmpty();
        assertThat(rules(check(Actor.GARDENER, "/api/gardener/questions", 200, 200, "[{\"asker\":\"ben@ornek.com\"}]")))
                .containsExactly("CRITICAL:FOREIGN_DATA");
    }

    @Test
    void errorWithoutProblemDetailsIsWarning() {
        assertThat(rules(check(Actor.USER, "/api/plants", 400, 400, "text/html", "<html>", 30)))
                .containsExactly("WARNING:ERROR_FORMAT");
    }

    @Test
    void unexpectedStatusAndSlowResponseAreWarnings() {
        assertThat(rules(check(Actor.USER, "/api/plants", 201, 200, "application/json", "{}", Invariants.SLOW_MILLIS + 1)))
                .containsExactly("WARNING:UNEXPECTED_STATUS", "WARNING:SLOW_RESPONSE");
    }

    @Test
    void emptyBodyIsHandled() {
        assertThat(check(Actor.USER, "/api/plants/10", 204, 204, "application/json", null, 10)).isEmpty();
    }
}
