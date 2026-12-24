package com.yesilim.dto.response;

import com.yesilim.model.HealthStatus;
import com.yesilim.model.PlantNote;

import java.time.Instant;

/** Bakım notu. */
public record NoteResponse(Long id, String body, HealthStatus health, Instant createdAt) {

    public static NoteResponse of(PlantNote note) {
        return new NoteResponse(note.getId(), note.getBody(), note.getHealth(), note.getCreatedAt());
    }
}
