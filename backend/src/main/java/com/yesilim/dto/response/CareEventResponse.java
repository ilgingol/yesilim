package com.yesilim.dto.response;

import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;

import java.time.LocalDate;

/** Bakım geçmişindeki tek kayıt. */
public record CareEventResponse(Long id, CareType type, LocalDate date) {

    public static CareEventResponse of(CareEvent event) {
        return new CareEventResponse(event.getId(), event.getType(), event.getOccurredOn());
    }
}
