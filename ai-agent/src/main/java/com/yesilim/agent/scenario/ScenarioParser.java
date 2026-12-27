package com.yesilim.agent.scenario;

import com.fasterxml.jackson.databind.JsonNode;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LLM çıktısını senaryolara çevirir ve her birini denetler. LLM'in ürettiği şey körü körüne çalıştırılmaz:
 * bilinmeyen rol, desteklenmeyen metot, {@code /api/} dışına çıkan ya da başka sunucuya giden yol, bilinmeyen yer
 * tutucu, aşırı uzun senaryo reddedilir. Reddedilenler raporda nedeniyle gösterilir; geçerli senaryolar çalışmaya devam eder.
 */
public final class ScenarioParser {

    static final int MAX_STEPS = 5;
    private static final Set<String> METHODS = Set.of("GET", "POST", "PUT", "DELETE");
    /** Ajanın doldurabildiği yer tutucular; ayrıntısı {@code ScenarioContext.resolve}'da. */
    static final Set<String> PLACEHOLDERS = Set.of("myPlantId", "otherPlantId", "myUserId", "otherUserId", "myEmail",
            "otherEmail", "password", "prev.id");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^{}]*)}");

    private ScenarioParser() {
    }

    public static ScenarioSet parse(JsonNode root, int maxScenarios) {
        List<Scenario> accepted = new ArrayList<>();
        List<String> rejected = new ArrayList<>();
        JsonNode items = root.path("scenarios");
        if (!items.isArray()) {
            rejected.add("Yanıtta 'scenarios' listesi yok");
            return new ScenarioSet(accepted, rejected);
        }
        int index = 0;
        for (JsonNode item : items) {
            index++;
            String id = text(item, "id", "S" + index);
            if (accepted.size() >= maxScenarios) {
                rejected.add(id + ": en fazla " + maxScenarios + " senaryo çalıştırılır");
                continue;
            }
            try {
                accepted.add(scenario(item, id));
            } catch (IllegalArgumentException e) {
                rejected.add(id + ": " + e.getMessage());
            }
        }
        return new ScenarioSet(accepted, rejected);
    }

    private static Scenario scenario(JsonNode item, String id) {
        JsonNode steps = item.path("steps");
        if (!steps.isArray() || steps.isEmpty()) {
            throw new IllegalArgumentException("adım yok");
        }
        if (steps.size() > MAX_STEPS) {
            throw new IllegalArgumentException(steps.size() + " adım var, en fazla " + MAX_STEPS + " olabilir");
        }
        List<Step> parsed = new ArrayList<>();
        int number = 0;
        for (JsonNode step : steps) {
            number++;
            parsed.add(step(step, number));
        }
        return new Scenario(id, text(item, "title", id), text(item, "category", "BELIRSIZ").toUpperCase(Locale.ROOT),
                text(item, "rationale", ""), parsed);
    }

    private static Step step(JsonNode step, int number) {
        String where = number + ". adım: ";
        Actor actor;
        try {
            actor = Actor.valueOf(text(step, "actor", "").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(where + "bilinmeyen rol '" + text(step, "actor", "") + "'");
        }
        String method = text(step, "method", "").toUpperCase(Locale.ROOT);
        if (!METHODS.contains(method)) {
            throw new IllegalArgumentException(where + "desteklenmeyen metot '" + method + "'");
        }
        String path = text(step, "path", "");
        if (!path.startsWith("/api/") || path.contains("://") || path.contains("..") || path.contains(" ")) {
            throw new IllegalArgumentException(where + "yol /api/ ile başlamalı ve başka sunucuya gitmemeli: '" + path + "'");
        }
        checkPlaceholders(where, path, number);
        JsonNode body = step.path("body");
        if (!body.isMissingNode() && !body.isNull() && !body.isObject() && !body.isArray()) {
            throw new IllegalArgumentException(where + "gövde JSON nesnesi olmalı");
        }
        // Küçük yerel modelle yapılan denemede görüldü: GET'e gövde eklenmiş senaryo hiçbir geçersiz girdiyi denemez,
        // çünkü sunucu GET/DELETE gövdesini okumaz. Böyle bir senaryonun "uyarısı" yalnızca gürültü olur.
        boolean hasBody = !body.isMissingNode() && !body.isNull() && !body.isEmpty();
        if (hasBody && ("GET".equals(method) || "DELETE".equals(method))) {
            throw new IllegalArgumentException(where + method + " isteği gövde taşıyamaz (sunucu okumaz); "
                    + "parametre yola yazılmalı");
        }
        JsonNode expect = step.path("expectStatus");
        if (!expect.canConvertToInt() || expect.asInt() < 100 || expect.asInt() > 599) {
            throw new IllegalArgumentException(where + "beklenen durum kodu geçersiz");
        }
        return new Step(actor, method, path, body.isMissingNode() || body.isNull() ? null : body, expect.asInt());
    }

    /**
     * Yoldaki her yer tutucu ajanın doldurabileceği biri olmalı ve doldurulunca geçerli bir adres çıkmalı. Yerel modelle
     * yapılan denemede {@code /api/questions/{id}} gibi uydurma bir yer tutucu, ajanı rapor yazamadan düşürmüştü.
     */
    private static void checkPlaceholders(String where, String path, int number) {
        Matcher matcher = PLACEHOLDER.matcher(path);
        while (matcher.find()) {
            String name = matcher.group(1);
            if (!PLACEHOLDERS.contains(name)) {
                throw new IllegalArgumentException(where + "bilinmeyen yer tutucu '{" + name + "}'");
            }
            if ("prev.id".equals(name) && number == 1) {
                throw new IllegalArgumentException(where + "ilk adımda {prev.id} kullanılamaz (önceki adım yok)");
            }
        }
        try {
            new URI("http://uygulama" + matcher.replaceAll("1"));
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException(where + "yol geçerli bir adres değil: '" + path + "'", e);
        }
    }

    private static String text(JsonNode node, String field, String fallback) {
        JsonNode value = node.path(field);
        return value.isValueNode() && !value.asText().isBlank() ? value.asText().strip() : fallback;
    }
}
