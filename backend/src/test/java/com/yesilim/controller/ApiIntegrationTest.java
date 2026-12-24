package com.yesilim.controller;

import com.jayway.jsonpath.JsonPath;
import com.yesilim.client.CitySearchClient;
import com.yesilim.repository.PlantRepository;
import com.yesilim.repository.UserRepository;
import com.yesilim.security.LoginAttemptGuard;
import com.yesilim.service.WeatherService;
import com.yesilim.testsupport.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Entegrasyon testleri için ortak temel: gerçek Spring bağlamı, güvenlik zinciri ve
 * Flyway ile kurulan gerçek PostgreSQL ({@link TestDatabase}) birlikte çalışır.
 * Yalnızca dış servisler (hava durumu, şehir arama) sahtedir.
 * Tüm alt sınıflar aynı yapılandırmayı paylaştığından Spring bağlamı bir kez oluşturulur.
 * Uygulamanın saati {@link #TODAY} tarihine sabitlenir; böylece sonuçlar testin çalıştığı güne ve mevsime bağlı olmaz.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(ApiIntegrationTest.FixedClockConfig.class)
abstract class ApiIntegrationTest {

    protected static final String PASSWORD = "gizli-sifre-123";

    /** Testlerdeki "bugün": bir ilkbahar günü, mevsim sulama aralığını değiştirmez. */
    protected static final LocalDate TODAY = LocalDate.of(2026, 4, 15);
    protected static final ZoneId ZONE = ZoneId.systemDefault();

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry);
    }

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(TODAY.atTime(9, 0).atZone(ZONE).toInstant(), ZONE);
        }
    }

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected PlantRepository plantRepository;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    private LoginAttemptGuard loginAttemptGuard;

    @MockitoBean
    protected WeatherService weatherService;
    @MockitoBean
    protected CitySearchClient citySearchClient;

    @BeforeEach
    void resetState() {
        plantRepository.deleteAll();
        userRepository.deleteAll();
        // Saat sabit olduğundan kilit kendiliğinden açılmaz; bağlam testler arasında paylaşıldığı için sayaçlar sıfırlanır.
        loginAttemptGuard.reset();
        when(weatherService.getForecast(any())).thenReturn(List.of());
    }

    protected static String json(String template, Object... args) {
        return template.formatted(args);
    }

    protected void register(String email, String displayName) throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email": "%s", "password": "%s", "displayName": "%s"}
                                """, email, PASSWORD, displayName)))
                .andExpect(status().isCreated());
    }

    /** API üzerinden giriş yapar ve erişim token'ını döndürür. */
    protected String login(String email) throws Exception {
        String body = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email": "%s", "password": "%s"}
                                """, email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    /** Yeni bir kullanıcı oluşturup giriş yapar. */
    protected String registerAndLogin(String email, String displayName) throws Exception {
        register(email, displayName);
        return login(email);
    }

    protected static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }
}
