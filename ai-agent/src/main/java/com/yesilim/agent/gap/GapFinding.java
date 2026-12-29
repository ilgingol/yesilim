package com.yesilim.agent.gap;

/**
 * LLM'in önerdiği, kanıtı denetlenmiş bir eksik test durumu.
 *
 * @param ref       dayandığı eksik (G01 …)
 * @param priority  YUKSEK, ORTA veya DUSUK
 * @param missingCase eksik durum: girdi ya da koşul ve beklenen sonuç
 * @param why       neden önemli
 * @param test      önerilen test (sınıf ve ad)
 * @param technique test tasarım tekniği
 */
public record GapFinding(String ref, String priority, String missingCase, String why, String test, String technique) {

    /** Sıralama için: YUKSEK önce. */
    public int rank() {
        return switch (priority) {
            case "YUKSEK" -> 0;
            case "ORTA" -> 1;
            default -> 2;
        };
    }
}
