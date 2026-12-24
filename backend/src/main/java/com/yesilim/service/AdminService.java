package com.yesilim.service;

import com.yesilim.exception.InvalidFieldException;
import com.yesilim.model.AppUser;
import com.yesilim.model.CareType;
import com.yesilim.model.HealthStatus;
import com.yesilim.model.PlantSpecies;
import com.yesilim.model.Role;
import com.yesilim.repository.CareEventRepository;
import com.yesilim.repository.PlantQuestionRepository;
import com.yesilim.repository.PlantRepository;
import com.yesilim.repository.PlantSpeciesRepository;
import com.yesilim.repository.UserRepository;
import com.yesilim.repository.projection.HealthCount;
import com.yesilim.repository.projection.OwnerCount;
import com.yesilim.repository.projection.OwnerLastCare;
import com.yesilim.repository.projection.ResponseTimes;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

/**
 * Yönetici işlemleri: kullanıcı listesi, rol değişikliği ve uygulama geneli özet.
 * Yönetici kullanıcıların bitkilerini, notlarını veya fotoğraflarını görmez; yalnızca sayılar döner.
 */
@Service
@Transactional(readOnly = true)
public class AdminService {

    static final int PERIOD_DAYS = 30;
    static final int TOP_SPECIES = 5;

    public record AdminUser(Long id, String email, String displayName, Role role, String cityName, Instant createdAt,
                            long plantCount, LocalDate lastCareOn) {
    }

    public record SpeciesPopularity(Long speciesId, String commonName, long plantCount) {
    }

    /** {@code averageAnswerHours}: dönemde yanıtlanan soruların ortalama yanıt süresi; yanıt yoksa boş. */
    public record Overview(int periodDays, long userCount, long adminCount, long gardenerCount, long newUsers, long activeUsers,
                           long plantCount, long speciesCount, long wateredCount, long fertilizedCount,
                           Map<HealthStatus, Long> health, List<SpeciesPopularity> topSpecies,
                           long openQuestions, long answeredQuestions, Double averageAnswerHours) {
    }

    private final UserRepository userRepository;
    private final PlantRepository plantRepository;
    private final CareEventRepository careEventRepository;
    private final PlantSpeciesRepository speciesRepository;
    private final PlantQuestionRepository questionRepository;
    private final Clock clock;

    public AdminService(UserRepository userRepository, PlantRepository plantRepository,
                        CareEventRepository careEventRepository, PlantSpeciesRepository speciesRepository,
                        PlantQuestionRepository questionRepository, Clock clock) {
        this.userRepository = userRepository;
        this.plantRepository = plantRepository;
        this.careEventRepository = careEventRepository;
        this.speciesRepository = speciesRepository;
        this.questionRepository = questionRepository;
        this.clock = clock;
    }

    /** Tüm kullanıcılar, en yeni kayıt önce; bitki sayısı ve son bakım tarihiyle (3 sorgu, kullanıcı başına sorgu yok). */
    public List<AdminUser> users() {
        Map<Long, Long> plants = plantRepository.countByOwner().stream()
                .collect(Collectors.toMap(OwnerCount::ownerId, OwnerCount::count));
        Map<Long, LocalDate> lastCare = careEventRepository.lastCareByOwner().stream()
                .collect(Collectors.toMap(OwnerLastCare::ownerId, OwnerLastCare::lastCareOn));
        return userRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(u -> new AdminUser(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole(),
                        u.getLocation().cityName(), u.getCreatedAt(), plants.getOrDefault(u.getId(), 0L),
                        lastCare.get(u.getId())))
                .toList();
    }

    /**
     * Bir kullanıcının rolünü değiştirir. Yönetici kendi rolünü değiştiremez: böylece işlemi yapan yönetici her
     * zaman kalır ve sistem yöneticisiz kalamaz.
     */
    @Transactional
    public AppUser changeRole(long actorId, long userId, Role role) {
        if (role == null) {
            throw new InvalidFieldException("role", "Rol gerekli");
        }
        if (actorId == userId) {
            throw new InvalidFieldException("role", "Kendi rolünüzü değiştiremezsiniz");
        }
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("Kullanıcı bulunamadı"));
        user.changeRole(role);
        return user;
    }

    public Overview overview() {
        Instant periodStart = clock.instant().minus(Duration.ofDays(PERIOD_DAYS));
        LocalDate since = LocalDate.now(clock).minusDays(PERIOD_DAYS - 1L);

        Map<HealthStatus, Long> health = new EnumMap<>(HealthStatus.class);
        for (HealthStatus status : HealthStatus.values()) {
            health.put(status, 0L);
        }
        for (HealthCount count : plantRepository.countByHealth()) {
            health.put(count.health(), count.count());
        }

        Map<Long, String> names = speciesRepository.findAll().stream()
                .collect(Collectors.toMap(PlantSpecies::getId, PlantSpecies::getCommonName));
        List<SpeciesPopularity> top = plantRepository.mostUsedSpecies(PageRequest.of(0, TOP_SPECIES)).stream()
                .map(u -> new SpeciesPopularity(u.speciesId(), names.getOrDefault(u.speciesId(), "?"), u.plantCount()))
                .toList();

        List<ResponseTimes> answered = questionRepository.responseTimesSince(periodStart);

        return new Overview(PERIOD_DAYS, userRepository.count(), userRepository.countByRole(Role.ADMIN),
                userRepository.countByRole(Role.GARDENER),
                userRepository.countByCreatedAtGreaterThanEqual(periodStart),
                careEventRepository.countActiveOwnersSince(since),
                plantRepository.count(), names.size(),
                careEventRepository.countByTypeAndOccurredOnGreaterThanEqual(CareType.WATERED, since),
                careEventRepository.countByTypeAndOccurredOnGreaterThanEqual(CareType.FERTILIZED, since),
                health, top, questionRepository.countByAnsweredAtIsNull(), answered.size(), averageHours(answered));
    }

    /** Ortalama yanıt süresi (saat); yanıt yoksa {@code null}. */
    static Double averageHours(List<ResponseTimes> times) {
        if (times.isEmpty()) {
            return null;
        }
        return times.stream()
                .mapToLong(t -> Duration.between(t.createdAt(), t.answeredAt()).toMinutes())
                .average().orElseThrow() / 60.0;
    }
}
