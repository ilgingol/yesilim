package com.yesilim.model;

import java.time.LocalDate;

/**
 * Mevsim ve sulama aralığına etkisi. Kışın bitkiler yavaş büyür ve toprak geç kurur, yazın tersi olur.
 * Güney yarım kürede mevsimler ters olduğundan kullanıcının enlemi dikkate alınır.
 */
public enum Season {
    WINTER("Kış", 1.5),
    SPRING("İlkbahar", 1.0),
    SUMMER("Yaz", 0.8),
    AUTUMN("Sonbahar", 1.0);

    private final String label;
    private final double wateringFactor;

    Season(String label, double wateringFactor) {
        this.label = label;
        this.wateringFactor = wateringFactor;
    }

    public static Season of(LocalDate date, double latitude) {
        int month = date.getMonthValue();
        if (latitude < 0) {
            month = (month + 5) % 12 + 1; // güney yarım küre: 6 ay kaydır
        }
        return switch (month) {
            case 12, 1, 2 -> WINTER;
            case 3, 4, 5 -> SPRING;
            case 6, 7, 8 -> SUMMER;
            default -> AUTUMN;
        };
    }

    /** Mevsime göre düzeltilmiş sulama aralığı; en az 1 gün. */
    public int adjust(int intervalDays) {
        return Math.max(1, (int) Math.round(intervalDays * wateringFactor));
    }

    public String getLabel() {
        return label;
    }

    public double getWateringFactor() {
        return wateringFactor;
    }
}
