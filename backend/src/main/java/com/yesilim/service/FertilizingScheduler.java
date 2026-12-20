package com.yesilim.service;

import com.yesilim.model.DailyWeather;
import com.yesilim.model.FertilizingPlan;
import com.yesilim.model.Plant;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Hava tahminine göre bir bitkinin sonraki gübreleme tarihini hesaplar. Saf bir alan (domain) sınıfıdır.
 *
 * Kurallar:
 *  1. Gübreleme aralığı tanımlı değilse takvim hesaplanmaz.
 *  2. Temel tarih = son gübreleme + gübreleme aralığı. Bitki hiç gübrelenmediyse veya tarih geçtiyse bugün.
 *  3. Dış mekân bitkileri yağmurlu günde gübrelenmez (gübre yağmurla yıkanır) ve aşırı sıcak günde gübrelenmez
 *     (kök yanığı riski). Uygun olmayan her gün için gübreleme 1 gün ertelenir.
 *  4. Erteleme en fazla {@link #MAX_POSTPONE_DAYS} gün sürer; sonrasında hava ne olursa olsun önerilir.
 */
@Component
public class FertilizingScheduler {

    static final int MAX_POSTPONE_DAYS = 7;

    public Optional<FertilizingPlan> plan(Plant plant, List<DailyWeather> forecast, LocalDate today) {
        Integer interval = plant.getFertilizingIntervalDays();
        if (interval == null) {
            return Optional.empty();
        }

        LocalDate base;
        String reason;
        if (plant.getLastFertilized() == null) {
            base = today;
            reason = "Henüz gübrelenmedi, bugün gübreleyebilirsiniz";
        } else {
            base = plant.getLastFertilized().plusDays(interval);
            reason = "Normal gübreleme takvimi";
            if (base.isBefore(today)) {
                base = today;
                reason = "Gübreleme gecikti, bugün gübreleyin";
            }
        }

        if (plant.isOutdoor()) {
            LocalDate date = base;
            boolean rain = false;
            boolean heat = false;
            int postponed = 0;
            while (postponed < MAX_POSTPONE_DAYS) {
                Optional<DailyWeather> weather = find(forecast, date);
                boolean rainy = weather.map(w -> w.precipitationMm() >= WateringScheduler.RAIN_THRESHOLD_MM).orElse(false);
                boolean hot = weather.map(w -> w.maxTemperature() >= WateringScheduler.HEAT_THRESHOLD_C).orElse(false);
                if (!rainy && !hot) {
                    break;
                }
                rain |= rainy;
                heat |= hot;
                date = date.plusDays(1);
                postponed++;
            }
            if (postponed > 0) {
                return Optional.of(new FertilizingPlan(date, postponeReason(rain, heat, postponed)));
            }
        }
        return Optional.of(new FertilizingPlan(base, reason));
    }

    private static String postponeReason(boolean rain, boolean heat, int days) {
        String cause = rain && heat ? "Yağmur ve aşırı sıcak bekleniyor"
                : rain ? "Yağmur bekleniyor (gübre yıkanır)"
                : "Aşırı sıcak bekleniyor (kök yanığı riski)";
        return cause + ", gübreleme " + days + " gün ertelendi";
    }

    private static Optional<DailyWeather> find(List<DailyWeather> forecast, LocalDate date) {
        return forecast.stream().filter(w -> w.date().equals(date)).findFirst();
    }
}
