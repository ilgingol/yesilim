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
import com.yesilim.repository.projection.SpeciesUsage;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdminServiceTest {

    private static final Instant NOW = Instant.parse("2026-04-15T09:00:00Z");

    private final UserRepository users = mock(UserRepository.class);
    private final PlantRepository plants = mock(PlantRepository.class);
    private final CareEventRepository careEvents = mock(CareEventRepository.class);
    private final PlantSpeciesRepository species = mock(PlantSpeciesRepository.class);
    private final PlantQuestionRepository questions = mock(PlantQuestionRepository.class);
    private final AdminService service = new AdminService(users, plants, careEvents, species, questions,
            Clock.fixed(NOW, ZoneOffset.UTC));

    private static AppUser user(long id, String name, Role role) {
        AppUser user = new AppUser(name.toLowerCase(Locale.ROOT) + "@ornek.com", "hash", name, NOW);
        ReflectionTestUtils.setField(user, "id", id);
        user.changeRole(role);
        return user;
    }

    @Test
    void adminCannotChangeOwnRoleSoTheSystemNeverLosesItsLastAdmin() {
        assertThatThrownBy(() -> service.changeRole(7L, 7L, Role.USER))
                .isInstanceOf(InvalidFieldException.class)
                .hasMessage("Kendi rolünüzü değiştiremezsiniz");
        verifyNoInteractions(users);
    }

    @Test
    void averageAnswerTimeIsInHoursAndEmptyWithoutAnswers() {
        Instant asked = Instant.parse("2026-04-15T09:00:00Z");
        assertThat(AdminService.averageHours(List.of())).isNull();
        assertThat(AdminService.averageHours(List.of(
                new ResponseTimes(asked, asked.plusSeconds(3600)),
                new ResponseTimes(asked, asked.plusSeconds(2 * 3600))))).isEqualTo(1.5);
    }

    @Test
    void roleIsRequired() {
        assertThatThrownBy(() -> service.changeRole(7L, 8L, null)).hasMessage("Rol gerekli");
    }

    @Test
    void userListJoinsPlantCountsAndLastCareWithoutOneQueryPerUser() {
        when(users.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(user(1, "Ayşe", Role.USER), user(2, "Ali", Role.GARDENER)));
        when(plants.countByOwner()).thenReturn(List.of(new OwnerCount(1L, 3L)));
        when(careEvents.lastCareByOwner()).thenReturn(List.of(new OwnerLastCare(1L, LocalDate.of(2026, 4, 14))));

        List<AdminService.AdminUser> list = service.users();

        assertThat(list).extracting(AdminService.AdminUser::displayName).containsExactly("Ayşe", "Ali");
        assertThat(list.get(0).plantCount()).isEqualTo(3);
        assertThat(list.get(0).lastCareOn()).isEqualTo(LocalDate.of(2026, 4, 14));
        assertThat(list.get(1).plantCount()).as("bitkisi olmayan").isZero();
        assertThat(list.get(1).lastCareOn()).isNull();
    }

    @Test
    void roleIsChangedForAnotherUser() {
        AppUser target = user(8, "Ayşe", Role.USER);
        when(users.findById(8L)).thenReturn(Optional.of(target));

        service.changeRole(7L, 8L, Role.GARDENER);

        assertThat(target.getRole()).isEqualTo(Role.GARDENER);
        when(users.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.changeRole(7L, 9L, Role.USER))
                .isInstanceOf(NoSuchElementException.class).hasMessage("Kullanıcı bulunamadı");
    }

    @Test
    void overviewCountsTheLastThirtyDaysAndFillsMissingHealthWithZero() {
        when(users.count()).thenReturn(5L);
        when(users.countByRole(Role.ADMIN)).thenReturn(1L);
        when(users.countByRole(Role.GARDENER)).thenReturn(1L);
        when(users.countByCreatedAtGreaterThanEqual(NOW.minusSeconds(30L * 24 * 3600))).thenReturn(2L);
        LocalDate since = LocalDate.of(2026, 3, 17);
        when(careEvents.countActiveOwnersSince(since)).thenReturn(3L);
        when(careEvents.countByTypeAndOccurredOnGreaterThanEqual(CareType.WATERED, since)).thenReturn(12L);
        when(careEvents.countByTypeAndOccurredOnGreaterThanEqual(CareType.FERTILIZED, since)).thenReturn(4L);
        when(plants.count()).thenReturn(9L);
        when(plants.countByHealth())
                .thenReturn(List.of(new HealthCount(HealthStatus.HEALTHY, 8L), new HealthCount(HealthStatus.SICK, 1L)));
        PlantSpecies basil = mock(PlantSpecies.class);
        when(basil.getId()).thenReturn(1L);
        when(basil.getCommonName()).thenReturn("Fesleğen");
        when(species.findAll()).thenReturn(List.of(basil));
        when(plants.mostUsedSpecies(any(Pageable.class)))
                .thenReturn(List.of(new SpeciesUsage(1L, 4L), new SpeciesUsage(99L, 1L)));
        when(questions.countByAnsweredAtIsNull()).thenReturn(2L);
        when(questions.responseTimesSince(any())).thenReturn(List.of(new ResponseTimes(NOW, NOW.plusSeconds(7200))));

        AdminService.Overview overview = service.overview();

        assertThat(overview.periodDays()).isEqualTo(30);
        assertThat(overview.userCount()).isEqualTo(5);
        assertThat(overview.newUsers()).isEqualTo(2);
        assertThat(overview.activeUsers()).isEqualTo(3);
        assertThat(overview.wateredCount()).isEqualTo(12);
        assertThat(overview.fertilizedCount()).isEqualTo(4);
        assertThat(overview.speciesCount()).isEqualTo(1);
        assertThat(overview.health()).containsOnly(entry(HealthStatus.HEALTHY, 8L), entry(HealthStatus.NEEDS_ATTENTION, 0L),
                entry(HealthStatus.SICK, 1L));
        assertThat(overview.topSpecies()).extracting(AdminService.SpeciesPopularity::commonName)
                .as("katalogdan silinmiş tür '?' görünür").containsExactly("Fesleğen", "?");
        assertThat(overview.openQuestions()).isEqualTo(2);
        assertThat(overview.answeredQuestions()).isEqualTo(1);
        assertThat(overview.averageAnswerHours()).isEqualTo(2.0);
    }
}
