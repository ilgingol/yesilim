package com.yesilim.dto.request;

/** Bahçıvanın yanıtı; sulama aralığı önerisi isteğe bağlıdır. Doğrulama servistedir. */
public record AnswerRequest(String diagnosis, String answer, Integer suggestedIntervalDays) {
}
