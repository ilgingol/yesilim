package com.yesilim.service;

import com.yesilim.exception.InvalidFieldException;
import com.yesilim.exception.QuestionStateException;
import com.yesilim.model.AppUser;
import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import com.yesilim.model.DailyWeather;
import com.yesilim.model.Location;
import com.yesilim.model.Plant;
import com.yesilim.model.PlantPhoto;
import com.yesilim.model.PlantQuestion;
import com.yesilim.repository.CareEventRepository;
import com.yesilim.repository.PlantPhotoRepository;
import com.yesilim.repository.PlantQuestionRepository;
import com.yesilim.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * "Bahçıvana sor" iş kuralları: bir bitkinin tek açık sorusu olur, yanıtlanmış soru geri çekilmez, alanlar
 * doğrulanır ve bahçıvan kullanıcının e-postasını görmez. Veritabanı ve hava servisi sahte nesnedir.
 */
class AdviceServiceTest {

    private static final Instant NOW = Instant.parse("2026-04-15T09:00:00Z");
    private static final long OWNER = 1L;
    private static final long GARDENER = 2L;

    private final PlantQuestionRepository questions = mock(PlantQuestionRepository.class);
    private final PlantService plantService = mock(PlantService.class);
    private final CareEventRepository careEvents = mock(CareEventRepository.class);
    private final PlantPhotoRepository photos = mock(PlantPhotoRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final WeatherService weather = mock(WeatherService.class);
    private final AdviceService service = new AdviceService(questions, plantService, careEvents, photos, users, weather,
            Clock.fixed(NOW, ZoneOffset.UTC));

    private final AppUser owner = new AppUser("ayse@ornek.com", "hash", "Ayşe", NOW);
    private final AppUser gardener = new AppUser("ali@ornek.com", "hash", "Bahçıvan Ali", NOW);
    private Plant plant;

    @BeforeEach
    void setUp() {
        plant = new Plant("Fesleğen", "Fesleğen", 2, false, LocalDate.of(2026, 4, 10));
        plant.setId(5L);
        plant.setOwner(owner);
        when(plantService.get(OWNER, 5L)).thenReturn(plant);
        when(questions.save(any(PlantQuestion.class))).thenAnswer(inv -> inv.getArgument(0));
        when(users.getReferenceById(GARDENER)).thenReturn(gardener);
    }

    @Test
    void askingTrimsTheTextAndRecordsTheTime() {
        AdviceService.QuestionView view = service.ask(OWNER, 5L, "  Yaprakları sarardı  ");

        assertThat(view.body()).isEqualTo("Yaprakları sarardı");
        assertThat(view.plantName()).isEqualTo("Fesleğen");
        assertThat(view.createdAt()).isEqualTo(NOW);
        assertThat(view.currentIntervalDays()).isEqualTo(2);
        assertThat(view.gardenerName()).as("henüz yanıt yok").isNull();
    }

    @Test
    void aPlantHasAtMostOneOpenQuestion() {
        when(questions.existsByPlantIdAndAnsweredAtIsNull(5L)).thenReturn(true);

        assertThatThrownBy(() -> service.ask(OWNER, 5L, "Tekrar soruyorum"))
                .isInstanceOf(QuestionStateException.class)
                .hasMessage("Bu bitki için yanıt bekleyen bir sorunuz zaten var");
        verify(questions, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void emptyQuestionIsRejected(String body) {
        assertThatThrownBy(() -> service.ask(OWNER, 5L, body))
                .isInstanceOf(InvalidFieldException.class).hasMessage("Soru boş olamaz");
    }

    @Test
    void tooLongQuestionIsRejectedButTheLimitItselfIsAccepted() {
        assertThat(service.ask(OWNER, 5L, "a".repeat(PlantQuestion.MAX_BODY)).body()).hasSize(PlantQuestion.MAX_BODY);
        assertThatThrownBy(() -> service.ask(OWNER, 5L, "a".repeat(PlantQuestion.MAX_BODY + 1)))
                .isInstanceOf(InvalidFieldException.class).hasMessage("Soru en fazla 1000 karakter olabilir");
    }

    @Test
    void onlyUnansweredQuestionsCanBeWithdrawn() {
        PlantQuestion open = new PlantQuestion(plant, "Soru", NOW);
        PlantQuestion answered = new PlantQuestion(plant, "Soru", NOW);
        answered.answer(gardener, "Teşhis", "Yanıt", null, NOW);
        when(questions.findByIdAndPlantOwnerId(10L, OWNER)).thenReturn(Optional.of(open));
        when(questions.findByIdAndPlantOwnerId(11L, OWNER)).thenReturn(Optional.of(answered));

        service.withdraw(OWNER, 10L);
        verify(questions).delete(open);

        assertThatThrownBy(() -> service.withdraw(OWNER, 11L))
                .isInstanceOf(QuestionStateException.class).hasMessage("Yanıtlanmış soru geri çekilemez");
        verify(questions, never()).delete(answered);
    }

    @Test
    void someoneElsesQuestionIsNotFound() {
        when(questions.findByIdAndPlantOwnerId(10L, OWNER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.withdraw(OWNER, 10L)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.applySuggestion(OWNER, 10L)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void applyingTheSuggestionChangesTheWateringInterval() {
        PlantQuestion question = new PlantQuestion(plant, "Soru", NOW);
        question.answer(gardener, "Fazla sulama", "Toprak kurusun", 4, NOW);
        when(questions.findByIdAndPlantOwnerId(10L, OWNER)).thenReturn(Optional.of(question));

        AdviceService.QuestionView view = service.applySuggestion(OWNER, 10L);

        assertThat(plant.getWateringIntervalDays()).isEqualTo(4);
        assertThat(view.appliedAt()).isEqualTo(NOW);
        assertThat(view.gardenerName()).isEqualTo("Bahçıvan Ali");
    }

    @Test
    void markingAllSeenOnlyTouchesAnsweredQuestions() {
        PlantQuestion open = new PlantQuestion(plant, "Açık", NOW);
        PlantQuestion answered = new PlantQuestion(plant, "Yanıtlı", NOW);
        answered.answer(gardener, "Teşhis", "Yanıt", null, NOW);
        when(questions.findForOwner(OWNER)).thenReturn(List.of(open, answered));

        service.markAllSeen(OWNER);

        assertThat(open.getSeenAt()).isNull();
        assertThat(answered.getSeenAt()).isEqualTo(NOW);
        assertThat(service.mine(OWNER)).extracting(AdviceService.QuestionView::body).containsExactly("Açık", "Yanıtlı");
    }

    @Test
    void gardenerAnswersWithTrimmedTextAndOptionalInterval() {
        PlantQuestion question = new PlantQuestion(plant, "Soru", NOW);
        when(questions.findForUpdate(10L)).thenReturn(Optional.of(question));

        AdviceService.QuestionView view = service.answer(GARDENER, 10L, " Fazla sulama ", " Haftada bir sulayın ", 7);

        assertThat(view.diagnosis()).isEqualTo("Fazla sulama");
        assertThat(view.answer()).isEqualTo("Haftada bir sulayın");
        assertThat(view.suggestedIntervalDays()).isEqualTo(7);
        assertThat(view.answeredAt()).isEqualTo(NOW);
        assertThat(view.gardenerName()).isEqualTo("Bahçıvan Ali");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 61})
    void suggestedIntervalMustBeBetweenOneAndSixtyDays(int days) {
        assertThatThrownBy(() -> service.answer(GARDENER, 10L, "Teşhis", "Yanıt", days))
                .isInstanceOf(InvalidFieldException.class).hasMessage("Sulama aralığı 1–60 gün olmalı");
        verify(questions, never()).findForUpdate(any());
    }

    @Test
    void diagnosisAndAnswerAreRequired() {
        assertThatThrownBy(() -> service.answer(GARDENER, 10L, null, "Yanıt", null)).hasMessage("Teşhis boş olamaz");
        assertThatThrownBy(() -> service.answer(GARDENER, 10L, "Teşhis", " ", null)).hasMessage("Yanıt boş olamaz");
        assertThatThrownBy(() -> service.answer(GARDENER, 10L, "a".repeat(PlantQuestion.MAX_DIAGNOSIS + 1), "Yanıt", null))
                .hasMessage("Teşhis en fazla 100 karakter olabilir");
    }

    @Test
    void answeringAMissingQuestionFails() {
        when(questions.findForUpdate(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.answer(GARDENER, 99L, "Teşhis", "Yanıt", null))
                .isInstanceOf(NoSuchElementException.class).hasMessage("Soru bulunamadı: 99");
    }

    @Test
    void gardenerListShowsAskerNameAndCityButNeverTheEmail() {
        when(questions.findOpen()).thenReturn(List.of(new PlantQuestion(plant, "Soru", NOW)));

        AdviceService.GardenerQuestion row = service.forGardener(false).getFirst();

        assertThat(row.askerName()).isEqualTo("Ayşe");
        assertThat(row.cityName()).isEqualTo(Location.DEFAULT.cityName());
        assertThat(row.plant().wateringIntervalDays()).isEqualTo(2);
        assertThat(row.toString()).doesNotContain("ayse@ornek.com");
    }

    @Test
    void answeredListIsLimited() {
        when(questions.findAnswered(any(Pageable.class))).thenReturn(List.of());

        assertThat(service.forGardener(true)).isEmpty();
        verify(questions).findAnswered(argThat(p -> p.getPageSize() == AdviceService.ANSWERED_LIMIT));
    }

    @Test
    void detailShowsTheLastTenCareEventsAndTheOwnersForecast() {
        PlantQuestion question = new PlantQuestion(plant, "Soru", NOW);
        when(questions.findById(10L)).thenReturn(Optional.of(question));
        List<CareEvent> history = IntStream.range(0, 15)
                .mapToObj(i -> new CareEvent(plant, CareType.WATERED, LocalDate.of(2026, 4, 14).minusDays(i), NOW))
                .toList();
        when(careEvents.findTop50ByPlantIdOrderByOccurredOnDescIdDesc(5L)).thenReturn(history);
        List<DailyWeather> forecast = List.of(new DailyWeather(LocalDate.of(2026, 4, 15), 18, 9.0, 0, 10.0));
        when(weather.getForecast(Location.DEFAULT)).thenReturn(forecast);

        AdviceService.GardenerQuestionDetail detail = service.detail(10L);

        assertThat(detail.recentCare()).hasSize(AdviceService.RECENT_CARE_LIMIT);
        assertThat(detail.recentCare().getFirst())
                .isEqualTo(new AdviceService.CareItem(CareType.WATERED, LocalDate.of(2026, 4, 14)));
        assertThat(detail.forecast()).isEqualTo(forecast);
    }

    @Test
    void gardenerSeesThePhotoOfTheAskedPlantOnly() {
        when(questions.findById(10L)).thenReturn(Optional.of(new PlantQuestion(plant, "Soru", NOW)));
        PlantPhoto photo = new PlantPhoto(5L, "image/png", new byte[] {1}, NOW);
        when(photos.findById(5L)).thenReturn(Optional.of(photo));

        assertThat(service.photo(10L)).isSameAs(photo);

        when(photos.findById(5L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.photo(10L)).hasMessage("Bu bitkinin fotoğrafı yok");
        when(questions.findById(11L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.photo(11L)).hasMessage("Soru bulunamadı: 11");
    }
}
