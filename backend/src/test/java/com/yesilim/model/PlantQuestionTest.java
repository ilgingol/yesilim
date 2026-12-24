package com.yesilim.model;

import com.yesilim.exception.QuestionStateException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Sorunun durum geçişleri: bir kez yanıtlanır, öneri bir kez uygulanır. */
class PlantQuestionTest {

    private static final Instant NOW = Instant.parse("2026-04-15T09:00:00Z");

    private final Plant plant = new Plant("Fesleğen", null, 2, false, LocalDate.of(2026, 4, 10));
    private final PlantQuestion question = new PlantQuestion(plant, "Yaprakları sarardı", NOW);

    @Test
    void applyingTheSuggestionChangesThePlantAndMarksTheAnswerSeen() {
        question.answer(null, "Fazla sulama", "Toprak kurumadan sulamayın", 5, NOW);
        assertThat(plant.getWateringIntervalDays()).as("yanıt tek başına planı değiştirmez").isEqualTo(2);

        question.applySuggestion(NOW.plusSeconds(60));

        assertThat(plant.getWateringIntervalDays()).isEqualTo(5);
        assertThat(question.getSeenAt()).isEqualTo(NOW.plusSeconds(60));
        assertThatThrownBy(() -> question.applySuggestion(NOW))
                .isInstanceOf(QuestionStateException.class).hasMessage("Bu öneri zaten uygulanmış");
    }

    @Test
    void questionIsAnsweredOnlyOnce() {
        question.answer(null, "Fazla sulama", "İlk yanıt", null, NOW);
        assertThatThrownBy(() -> question.answer(null, "Başka", "İkinci yanıt", null, NOW))
                .isInstanceOf(QuestionStateException.class);
        assertThat(question.getAnswer()).isEqualTo("İlk yanıt");
    }

    @Test
    void answerWithoutIntervalCannotBeApplied() {
        question.answer(null, "Işık az", "Pencereye yaklaştırın", null, NOW);
        assertThatThrownBy(() -> question.applySuggestion(NOW)).isInstanceOf(QuestionStateException.class);
        assertThat(plant.getWateringIntervalDays()).isEqualTo(2);
    }

    @Test
    void unansweredQuestionIsNeverMarkedSeen() {
        question.markSeen(NOW);
        assertThat(question.getSeenAt()).isNull();
    }
}
