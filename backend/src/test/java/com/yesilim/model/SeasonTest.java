package com.yesilim.model;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class SeasonTest {

    @ParameterizedTest(name = "{0} tarihinde enlem {1} → {2}")
    @CsvSource({
            "2026-12-21, 39.9, WINTER",
            "2026-02-28, 39.9, WINTER",
            "2026-03-01, 39.9, SPRING",
            "2026-07-15, 39.9, SUMMER",
            "2026-10-01, 39.9, AUTUMN",
            "2026-12-21, -33.9, SUMMER",
            "2026-07-15, -33.9, WINTER",
            "2026-04-10, -33.9, AUTUMN",
            "2026-10-01, -33.9, SPRING"
    })
    void seasonDependsOnMonthAndHemisphere(LocalDate date, double latitude, Season expected) {
        assertThat(Season.of(date, latitude)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}: {1} gün → {2} gün")
    @CsvSource({"WINTER, 7, 11", "SUMMER, 7, 6", "SPRING, 7, 7", "AUTUMN, 30, 30", "SUMMER, 2, 2"})
    void adjustsWateringInterval(Season season, int interval, int expected) {
        assertThat(season.adjust(interval)).isEqualTo(expected);
    }
}
