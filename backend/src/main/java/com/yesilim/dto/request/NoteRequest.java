package com.yesilim.dto.request;

import com.yesilim.model.HealthStatus;

/** Yeni bakım notu; sağlık durumu verilirse bitkinin durumu da güncellenir. Doğrulama servistedir. */
public record NoteRequest(String body, HealthStatus health) {
}
