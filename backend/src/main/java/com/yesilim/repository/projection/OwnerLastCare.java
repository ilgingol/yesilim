package com.yesilim.repository.projection;

import java.time.LocalDate;

/** Kullanıcının son bakım kaydının tarihi. */
public record OwnerLastCare(Long ownerId, LocalDate lastCareOn) {
}
