package com.yesilim.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Görünen adı değiştirme isteği; kayıttaki ad kurallarının aynısı geçerlidir. */
public record NameChangeRequest(
        @NotBlank(message = "Ad gerekli")
        @Size(max = 100, message = "Ad en fazla 100 karakter olabilir")
        String displayName) {
}
