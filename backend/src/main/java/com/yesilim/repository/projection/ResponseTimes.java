package com.yesilim.repository.projection;

import java.time.Instant;

/** Yanıtlanmış bir sorunun soruluş ve yanıt anı; ortalama yanıt süresi için. */
public record ResponseTimes(Instant createdAt, Instant answeredAt) {
}
