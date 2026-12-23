package com.yesilim.model;

import java.time.LocalDate;

/**
 * Bir bitki için hesaplanan sonraki sulama tarihi ve nedeni.
 *
 * @param overdue planlanan tarih geçmiş ve sulama bugüne alınmış
 * @param cause   tarihi neyin belirlediği; arayüz bitki kartında "Yağmur: ertelendi" gibi kısa bir etiket gösterir
 */
public record WateringPlan(LocalDate nextWatering, String reason, boolean overdue, Cause cause) {

    /** Sulama tarihini belirleyen kural. */
    public enum Cause {
        /** Normal aralık; hava ve mevsim tarihi değiştirmedi. */
        NORMAL,
        /** Planlanan tarih geçti, sulama bugüne alındı. */
        OVERDUE,
        /** Sıcak hava bekleniyor, bir gün erken (iç ve dış mekân). */
        HEAT,
        /** Yağmur bekleniyor, ertelendi (yalnızca dış mekân). */
        RAIN,
        /** Mevsim aralığı uzattı veya kısalttı. */
        SEASON
    }

    public WateringPlan(LocalDate nextWatering, String reason) {
        this(nextWatering, reason, false);
    }

    public WateringPlan(LocalDate nextWatering, String reason, boolean overdue) {
        this(nextWatering, reason, overdue, overdue ? Cause.OVERDUE : Cause.NORMAL);
    }
}
