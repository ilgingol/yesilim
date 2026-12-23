package com.yesilim.service;

import com.yesilim.model.DailyWeather;
import com.yesilim.model.Plant;
import com.yesilim.model.Season;
import com.yesilim.model.WateringPlan;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Hava tahminine göre bir bitkinin sonraki sulama tarihini hesaplar.
 * Veritabanı ve ağ erişimi gerektirmeyen saf bir alan (domain) sınıfıdır; bu sayede izole olarak test edilir.
 *
 * Kurallar:
 *  1. Temel tarih = son sulama + sulama aralığı. Geçmişte kaldıysa bugün.
 *     Mevsim verilirse aralık mevsime göre düzeltilir (kışın uzar, yazın kısalır).
 *  2. Dış mekân bitkisiyse ve o gün yeterli yağmur bekleniyorsa sulama 1 gün ertelenir
 *     (yağmurlu günler art arda gelirse her biri için ertelenir).
 *  3. Temel tarihten önceki gün sıcaklık eşiği aşılıyorsa sulama 1 gün öne çekilir.
 */
@Component
public class WateringScheduler {

    static final double RAIN_THRESHOLD_MM = 5.0;
    static final double HEAT_THRESHOLD_C = 30.0;

    /** Mevsim düzeltmesi olmadan plan. */
    public WateringPlan plan(Plant plant, List<DailyWeather> forecast, LocalDate today) {
        return plan(plant, forecast, today, null);
    }

    /**
     * @param season içinde bulunulan mevsim; {@code null} ise sulama aralığı olduğu gibi kullanılır
     */
    public WateringPlan plan(Plant plant, List<DailyWeather> forecast, LocalDate today, Season season) {
        int interval = plant.getWateringIntervalDays();
        int adjusted = season == null ? interval : season.adjust(interval);
        LocalDate base = plant.getLastWatered().plusDays(adjusted);
        if (base.isBefore(today)) {
            return new WateringPlan(today, "Sulama gecikti, bugün sulayın", true, WateringPlan.Cause.OVERDUE);
        }

        // Sıcak hava: bir gün öne çek (bugünden önceye değil)
        LocalDate dayBefore = base.minusDays(1);
        if (!dayBefore.isBefore(today)) {
            Optional<DailyWeather> w = find(forecast, dayBefore);
            if (w.isPresent() && w.get().maxTemperature() >= HEAT_THRESHOLD_C) {
                return new WateringPlan(dayBefore,
                        String.format("Sıcak hava bekleniyor (%.0f°C), bir gün erken sulayın", w.get().maxTemperature()),
                        false, WateringPlan.Cause.HEAT);
            }
        }

        // Yağmur: dış mekân bitkileri için ertele
        if (plant.isOutdoor()) {
            LocalDate date = base;
            int postponed = 0;
            while (isRainy(forecast, date)) {
                date = date.plusDays(1);
                postponed++;
            }
            if (postponed > 0) {
                return new WateringPlan(date, "Yağmur bekleniyor, sulama " + postponed + " gün ertelendi",
                        false, WateringPlan.Cause.RAIN);
            }
        }

        if (adjusted != interval) {
            return new WateringPlan(base, String.format("%s dönemi: sulama aralığı %d yerine %d gün",
                    season.getLabel(), interval, adjusted), false, WateringPlan.Cause.SEASON);
        }
        return new WateringPlan(base, "Normal sulama takvimi");
    }

    private boolean isRainy(List<DailyWeather> forecast, LocalDate date) {
        return find(forecast, date).map(w -> w.precipitationMm() >= RAIN_THRESHOLD_MM).orElse(false);
    }

    private Optional<DailyWeather> find(List<DailyWeather> forecast, LocalDate date) {
        return forecast.stream().filter(w -> w.date().equals(date)).findFirst();
    }
}
