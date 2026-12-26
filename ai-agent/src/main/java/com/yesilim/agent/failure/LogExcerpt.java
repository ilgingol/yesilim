package com.yesilim.agent.failure;

/**
 * Bir günlük dosyasının hatayla ilgili kısmı.
 *
 * @param ref     raporda ve LLM mesajında kullanılan kimlik (L01, L02 …)
 * @param stage   hangi aşamaya ya da sürece ait
 * @param file    dosya adı
 * @param matches hata işareti taşıyan satır sayısı
 * @param text    seçilmiş satırlar (hata satırları çevreleriyle, ardından dosyanın sonu)
 */
public record LogExcerpt(String ref, String stage, String file, int matches, String text) {
}
