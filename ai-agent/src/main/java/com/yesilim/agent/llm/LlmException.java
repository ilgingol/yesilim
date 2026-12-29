package com.yesilim.agent.llm;

/** LLM servisine ulaşılamadı ya da servis kullanılabilir bir yanıt vermedi. Mesajda API anahtarı bulunmaz. */
public class LlmException extends RuntimeException {

    public LlmException(String message) {
        super(message);
    }

    public LlmException(String message, Throwable cause) {
        super(message, cause);
    }
}
