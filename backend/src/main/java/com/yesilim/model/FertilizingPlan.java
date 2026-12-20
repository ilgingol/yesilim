package com.yesilim.model;

import java.time.LocalDate;

/** Bir bitki için hesaplanan sonraki gübreleme tarihi ve nedeni. */
public record FertilizingPlan(LocalDate nextFertilizing, String reason) {
}
