package com.yesilim.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/**
 * Katalogdaki bir bitki türü ve önerilen bakım profili. Salt okunur referans verisidir;
 * içerik db/migration/V6__bitki_katalogu.sql ile yönetilir.
 */
@Entity
@Immutable
@Table(name = "plant_species")
public class PlantSpecies {

    @Id
    private Long id;

    @Column(nullable = false, length = 50)
    private String slug;

    @Column(name = "common_name", nullable = false, length = 100)
    private String commonName;

    @Column(name = "scientific_name", nullable = false, length = 150)
    private String scientificName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PlantCategory category;

    @Column(name = "watering_interval_days", nullable = false)
    private int wateringIntervalDays;

    @Column(name = "fertilizing_interval_days")
    private Integer fertilizingIntervalDays;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private LightLevel light;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Difficulty difficulty;

    @Column(name = "toxic_to_pets", nullable = false)
    private boolean toxicToPets;

    @Column(name = "outdoor_friendly", nullable = false)
    private boolean outdoorFriendly;

    @Column(name = "care_tip", nullable = false, length = 300)
    private String careTip;

    protected PlantSpecies() {
    }

    public Long getId() { return id; }
    public String getSlug() { return slug; }
    public String getCommonName() { return commonName; }
    public String getScientificName() { return scientificName; }
    public PlantCategory getCategory() { return category; }
    public int getWateringIntervalDays() { return wateringIntervalDays; }
    public Integer getFertilizingIntervalDays() { return fertilizingIntervalDays; }
    public LightLevel getLight() { return light; }
    public Difficulty getDifficulty() { return difficulty; }
    public boolean isToxicToPets() { return toxicToPets; }
    public boolean isOutdoorFriendly() { return outdoorFriendly; }
    public String getCareTip() { return careTip; }
}
