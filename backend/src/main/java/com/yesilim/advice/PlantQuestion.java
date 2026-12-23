package com.yesilim.advice;

import com.yesilim.model.Plant;
import com.yesilim.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Bahçıvana sorulan soru ve yanıtı. Durum geçişleri burada denetlenir: soru bir kez yanıtlanır, öneri bir kez uygulanır.
 * Şema: db/migration/V11__bahcivana_sor.sql
 */
@Entity
@Table(name = "plant_question")
public class PlantQuestion {

    public static final int MAX_BODY = 1000;
    public static final int MAX_DIAGNOSIS = 100;
    public static final int MAX_ANSWER = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plant_id", nullable = false)
    private Plant plant;

    @Column(nullable = false, length = MAX_BODY)
    private String body;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "gardener_id")
    private AppUser gardener;

    @Column(length = MAX_DIAGNOSIS)
    private String diagnosis;

    @Column(length = MAX_ANSWER)
    private String answer;

    @Column(name = "suggested_interval_days")
    private Integer suggestedIntervalDays;

    @Column(name = "answered_at")
    private Instant answeredAt;

    @Column(name = "seen_at")
    private Instant seenAt;

    @Column(name = "applied_at")
    private Instant appliedAt;

    protected PlantQuestion() {
    }

    public PlantQuestion(Plant plant, String body, Instant createdAt) {
        this.plant = plant;
        this.body = body;
        this.createdAt = createdAt;
    }

    public void answer(AppUser gardener, String diagnosis, String answer, Integer suggestedIntervalDays, Instant now) {
        if (isAnswered()) {
            throw new QuestionStateException("Bu soru zaten yanıtlanmış");
        }
        this.gardener = gardener;
        this.diagnosis = diagnosis;
        this.answer = answer;
        this.suggestedIntervalDays = suggestedIntervalDays;
        this.answeredAt = now;
    }

    /** Önerilen sulama aralığını bitkiye yazar; sonraki sulama tarihi buna göre yeniden hesaplanır. */
    public void applySuggestion(Instant now) {
        if (suggestedIntervalDays == null) {
            throw new QuestionStateException("Bu yanıtta uygulanacak bir sulama önerisi yok");
        }
        if (appliedAt != null) {
            throw new QuestionStateException("Bu öneri zaten uygulanmış");
        }
        plant.setWateringIntervalDays(suggestedIntervalDays);
        appliedAt = now;
        markSeen(now);
    }

    public void markSeen(Instant now) {
        if (isAnswered() && seenAt == null) {
            seenAt = now;
        }
    }

    public boolean isAnswered() { return answeredAt != null; }

    public Long getId() { return id; }
    public Plant getPlant() { return plant; }
    public String getBody() { return body; }
    public Instant getCreatedAt() { return createdAt; }
    public AppUser getGardener() { return gardener; }
    public String getDiagnosis() { return diagnosis; }
    public String getAnswer() { return answer; }
    public Integer getSuggestedIntervalDays() { return suggestedIntervalDays; }
    public Instant getAnsweredAt() { return answeredAt; }
    public Instant getSeenAt() { return seenAt; }
    public Instant getAppliedAt() { return appliedAt; }
}
