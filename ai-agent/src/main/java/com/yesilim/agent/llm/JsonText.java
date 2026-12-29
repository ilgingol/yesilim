package com.yesilim.agent.llm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * LLM'in metin olarak verdiği JSON'u okur. Modeller JSON istense bile bazen yanıtı {@code ```json} bloğuna sarar ya da
 * önüne bir cümle ekler; ilk {@code {}} ile son {@code }} arasındaki kısım alınır.
 */
public final class JsonText {

    private static final ObjectMapper JSON = new ObjectMapper();

    private JsonText() {
    }

    /**
     * Talimatın istediği listeyi döndürür. Model talimatı izlemediyse (ör. mesajı özetlediyse) liste yoktur; bu durum
     * sessizce "öneri yok" sayılmaz, hata olarak bildirilir ve raporda not olarak görünür.
     */
    public static JsonNode requireArray(JsonNode root, String field) {
        JsonNode items = root.path(field);
        if (!items.isArray()) {
            List<String> fields = new ArrayList<>();
            root.fieldNames().forEachRemaining(fields::add);
            throw new LlmException("LLM yanıtı beklenen biçimde değil: '" + field + "' listesi yok"
                    + (fields.isEmpty() ? "" : " (gelen alanlar: " + String.join(", ", fields.stream().limit(5).toList()) + ")"));
        }
        return items;
    }

    public static JsonNode parseObject(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end < start) {
            throw new LlmException("LLM yanıtı JSON nesnesi değil");
        }
        try {
            return JSON.readTree(text.substring(start, end + 1));
        } catch (JsonProcessingException e) {
            throw new LlmException("LLM yanıtındaki JSON bozuk: " + e.getOriginalMessage(), e);
        }
    }
}
