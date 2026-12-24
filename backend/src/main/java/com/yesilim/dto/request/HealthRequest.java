package com.yesilim.dto.request;

import com.yesilim.model.HealthStatus;

/** Bitkinin sağlık durumunu doğrudan değiştirme isteği. */
public record HealthRequest(HealthStatus health) {
}
