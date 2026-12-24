package com.yesilim.repository.projection;

import com.yesilim.model.HealthStatus;

/** Sağlık durumuna göre bitki sayısı. */
public record HealthCount(HealthStatus health, Long count) {
}
