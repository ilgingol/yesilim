package com.yesilim.model;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Bitki formundaki kuralların sınır değer analizi ve denklik sınıfları ile testi. Kurallar bitki sınıfındaki
 * doğrulama işaretlerinden gelir; aynı kurallar API'de 400 yanıtına, veritabanında CHECK kısıtına karşılık gelir.
 */
class PlantValidationTest {

    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();
    private static final LocalDate TODAY = LocalDate.of(2026, 6, 10);

    @AfterAll
    static void close() {
        FACTORY.close();
    }

    private static Set<String> errors(Plant plant) {
        return VALIDATOR.validate(plant).stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
    }

    private static Plant plant(String name, int wateringIntervalDays) {
        return new Plant(name, null, wateringIntervalDays, false, TODAY);
    }

    /** Geçerli aralık 1–60 gün: iki ucun hemen dışı reddedilir, uçların kendisi kabul edilir. */
    @ParameterizedTest(name = "{0} gün → geçerli mi: {1}")
    @CsvSource({"0, false", "1, true", "2, true", "59, true", "60, true", "61, false"})
    @DisplayName("Sınır değer: sulama aralığı 1 ve 60 gün dahil kabul edilir, 0 ve 61 reddedilir")
    void wateringIntervalBoundaries(int days, boolean valid) {
        assertThat(errors(plant("Fesleğen", days)).isEmpty()).isEqualTo(valid);
    }

    @Test
    @DisplayName("Sınır değer: bitki adı en fazla 100 karakter")
    void nameLengthBoundary() {
        assertThat(errors(plant("a".repeat(100), 3))).isEmpty();
        assertThat(errors(plant("a".repeat(101), 3))).containsExactly("Bitki adı en fazla 100 karakter olabilir");
    }

    /** Denklik sınıfı "boş ad": boş, yalnızca boşluk ve sekme aynı sınıftadır; her biri aynı hatayı almalı. */
    @ParameterizedTest(name = "ad \"{0}\" reddedilir")
    @ValueSource(strings = {"", " ", "   ", "\t"})
    @DisplayName("Denklik sınıfı: boş ya da yalnızca boşluktan oluşan ad reddedilir")
    void blankNameIsRejected(String name) {
        assertThat(errors(plant(name, 3))).containsExactly("Bitki adı boş olamaz");
    }

    @Test
    @DisplayName("Denklik sınıfı: Türkçe karakterli geçerli ad kabul edilir")
    void turkishNameIsValid() {
        assertThat(errors(plant("Çiğdem ğüşöı", 3))).isEmpty();
    }
}
