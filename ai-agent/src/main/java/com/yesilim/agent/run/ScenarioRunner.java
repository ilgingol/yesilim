package com.yesilim.agent.run;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yesilim.agent.oracle.Finding;
import com.yesilim.agent.oracle.Invariants;
import com.yesilim.agent.oracle.Severity;
import com.yesilim.agent.scenario.Scenario;
import com.yesilim.agent.scenario.Step;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Senaryoları çalışan uygulamada adım adım yürütür ve her yanıtı değişmez kurallarla denetler. */
public class ScenarioRunner {

    static final int EXCERPT_LENGTH = 400;
    static final String STEP_NOT_RUN = "STEP_NOT_RUN";
    private static final String PREV_ID = "{prev.id}";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern TOKEN = Pattern.compile("(\"accessToken\"\\s*:\\s*\")[^\"]+\"");

    private final AppClient app;
    private final TestAccounts accounts;

    public ScenarioRunner(AppClient app, TestAccounts accounts) {
        this.app = app;
        this.accounts = accounts;
    }

    public List<ScenarioResult> runAll(List<Scenario> scenarios) {
        accounts.prepareShared();
        List<ScenarioResult> results = new ArrayList<>();
        for (Scenario scenario : scenarios) {
            results.add(run(scenario, accounts.freshContext()));
        }
        return results;
    }

    ScenarioResult run(Scenario scenario, ScenarioContext context) {
        List<StepResult> steps = new ArrayList<>();
        String previousId = null;
        int number = 0;
        for (Step step : scenario.steps()) {
            number++;
            String path = context.resolve(step.path(), previousId);
            String body = step.body() == null ? null : context.resolve(step.body().toString(), previousId);
            if (path.contains(PREV_ID) || body != null && body.contains(PREV_ID)) {
                // Önceki adımlar kimlik döndürmediyse {prev.id} doldurulamaz; adresi bozuk istek gönderilmez.
                steps.add(notRun(scenario.id() + "#" + number, step, path));
                break;
            }
            AppResponse response = app.send(step.method(), path, context.tokenOf(step.actor()), body);
            List<Finding> findings = Invariants.check(step, path, response, context);
            steps.add(new StepResult(scenario.id() + "#" + number, step, path, response.status(), response.durationMillis(),
                    excerpt(response.body()), findings));
            previousId = idOf(response.body(), previousId);
        }
        return new ScenarioResult(scenario, steps);
    }

    private static StepResult notRun(String ref, Step step, String path) {
        Finding finding = new Finding(Severity.WARNING, STEP_NOT_RUN, "Önceki adımların yanıtında kimlik (id) yok; "
                + PREV_ID + " doldurulamadığı için bu adım ve senaryonun kalanı çalıştırılmadı");
        return new StepResult(ref, step, path, 0, 0, "", List.of(finding));
    }

    /** Yanıtın raporda gösterilecek kısmı; erişim token'ları hiçbir zaman rapora yazılmaz. */
    static String excerpt(String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        String masked = TOKEN.matcher(body).replaceAll("$1***\"");
        return masked.length() <= EXCERPT_LENGTH ? masked : masked.substring(0, EXCERPT_LENGTH) + "…";
    }

    private static String idOf(String body, String fallback) {
        try {
            JsonNode id = JSON.readTree(body == null ? "" : body).path("id");
            return id.isValueNode() ? id.asText() : fallback;
        } catch (IOException e) {
            return fallback;
        }
    }
}
