package com.yesilim.agent.llm;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JsonTextTest {

    @Test
    void readsPlainJson() {
        assertThat(JsonText.parseObject("{\"a\": 1}").path("a").asInt()).isEqualTo(1);
    }

    @Test
    void readsJsonWrappedInCodeFenceOrProse() {
        assertThat(JsonText.parseObject("```json\n{\"a\": 2}\n```").path("a").asInt()).isEqualTo(2);
        assertThat(JsonText.parseObject("İşte senaryolar: {\"a\": {\"b\": 3}} Umarım yardımcı olur.")
                .path("a").path("b").asInt()).isEqualTo(3);
    }

    @Test
    void rejectsTextWithoutJsonObject() {
        assertThatThrownBy(() -> JsonText.parseObject("Üzgünüm, yardımcı olamam."))
                .isInstanceOf(LlmException.class).hasMessageContaining("JSON nesnesi değil");
        assertThatThrownBy(() -> JsonText.parseObject("} ters {"))
                .isInstanceOf(LlmException.class);
    }

    @Test
    void requireArrayReturnsTheListTheInstructionAskedFor() {
        assertThat(JsonText.requireArray(JsonText.parseObject("{\"causes\": [1, 2]}"), "causes")).hasSize(2);
        assertThat(JsonText.requireArray(JsonText.parseObject("{\"causes\": []}"), "causes")).isEmpty();
    }

    @Test
    void requireArrayReportsAnAnswerThatIgnoredTheInstruction() {
        // Ollama'nın küçük bağlam penceresinde talimat kesilince model mesajı özetledi: istenen liste yoktu.
        assertThatThrownBy(() -> JsonText.requireArray(JsonText.parseObject(
                "{\"gaps\": [], \"securityRules\": {}, \"irrigationRules\": {}}"), "missingTests"))
                .isInstanceOf(LlmException.class)
                .hasMessage("LLM yanıtı beklenen biçimde değil: 'missingTests' listesi yok "
                        + "(gelen alanlar: gaps, securityRules, irrigationRules)");
        assertThatThrownBy(() -> JsonText.requireArray(JsonText.parseObject("{\"causes\": \"yok\"}"), "causes"))
                .hasMessageContaining("'causes' listesi yok");
        assertThatThrownBy(() -> JsonText.requireArray(JsonText.parseObject("{}"), "reviews"))
                .hasMessage("LLM yanıtı beklenen biçimde değil: 'reviews' listesi yok");
    }

    @Test
    void rejectsBrokenJson() {
        assertThatThrownBy(() -> JsonText.parseObject("{\"a\": [1, 2}"))
                .isInstanceOf(LlmException.class).hasMessageContaining("bozuk");
    }
}
