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
import java.time.LocalDate;

/** Bir bitkiye yapılan bakım işlemi. Şema: db/migration/V5__bakim_gecmisi.sql */
@Entity
@Table(name = "care_event")
public class CareEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plant_id", nullable = false)
    private Plant plant;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CareType type;

    @Column(name = "occurred_on", nullable = false)
    private LocalDate occurredOn;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CareEvent() {
    }

    public CareEvent(Plant plant, CareType type, LocalDate occurredOn, Instant createdAt) {
        this.plant = plant;
        this.type = type;
        this.occurredOn = occurredOn;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Plant getPlant() { return plant; }
    public CareType getType() { return type; }
    public LocalDate getOccurredOn() { return occurredOn; }
    public Instant getCreatedAt() { return createdAt; }
}
