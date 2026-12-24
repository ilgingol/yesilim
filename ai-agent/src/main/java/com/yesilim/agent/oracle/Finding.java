package com.yesilim.agent.oracle;

/**
 * Bir değişmez kuralın ihlali.
 *
 * @param rule    kuralın kısa kodu (ör. {@code SERVER_ERROR})
 * @param message insanın okuyacağı Türkçe açıklama
 */
public record Finding(Severity severity, String rule, String message) {

    public boolean isCritical() {
        return severity == Severity.CRITICAL;
    }
}
