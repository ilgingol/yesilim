package com.yesilim.model;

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

import java.time.Instant;

/** Bitki bakım günlüğündeki bir not. Şema: db/migration/V8__notlar_saglik_fotograf.sql */
@Entity
@Table(name = "plant_note")
public class PlantNote {

    public static final int MAX_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plant_id", nullable = false)
    private Plant plant;

    @Column(nullable = false, length = MAX_LENGTH)
    private String body;

    /** Not yazılırken bildirilen sağlık durumu; boşsa durum değişmedi. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private HealthStatus health;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PlantNote() {
    }

    public PlantNote(Plant plant, String body, HealthStatus health, Instant createdAt) {
        this.plant = plant;
        this.body = body;
        this.health = health;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }

    public Plant getPlant() { return plant; }

    public String getBody() { return body; }

    public HealthStatus getHealth() { return health; }

    public Instant getCreatedAt() { return createdAt; }
}
