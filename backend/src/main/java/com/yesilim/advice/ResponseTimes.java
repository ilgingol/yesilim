package com.yesilim.advice;

import java.time.Instant;

/** Yanıtlanmış bir sorunun soruluş ve yanıt anı; ortalama yanıt süresi için. */
public record ResponseTimes(Instant createdAt, Instant answeredAt) {
}
