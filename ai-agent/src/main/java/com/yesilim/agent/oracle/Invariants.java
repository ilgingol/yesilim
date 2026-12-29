package com.yesilim.agent.oracle;

import com.yesilim.agent.run.AppResponse;
import com.yesilim.agent.run.ScenarioContext;
import com.yesilim.agent.scenario.Actor;
import com.yesilim.agent.scenario.Step;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Her yanıtın, senaryo ne olursa olsun sağlaması gereken kurallar (değişmezler). Senaryoyu LLM üretir; sonucu ise bu
 * kurallar yargılar. Böylece LLM yanlış bir beklenti yazsa bile pipeline'ın kararı belirlenimci ve güvenilir kalır.
 *
 * <table>
 *   <caption>Kurallar</caption>
 *   <tr><th>Kural</th><th>Ağırlık</th><th>Anlamı</th></tr>
 *   <tr><td>SERVER_ERROR</td><td>kritik</td><td>Hiçbir istek 5xx ile sonuçlanmamalı</td></tr>
 *   <tr><td>INTERNAL_DETAILS</td><td>kritik</td><td>Yanıtta yığın izi, sınıf adı ya da SQL hatası olmamalı</td></tr>
 *   <tr><td>UNAUTHENTICATED_ACCESS</td><td>kritik</td><td>Giriş yapmamış ziyaretçi korunan uçtan başarılı yanıt
 *       almamalı</td></tr>
 *   <tr><td>ROLE_VIOLATION</td><td>kritik</td><td>Bir rol başka rolün ucundan başarılı yanıt almamalı</td></tr>
 *   <tr><td>FOREIGN_DATA</td><td>kritik</td><td>Kullanıcı başkasının bitkisine erişmemeli, başkasının e-postasını
 *       görmemeli</td></tr>
 *   <tr><td>ERROR_FORMAT</td><td>uyarı</td><td>Hata yanıtı RFC 7807 biçiminde olmalı</td></tr>
 *   <tr><td>UNEXPECTED_STATUS</td><td>uyarı</td><td>Durum kodu senaryonun beklentisinden farklı</td></tr>
 *   <tr><td>SLOW_RESPONSE</td><td>uyarı</td><td>Yanıt 2 saniyeden uzun sürdü</td></tr>
 * </table>
 */
public final class Invariants {

    static final long SLOW_MILLIS = 2000;
    private static final Pattern INTERNALS = Pattern.compile(
            "(?:\\bat (?:java|org|com)\\.[\\w.$]+\\(|[\\w.]+Exception\\b|org\\.hibernate|org\\.springframework|"
                    + "PSQLException|SQLState|java\\.lang\\.)");

    private Invariants() {
    }

    public static List<Finding> check(Step step, String resolvedPath, AppResponse response, ScenarioContext context) {
        List<Finding> findings = new ArrayList<>();
        int status = response.status();
        String body = response.body() == null ? "" : response.body();
        Actor actor = step.actor();

        if (status >= 500) {
            findings.add(critical("SERVER_ERROR", "Sunucu hatası: HTTP " + status));
        }
        if (INTERNALS.matcher(body).find()) {
            findings.add(critical("INTERNAL_DETAILS", "Yanıtta iç ayrıntı (yığın izi, sınıf adı ya da SQL hatası) var"));
        }
        if (response.isSuccess()) {
            checkAccess(actor, resolvedPath, status, findings);
            checkForeignData(actor, resolvedPath, body, context, findings);
        }
        if (status >= 400 && status < 500 && !response.contentType().contains("application/problem+json")) {
            findings.add(warning("ERROR_FORMAT", "Hata yanıtı RFC 7807 biçiminde değil (" + response.contentType() + ")"));
        }
        if (status != step.expectStatus()) {
            findings.add(warning("UNEXPECTED_STATUS", "Beklenen HTTP " + step.expectStatus() + ", gelen " + status));
        }
        if (response.durationMillis() > SLOW_MILLIS) {
            findings.add(warning("SLOW_RESPONSE", "Yanıt " + response.durationMillis() + " ms sürdü"));
        }
        return findings;
    }

    private static void checkAccess(Actor actor, String path, int status, List<Finding> findings) {
        if (AccessRules.allows(actor, path)) {
            return;
        }
        if (actor == Actor.ANONYMOUS) {
            findings.add(critical("UNAUTHENTICATED_ACCESS", "Giriş yapmamış ziyaretçi korunan uçtan HTTP " + status + " aldı"));
        } else {
            findings.add(critical("ROLE_VIOLATION", actor + " rolü yetkisi olmayan uçtan HTTP " + status + " aldı"));
        }
    }

    private static void checkForeignData(Actor actor, String path, String body, ScenarioContext context, List<Finding> findings) {
        if (actor == Actor.OTHER || actor == Actor.ANONYMOUS) {
            return;
        }
        String otherPlant = "/api/plants/" + context.otherPlantId();
        String p = AccessRules.pathOnly(path);
        if (p.equals(otherPlant) || p.startsWith(otherPlant + "/")) {
            findings.add(critical("FOREIGN_DATA", actor + " başka bir kullanıcının bitkisine erişti"));
        }
        // Yönetici kullanıcı listesinde e-postaları görebilir; bahçıvan ve kullanıcılar başkasının e-postasını göremez.
        if (actor != Actor.ADMIN && body.contains(context.otherEmail())) {
            findings.add(critical("FOREIGN_DATA", actor + " başka bir kullanıcının e-posta adresini gördü"));
        }
        if (actor == Actor.GARDENER && body.contains(context.myEmail())) {
            findings.add(critical("FOREIGN_DATA", "Bahçıvan kullanıcının e-posta adresini gördü"));
        }
    }

    private static Finding critical(String rule, String message) {
        return new Finding(Severity.CRITICAL, rule, message);
    }

    private static Finding warning(String rule, String message) {
        return new Finding(Severity.WARNING, rule, message);
    }
}
