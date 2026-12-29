package com.yesilim.agent.run;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.yesilim.agent.scenario.Actor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.matching;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TestAccountsTest {

    @RegisterExtension
    static final WireMockExtension APP = FakeApp.extension();

    private TestAccounts accounts() {
        return new TestAccounts(new AppClient(APP.baseUrl()), "yonetici@ornek.com");
    }

    @Test
    void preparesGardenerThroughAdminAndFreshUsersWithAPlantEach() {
        FakeApp.stubAccounts(APP);
        TestAccounts accounts = accounts();

        accounts.prepareShared();
        ScenarioContext context = accounts.freshContext();

        APP.verify(putRequestedFor(urlEqualTo("/api/admin/users/7/role"))
                .withRequestBody(equalToJson("{\"role\":\"GARDENER\"}")));
        APP.verify(2, postRequestedFor(urlEqualTo("/api/plants")).withRequestBody(matchingJsonPath("$.wateringIntervalDays")));
        assertThat(context.myEmail()).matches("ai-kullanici-[0-9a-f]{8}@ornek\\.com");
        assertThat(context.otherEmail()).matches("ai-diger-[0-9a-f]{8}@ornek\\.com");
        assertThat(context.tokenOf(Actor.USER)).isEqualTo("tok-" + context.myEmail());
        assertThat(context.tokenOf(Actor.OTHER)).isEqualTo("tok-" + context.otherEmail());
        assertThat(context.tokenOf(Actor.ADMIN)).isEqualTo("tok-yonetici@ornek.com");
        assertThat(context.tokenOf(Actor.GARDENER)).startsWith("tok-ai-bahcivan-");
        assertThat(context.tokenOf(Actor.ANONYMOUS)).isNull();
        assertThat(context.myPlantId()).isEqualTo(FakeApp.PLANT_ID);
    }

    @Test
    void existingAdminAccountIsReused() {
        FakeApp.stubAccounts(APP);
        APP.stubFor(post("/api/auth/register").withRequestBody(matchingJsonPath("$.email", matching("yonetici@.*")))
                .atPriority(1).willReturn(aResponse().withStatus(409)));

        TestAccounts accounts = accounts();
        accounts.prepareShared();

        assertThat(accounts.freshContext().tokenOf(Actor.ADMIN)).isEqualTo("tok-yonetici@ornek.com");
    }

    @Test
    void failingSetupIsReportedAsEnvironmentProblem() {
        FakeApp.stubAccounts(APP);
        APP.stubFor(post("/api/auth/register").atPriority(1).willReturn(aResponse().withStatus(500)));

        assertThatThrownBy(() -> accounts().prepareShared())
                .isInstanceOf(AppUnavailableException.class).hasMessageContaining("HTTP 500");
    }

    @Test
    void adminRegisteredWithAnotherPasswordGetsAClearHint() {
        FakeApp.stubAccounts(APP);
        APP.stubFor(post("/api/auth/register").withRequestBody(matchingJsonPath("$.email", matching("yonetici@.*")))
                .atPriority(1).willReturn(aResponse().withStatus(409)));
        APP.stubFor(post("/api/auth/login").withRequestBody(matchingJsonPath("$.email", matching("yonetici@.*")))
                .atPriority(1).willReturn(FakeApp.problem(401)));

        assertThatThrownBy(() -> accounts().prepareShared()).isInstanceOf(AppUnavailableException.class)
                .hasMessageContaining("başka bir şifreyle").hasMessageContaining("AGENT_ADMIN_EMAIL");
    }

    @Test
    void adminAddressMissingFromAppSettingsGetsAClearHint() {
        FakeApp.stubAccounts(APP);
        APP.stubFor(put(urlPathMatching("/api/admin/users/\\d+/role")).atPriority(1).willReturn(FakeApp.problem(403)));

        assertThatThrownBy(() -> accounts().prepareShared()).isInstanceOf(AppUnavailableException.class)
                .hasMessageContaining("yönetici değil").hasMessageContaining("YESILIM_ADMIN_EMAILS");
    }

    @Test
    void contextNeedsSharedAccountsFirst() {
        assertThatThrownBy(() -> accounts().freshContext()).isInstanceOf(IllegalStateException.class);
    }
}
