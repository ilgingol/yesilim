package com.yesilim.agent.run;

import com.yesilim.agent.scenario.Actor;

import java.util.Map;

/**
 * Bir senaryonun hazır ortamı ve yer tutucuların değerleri ({@code {myPlantId}}, {@code {otherEmail}} …).
 * Değişmez kuralları da bu bilgilerle "başkasının verisi" gibi durumları tanır.
 */
public record ScenarioContext(Map<Actor, String> tokens,
                              long myUserId, long myPlantId, String myEmail,
                              long otherUserId, long otherPlantId, String otherEmail) {

    public ScenarioContext {
        tokens = Map.copyOf(tokens);
    }

    /** Aktörün token'ı; giriş yapmamış ziyaretçi için {@code null}. */
    public String tokenOf(Actor actor) {
        return tokens.get(actor);
    }

    /** Metindeki yer tutucuları doldurur. {@code {prev.id}} bir önceki adımın yanıtındaki {@code id}'dir. */
    public String resolve(String text, String previousId) {
        String resolved = text
                .replace("{myPlantId}", String.valueOf(myPlantId))
                .replace("{otherPlantId}", String.valueOf(otherPlantId))
                .replace("{myUserId}", String.valueOf(myUserId))
                .replace("{otherUserId}", String.valueOf(otherUserId))
                .replace("{myEmail}", myEmail)
                .replace("{otherEmail}", otherEmail)
                .replace("{password}", TestAccounts.PASSWORD);
        return previousId == null ? resolved : resolved.replace("{prev.id}", previousId);
    }
}
