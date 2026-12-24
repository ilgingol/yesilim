package com.yesilim.model;

import com.yesilim.dto.request.SpeciesRequest;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

/**
 * Katalogdaki bir bitki türü ve önerilen bakım profili. İlk içerik db/migration/V6__bitki_katalogu.sql ile gelir;
 * sonrasını bahçıvanlar düzenler (V9, V10). Yeni türlerin numarası {@code plant_species_seq} dizisinden (1000+) alınır.
 */
@Entity
@Table(name = "plant_species")
public class PlantSpecies {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "plant_species_seq")
    @SequenceGenerator(name = "plant_species_seq", sequenceName = "plant_species_seq", allocationSize = 1)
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

    public PlantSpecies(String slug, SpeciesRequest request) {
        this.slug = slug;
        apply(request);
    }

    /** Bahçıvanın gönderdiği değerleri uygular (adres adı/slug değişmez; bağlantılar kırılmasın). */
    public void apply(SpeciesRequest request) {
        this.commonName = request.commonName().trim();
        this.scientificName = request.scientificName().trim();
        this.category = request.category();
        this.wateringIntervalDays = request.wateringIntervalDays();
        this.fertilizingIntervalDays = request.fertilizingIntervalDays();
        this.light = request.light();
        this.difficulty = request.difficulty();
        this.toxicToPets = request.toxicToPets();
        this.outdoorFriendly = request.outdoorFriendly();
        this.careTip = request.careTip().trim();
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
