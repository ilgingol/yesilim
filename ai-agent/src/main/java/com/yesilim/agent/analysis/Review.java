package com.yesilim.agent.analysis;

/**
 * LLM'in beklenmeyen bir sonuç hakkındaki değerlendirmesi.
 *
 * @param verdict {@code OLASI_HATA}, {@code BEKLENTI_YANLIS} veya {@code BELIRSIZ}
 */
public record Review(String ref, String verdict, String explanation) {
}
