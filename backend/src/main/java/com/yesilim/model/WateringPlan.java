package com.yesilim.model;

import java.time.LocalDate;

/**
 * Bir bitki için hesaplanan sonraki sulama tarihi ve nedeni.
 *
 * @param overdue planlanan tarih geçmiş ve sulama bugüne alınmış
 */
public record WateringPlan(LocalDate nextWatering, String reason, boolean overdue) {

    public WateringPlan(LocalDate nextWatering, String reason) {
        this(nextWatering, reason, false);
    }
}
