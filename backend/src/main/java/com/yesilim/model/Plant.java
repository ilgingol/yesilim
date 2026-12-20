package com.yesilim.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Şema: db/migration/V1__bitki_tablosu.sql */
@Entity
@Table(name = "plant")
public class Plant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Bitki adı boş olamaz")
    @Size(max = 100, message = "Bitki adı en fazla 100 karakter olabilir")
    @Column(nullable = false, length = 100)
    private String name;

    @Size(max = 150, message = "Tür adı en fazla 150 karakter olabilir")
    @Column(length = 150)
    private String species;

    /** Normal koşullarda kaç günde bir sulanacağı. */
    @NotNull
    @Min(value = 1, message = "Sulama aralığı en az 1 gün olmalı")
    @Max(value = 60, message = "Sulama aralığı en fazla 60 gün olabilir")
    private Integer wateringIntervalDays;

    /** Bitki dışarıda mı? Dış mekân bitkileri yağmurdan etkilenir. */
    private boolean outdoor;

    @NotNull(message = "Son sulama tarihi gerekli")
    @PastOrPresent(message = "Son sulama tarihi gelecekte olamaz")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate lastWatered;

    public Plant() {
    }

    public Plant(String name, String species, int wateringIntervalDays, boolean outdoor, LocalDate lastWatered) {
        this.name = name;
        this.species = species;
        this.wateringIntervalDays = wateringIntervalDays;
        this.outdoor = outdoor;
        this.lastWatered = lastWatered;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSpecies() { return species; }
    public void setSpecies(String species) { this.species = species; }

    public Integer getWateringIntervalDays() { return wateringIntervalDays; }
    public void setWateringIntervalDays(Integer wateringIntervalDays) { this.wateringIntervalDays = wateringIntervalDays; }

    public boolean isOutdoor() { return outdoor; }
    public void setOutdoor(boolean outdoor) { this.outdoor = outdoor; }

    public LocalDate getLastWatered() { return lastWatered; }
    public void setLastWatered(LocalDate lastWatered) { this.lastWatered = lastWatered; }
}
