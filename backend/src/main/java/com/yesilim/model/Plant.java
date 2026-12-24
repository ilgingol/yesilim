package com.yesilim.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.yesilim.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.Instant;
import java.time.LocalDate;

/** Şema: db/migration/V1__bitki_tablosu.sql (sonraki sütunlar V2, V4, V7). */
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

    /** Kaç günde bir gübrelendiği. Boşsa gübreleme takip edilmez. */
    @Min(value = 7, message = "Gübreleme aralığı en az 7 gün olmalı")
    @Max(value = 180, message = "Gübreleme aralığı en fazla 180 gün olabilir")
    private Integer fertilizingIntervalDays;

    /** Son gübreleme tarihi. Boşsa bitki henüz gübrelenmemiştir. */
    @PastOrPresent(message = "Son gübreleme tarihi gelecekte olamaz")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate lastFertilized;

    /** Katalogdaki tür (isteğe bağlı); bakım bilgisi ve çizim için kullanılır. */
    @Column(name = "species_id")
    private Long speciesId;

    /** Bitkinin sahibi. Yalnızca sunucu tarafında atanır; API yanıtlarında yer almaz. */
    /** Sağlık durumu; yalnızca not/sağlık uçlarıyla değişir, bitki formundan gönderilen değer yok sayılır. */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private HealthStatus health = HealthStatus.HEALTHY;

    /** Fotoğrafın son yüklenme zamanı; fotoğraf yoksa boş. Arayüz bunu önbellek sürümü olarak kullanır. */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Column(name = "photo_updated_at")
    private Instant photoUpdatedAt;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private AppUser owner;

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

    public Integer getFertilizingIntervalDays() { return fertilizingIntervalDays; }
    public void setFertilizingIntervalDays(Integer fertilizingIntervalDays) {
        this.fertilizingIntervalDays = fertilizingIntervalDays;
    }

    public LocalDate getLastFertilized() { return lastFertilized; }
    public void setLastFertilized(LocalDate lastFertilized) { this.lastFertilized = lastFertilized; }

    public Long getSpeciesId() { return speciesId; }
    public void setSpeciesId(Long speciesId) { this.speciesId = speciesId; }

    public HealthStatus getHealth() { return health; }
    public void setHealth(HealthStatus health) { this.health = health; }

    public Instant getPhotoUpdatedAt() { return photoUpdatedAt; }
    public void setPhotoUpdatedAt(Instant photoUpdatedAt) { this.photoUpdatedAt = photoUpdatedAt; }

    public AppUser getOwner() { return owner; }
    public void setOwner(AppUser owner) { this.owner = owner; }

    /** Kullanıcının düzenleyebileceği alanları kopyalar; kimlik ve sahiplik değişmez. */
    public void updateFrom(Plant source) {
        this.name = source.name;
        this.species = source.species;
        this.wateringIntervalDays = source.wateringIntervalDays;
        this.outdoor = source.outdoor;
        this.lastWatered = source.lastWatered;
        this.fertilizingIntervalDays = source.fertilizingIntervalDays;
        this.lastFertilized = source.lastFertilized;
        this.speciesId = source.speciesId;
    }
}
