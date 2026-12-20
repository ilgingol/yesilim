package com.yesilim.admin;

import com.yesilim.catalog.InvalidFieldException;
import com.yesilim.catalog.PlantSpeciesRepository;
import com.yesilim.repository.CareEventRepository;
import com.yesilim.repository.PlantRepository;
import com.yesilim.user.Role;
import com.yesilim.user.UserRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class AdminServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final AdminService service = new AdminService(users, mock(PlantRepository.class),
            mock(CareEventRepository.class), mock(PlantSpeciesRepository.class), Clock.systemUTC());

    @Test
    void adminCannotChangeOwnRoleSoTheSystemNeverLosesItsLastAdmin() {
        assertThatThrownBy(() -> service.changeRole(7L, 7L, Role.USER))
                .isInstanceOf(InvalidFieldException.class)
                .hasMessage("Kendi rolünüzü değiştiremezsiniz");
        verifyNoInteractions(users);
    }

    @Test
    void roleIsRequired() {
        assertThatThrownBy(() -> service.changeRole(7L, 8L, null)).hasMessage("Rol gerekli");
    }
}
