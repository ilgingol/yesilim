package com.yesilim.agent.llm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * LLM'in metin olarak verdiği JSON'u okur. Modeller JSON istense bile bazen yanıtı {@code ```json} bloğuna sarar ya da
 * önüne bir cümle ekler; ilk {@code {}} ile son {@code }} arasındaki kısım alınır.
 */
public final class JsonText {

    private static final ObjectMapper JSON = new ObjectMapper();

    private JsonText() {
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
