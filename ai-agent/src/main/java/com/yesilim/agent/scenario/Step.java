package com.yesilim.agent.scenario;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Senaryonun bir adımı: kim, hangi uca, hangi gövdeyle istek atar ve hangi durum kodunu bekler.
 *
 * @param body         JSON gövde; yoksa {@code null}
 * @param expectStatus LLM'in belgeye göre beklediği durum kodu (yanlış olabilir; yalnızca uyarı üretir)
 */
public record Step(Actor actor, String method, String path, JsonNode body, int expectStatus) {
}
