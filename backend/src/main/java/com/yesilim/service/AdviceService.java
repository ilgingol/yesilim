package com.yesilim.service;

import com.yesilim.exception.InvalidFieldException;
import com.yesilim.exception.QuestionStateException;
import com.yesilim.model.AppUser;
import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import com.yesilim.model.DailyWeather;
import com.yesilim.model.HealthStatus;
import com.yesilim.model.Plant;
import com.yesilim.model.PlantPhoto;
import com.yesilim.model.PlantQuestion;
import com.yesilim.repository.CareEventRepository;
import com.yesilim.repository.PlantPhotoRepository;
import com.yesilim.repository.PlantQuestionRepository;
import com.yesilim.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * "Bahçıvana Sor": kullanıcı bitkisi için soru sorar, bahçıvan yanıtlar, kullanıcı önerilen sulama aralığını uygular.
 * Bahçıvan yalnızca hakkında soru sorulmuş bitkileri görür; kullanıcının e-postası ve bakım notları paylaşılmaz.
 */
@Service
@Transactional
public class AdviceService {

    static final int ANSWERED_LIMIT = 50;
    static final int RECENT_CARE_LIMIT = 10;

    /** Kullanıcının gördüğü soru. {@code gardenerName}: yanıtlayanın adı; yanıt yoksa veya hesabı silindiyse boş. */
    public record QuestionView(Long id, Long plantId, String plantName, String body, Instant createdAt, String gardenerName,
                               String diagnosis, String answer, Integer suggestedIntervalDays, int currentIntervalDays,
                               Instant answeredAt, Instant seenAt, Instant appliedAt) {
        static QuestionView of(PlantQuestion q) {
            return new QuestionView(q.getId(), q.getPlant().getId(), q.getPlant().getName(), q.getBody(), q.getCreatedAt(),
                    q.getGardener() == null ? null : q.getGardener().getDisplayName(), q.getDiagnosis(), q.getAnswer(),
                    q.getSuggestedIntervalDays(), q.getPlant().getWateringIntervalDays(), q.getAnsweredAt(), q.getSeenAt(),
                    q.getAppliedAt());
        }
    }

    public record CareItem(CareType type, LocalDate date) {
        static CareItem of(CareEvent event) {
            return new CareItem(event.getType(), event.getOccurredOn());
        }
    }

    /** Bahçıvanın yanıt verirken baktığı bitki bilgileri. */
    public record PlantFile(Long speciesId, String species, boolean outdoor, HealthStatus health, int wateringIntervalDays,
                            LocalDate lastWatered, Integer fertilizingIntervalDays, LocalDate lastFertilized,
                            Instant photoUpdatedAt) {
        static PlantFile of(Plant p) {
            return new PlantFile(p.getSpeciesId(), p.getSpecies(), p.isOutdoor(), p.getHealth(), p.getWateringIntervalDays(),
                    p.getLastWatered(), p.getFertilizingIntervalDays(), p.getLastFertilized(), p.getPhotoUpdatedAt());
        }
    }

    /** Bahçıvan listesindeki satır. */
    public record GardenerQuestion(QuestionView question, String askerName, String cityName, PlantFile plant) {
        static GardenerQuestion of(PlantQuestion q) {
            AppUser owner = q.getPlant().getOwner();
            return new GardenerQuestion(QuestionView.of(q), owner.getDisplayName(), owner.getLocation().cityName(),
                    PlantFile.of(q.getPlant()));
        }
    }

    /** Soru, bitkinin son bakımları ve kullanıcının şehrindeki hava tahmini. */
    public record GardenerQuestionDetail(GardenerQuestion summary, List<CareItem> recentCare, List<DailyWeather> forecast) {
    }

    private final PlantQuestionRepository questions;
    private final PlantService plantService;
    private final CareEventRepository careEvents;
    private final PlantPhotoRepository photos;
    private final UserRepository users;
    private final WeatherService weatherService;
    private final Clock clock;

    public AdviceService(PlantQuestionRepository questions, PlantService plantService, CareEventRepository careEvents,
                         PlantPhotoRepository photos, UserRepository users, WeatherService weatherService, Clock clock) {
        this.questions = questions;
        this.plantService = plantService;
        this.careEvents = careEvents;
        this.photos = photos;
        this.users = users;
        this.weatherService = weatherService;
        this.clock = clock;
    }

    // ---------- Kullanıcı ----------

    /** Bir bitkinin aynı anda tek açık sorusu olabilir; aynı sorunun tekrar tekrar gönderilmesini önler. */
    public QuestionView ask(long ownerId, Long plantId, String body) {
        Plant plant = plantService.get(ownerId, plantId);
        String text = required("body", body, PlantQuestion.MAX_BODY, "Soru");
        if (questions.existsByPlantIdAndAnsweredAtIsNull(plantId)) {
            throw new QuestionStateException("Bu bitki için yanıt bekleyen bir sorunuz zaten var");
        }
        return QuestionView.of(questions.save(new PlantQuestion(plant, text, clock.instant())));
    }

    @Transactional(readOnly = true)
    public List<QuestionView> mine(long ownerId) {
        return questions.findForOwner(ownerId).stream().map(QuestionView::of).toList();
    }

    /** Kullanıcının bütün yanıtlarını okundu sayar. */
    public void markAllSeen(long ownerId) {
        Instant now = clock.instant();
        questions.findForOwner(ownerId).forEach(q -> q.markSeen(now));
    }

    /** Yanıtlanmamış soruyu geri çeker. */
    public void withdraw(long ownerId, Long questionId) {
        PlantQuestion question = own(ownerId, questionId);
        if (question.isAnswered()) {
            throw new QuestionStateException("Yanıtlanmış soru geri çekilemez");
        }
        questions.delete(question);
    }

    public QuestionView applySuggestion(long ownerId, Long questionId) {
        PlantQuestion question = own(ownerId, questionId);
        question.applySuggestion(clock.instant());
        return QuestionView.of(question);
    }

    private PlantQuestion own(long ownerId, Long questionId) {
        return questions.findByIdAndPlantOwnerId(questionId, ownerId)
                .orElseThrow(() -> new NoSuchElementException("Soru bulunamadı: " + questionId));
    }

    // ---------- Bahçıvan ----------

    @Transactional(readOnly = true)
    public List<GardenerQuestion> forGardener(boolean answered) {
        List<PlantQuestion> found = answered ? questions.findAnswered(PageRequest.of(0, ANSWERED_LIMIT)) : questions.findOpen();
        return found.stream().map(GardenerQuestion::of).toList();
    }

    @Transactional(readOnly = true)
    public GardenerQuestionDetail detail(Long questionId) {
        PlantQuestion question = find(questionId);
        Plant plant = question.getPlant();
        List<CareItem> care = careEvents.findTop50ByPlantIdOrderByOccurredOnDescIdDesc(plant.getId()).stream()
                .limit(RECENT_CARE_LIMIT).map(CareItem::of).toList();
        return new GardenerQuestionDetail(GardenerQuestion.of(question), care,
                weatherService.getForecast(plant.getOwner().getLocation()));
    }

    /** Hakkında soru sorulan bitkinin fotoğrafı. */
    @Transactional(readOnly = true)
    public PlantPhoto photo(Long questionId) {
        return photos.findById(find(questionId).getPlant().getId())
                .orElseThrow(() -> new NoSuchElementException("Bu bitkinin fotoğrafı yok"));
    }

    public QuestionView answer(long gardenerId, Long questionId, String diagnosis, String answer, Integer suggestedIntervalDays) {
        String title = required("diagnosis", diagnosis, PlantQuestion.MAX_DIAGNOSIS, "Teşhis");
        String text = required("answer", answer, PlantQuestion.MAX_ANSWER, "Yanıt");
        if (suggestedIntervalDays != null && (suggestedIntervalDays < 1 || suggestedIntervalDays > 60)) {
            throw new InvalidFieldException("suggestedIntervalDays", "Sulama aralığı 1–60 gün olmalı");
        }
        PlantQuestion question = questions.findForUpdate(questionId)
                .orElseThrow(() -> new NoSuchElementException("Soru bulunamadı: " + questionId));
        question.answer(users.getReferenceById(gardenerId), title, text, suggestedIntervalDays, clock.instant());
        return QuestionView.of(question);
    }

    private PlantQuestion find(Long questionId) {
        return questions.findById(questionId)
                .orElseThrow(() -> new NoSuchElementException("Soru bulunamadı: " + questionId));
    }

    private static String required(String field, String value, int max, String label) {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty()) {
            throw new InvalidFieldException(field, label + " boş olamaz");
        }
        if (text.length() > max) {
            throw new InvalidFieldException(field, label + " en fazla " + max + " karakter olabilir");
        }
        return text;
    }
}
