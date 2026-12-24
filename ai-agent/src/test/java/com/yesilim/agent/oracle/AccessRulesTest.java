package com.yesilim.agent.oracle;

import com.yesilim.agent.scenario.Actor;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class AccessRulesTest {

    @ParameterizedTest(name = "{0} {1} → {2}")
    @CsvSource({
        "ANONYMOUS, /api/auth/login,              true",
        "ANONYMOUS, /api/auth/register/,          true",
        "ANONYMOUS, /api/plants,                  false",
        "ANONYMOUS, /api/species,                 false",
        "USER,      /api/plants/5/water,          true",
        "OTHER,     /api/today,                   true",
        "USER,      /api/species,                 true",
        "GARDENER,  /api/species/12,              true",
        "ADMIN,     /api/auth/me,                 true",
        "GARDENER,  /api/me/password,             true",
        "USER,      /api/admin/users,             false",
        "GARDENER,  /api/admin/overview,          false",
        "ADMIN,     /api/admin/users/3/role,      true",
        "USER,      /api/gardener/questions,      false",
        "ADMIN,     /api/catalog/species,         false",
        "GARDENER,  /api/catalog/species/4,       true",
        "GARDENER,  /api/plants,                  false",
        "ADMIN,     /api/me/location,             false",
        "USER,      /api/calendar?month=2026-12,  true",
        "GARDENER,  /api/stats?days=30,           false"
    })
    void followsTheRoleTableInTheArchitectureDocument(Actor actor, String path, boolean allowed) {
        assertThat(AccessRules.allows(actor, path)).isEqualTo(allowed);
    }

    @ParameterizedTest
    @CsvSource({"/api/auth/login, true", "/api/auth/register?x=1, true", "/api/auth/me, false"})
    void knowsPublicEndpoints(String path, boolean expected) {
        assertThat(AccessRules.isPublic(path)).isEqualTo(expected);
    }
}
