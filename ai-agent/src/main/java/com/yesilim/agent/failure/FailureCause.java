package com.yesilim.agent.failure;

import java.util.List;

/**
 * LLM'in denetlenmiş bir neden önerisi.
 *
 * @param refs        dayandığı kanıtlar (F01, L02 …); hepsi mesajda verilmiş kimlikler
 * @param category    {@link FailureAnalyst#CATEGORIES} içinden
 * @param confidence  YUKSEK, ORTA ya da DUSUK
 * @param title       kısa başlık
 * @param explanation kanıta dayanan açıklama
 * @param fix         önerilen düzeltme
 * @param where       bakılacak yer (dosya, sınıf, ayar)
 */
public record FailureCause(List<String> refs, String category, String confidence, String title, String explanation,
                           String fix, String where) {

    public FailureCause {
        refs = List.copyOf(refs);
    }

    int rank() {
        return switch (confidence) {
            case "YUKSEK" -> 0;
            case "ORTA" -> 1;
            default -> 2;
        };
    }
}
