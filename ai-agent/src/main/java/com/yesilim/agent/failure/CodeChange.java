package com.yesilim.agent.failure;

/**
 * Bu çalıştırmada değişen bir dosyanın farkı (hata analizinin kanıtlarından biri).
 *
 * @param ref     raporda ve LLM mesajında kullanılan kimlik (D01, D02 …)
 * @param file    dosyanın depodaki yolu
 * @param kind    {@link CodeChanges#MAIN}, {@link CodeChanges#TEST} ya da {@link CodeChanges#OTHER}
 * @param added   eklenen satır sayısı
 * @param removed silinen satır sayısı
 * @param text    farkın kendisi (bölüm başlıkları, eklenen, silinen ve çevre satırları; sınırlı ve maskelenmiş)
 */
public record CodeChange(String ref, String file, String kind, int added, int removed, String text) {
}
