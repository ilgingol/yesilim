package com.yesilim.model;

import java.time.LocalDate;

/** Bir bitki için hesaplanan sonraki sulama tarihi ve nedeni. */
public record WateringPlan(LocalDate nextWatering, String reason) {
}
