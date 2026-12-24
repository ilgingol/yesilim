package com.yesilim.client;

import com.github.tomakehurst.wiremock.client.MappingBuilder;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.jayway.jsonpath.JsonPath;
import com.yesilim.repository.PlantRepository;
import com.yesilim.repository.UserRepository;
import com.yesilim.testsupport.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.matching;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.serviceUnavailable;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Dış servislerle HTTP seviyesindeki entegrasyon (WireMock).
 * <p>
 * OpenWeatherMap, Open-Meteo ve şehir arama servisinin yerine, bilgisayarda gerçek HTTP konuşan sahte sunucular
 * çalışır. Uygulamanın tamamı (controller → servis → yedeğe geçiş ve önbellek → HTTP istemcisi) değişmeden
 * kullanılır; yalnızca servis adresleri bu sunuculara yönlendirilir. Böylece gerçek servislerde kendiliğinden
 * oluşturulamayan durumlar (çökme, yavaşlık, reddedilen anahtar, bozuk yanıt) internete çıkmadan ve her seferinde
 * aynı sonuçla sınanır. Örnek yanıtlar {@code src/test/resources/wiremock/__files} altında, gerçek servislerin
 * yanıt biçimindedir.
 * <p>
 * Uygulama tahminleri konum başına önbelleğe aldığından her test kendi konumunu kullanır.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(ExternalServicesIT.FixedClockConfig.class)
class ExternalServicesIT {

    /** Yalnızca bu testte geçerli, gerçek olmayan anahtar; isteklerde doğru gönderildiği doğrulanır. */
    private static final String API_KEY = "wiremock-test-anahtari";
    private static final String PASSWORD = "gizli-sifre-123";
    /** Örnek yanıtlardaki ilk gün. */
    private static final LocalDate TODAY = LocalDate.of(2026, 4, 15);
    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");

    @RegisterExtension
    static final WireMockExtension OPEN_WEATHER_MAP = server();
    @RegisterExtension
    static final WireMockExtension OPEN_METEO = server();
    @RegisterExtension
    static final WireMockExtension GEOCODING = server();

    private static WireMockExtension server() {
        return WireMockExtension.newInstance()
                .options(wireMockConfig().dynamicPort().usingFilesUnderClasspath("wiremock"))
                .build();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry);
        registry.add("yesilim.weather.openweathermap.base-url", OPEN_WEATHER_MAP::baseUrl);
        registry.add("yesilim.weather.openweathermap.api-key", () -> API_KEY);
        registry.add("yesilim.weather.open-meteo.base-url", OPEN_METEO::baseUrl);
        registry.add("yesilim.geocoding.base-url", GEOCODING::baseUrl);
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
    private MockMvc mvc;
    @Autowired
    private PlantRepository plantRepository;
    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void cleanDatabase() {
        plantRepository.deleteAll();
        userRepository.deleteAll();
    }

    // --- Hava tahmini: ana servis ve yedeğe geçiş ---

    @Test
    void forecastComesFromOpenWeatherMapWhenItIsHealthy() throws Exception {
        String token = userAt(36.10);
        OPEN_WEATHER_MAP.stubFor(owmForecast().willReturn(okJsonFile("openweathermap-forecast.json")));

        mvc.perform(withToken(apiGet("/api/me/forecast"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                // 3 saatlik kayıtlar yerel güne göre toplanır: en yüksek 21.4 °C, yağış 0.4 + 1.1 mm, rüzgâr 4 m/sn
                .andExpect(jsonPath("$[0].date").value("2026-04-15"))
                .andExpect(jsonPath("$[0].maxTemperature").value(21.4))
                .andExpect(jsonPath("$[0].minTemperature").value(12.0))
                .andExpect(jsonPath("$[0].precipitationMm").value(1.5))
                .andExpect(jsonPath("$[0].maxWindKmh").value(14.4));

        OPEN_WEATHER_MAP.verify(1, getRequestedFor(urlPathEqualTo("/data/2.5/forecast"))
                .withQueryParam("lat", equalTo("36.1"))
                .withQueryParam("lon", equalTo("32.85"))
                .withQueryParam("units", equalTo("metric"))
                .withQueryParam("appid", equalTo(API_KEY)));
        OPEN_METEO.verify(0, getRequestedFor(urlPathEqualTo("/v1/forecast")));
    }

    @Test
    void forecastFallsBackToOpenMeteoWhenMainServiceFails() throws Exception {
        String token = userAt(36.20);
        OPEN_WEATHER_MAP.stubFor(owmForecast().willReturn(aResponse().withStatus(500)));
        OPEN_METEO.stubFor(openMeteoForecast().willReturn(okJsonFile("open-meteo-forecast.json")));

        expectOpenMeteoForecast(token);
        OPEN_WEATHER_MAP.verify(1, getRequestedFor(urlPathEqualTo("/data/2.5/forecast")));
        OPEN_METEO.verify(1, getRequestedFor(urlPathEqualTo("/v1/forecast"))
                .withQueryParam("latitude", equalTo("36.2"))
                .withQueryParam("forecast_days", equalTo("7")));
    }

    @Test
    void forecastFallsBackWhenApiKeyIsRejected() throws Exception {
        String token = userAt(36.30);
        OPEN_WEATHER_MAP.stubFor(owmForecast().willReturn(aResponse().withStatus(401)
                .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .withBody("{\"cod\": 401, \"message\": \"Invalid API key\"}")));
        OPEN_METEO.stubFor(openMeteoForecast().willReturn(okJsonFile("open-meteo-forecast.json")));

        expectOpenMeteoForecast(token);
    }

    @Test
    void forecastFallsBackWhenMainServiceIsTooSlow() throws Exception {
        String token = userAt(36.40);
        // Okuma zaman aşımı 5 sn: ana servis yanıt vermeden yedeğe geçilir; kullanıcı sonsuza dek beklemez.
        OPEN_WEATHER_MAP.stubFor(owmForecast().willReturn(okJsonFile("openweathermap-forecast.json").withFixedDelay(6_000)));
        OPEN_METEO.stubFor(openMeteoForecast().willReturn(okJsonFile("open-meteo-forecast.json")));

        expectOpenMeteoForecast(token);
    }

    @Test
    void forecastFallsBackWhenMainServiceReturnsUnusableResponse() throws Exception {
        String token = userAt(36.50);
        // Ör. bir ağ geçidinin JSON yerine döndürdüğü HTML hata sayfası
        OPEN_WEATHER_MAP.stubFor(owmForecast().willReturn(aResponse().withStatus(200)
                .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                .withBody("<html><body>Bakım çalışması</body></html>")));
        OPEN_METEO.stubFor(openMeteoForecast().willReturn(okJsonFile("open-meteo-forecast.json")));

        expectOpenMeteoForecast(token);
    }

    @Test
    void appKeepsWorkingWithoutWeatherWhenAllServicesAreDown() throws Exception {
        String token = userAt(36.60);
        OPEN_WEATHER_MAP.stubFor(get(urlPathEqualTo("/data/2.5/forecast")).willReturn(serviceUnavailable()));
        OPEN_WEATHER_MAP.stubFor(get(urlPathEqualTo("/data/2.5/weather")).willReturn(serviceUnavailable()));
        OPEN_METEO.stubFor(get(urlPathEqualTo("/v1/forecast")).willReturn(serviceUnavailable()));

        mvc.perform(withToken(apiGet("/api/me/forecast"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(withToken(apiGet("/api/today"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.current").value(nullValue()))
                .andExpect(jsonPath("$.forecast", hasSize(0)));
    }

    @Test
    void forecastIsCachedPerLocation() throws Exception {
        String token = userAt(36.70);
        OPEN_WEATHER_MAP.stubFor(owmForecast().willReturn(okJsonFile("openweathermap-forecast.json")));
        MockHttpServletRequestBuilder forecast =
                withToken(apiGet("/api/me/forecast"), token);

        mvc.perform(forecast).andExpect(status().isOk());
        mvc.perform(forecast).andExpect(status().isOk()).andExpect(jsonPath("$[0].maxTemperature").value(21.4));

        OPEN_WEATHER_MAP.verify(1, getRequestedFor(urlPathEqualTo("/data/2.5/forecast")));
    }

    // --- Anlık hava ("Bugün" paneli) ---

    @Test
    void currentWeatherComesFromMainServiceAndShowsItsSource() throws Exception {
        String token = userAt(36.80);
        OPEN_WEATHER_MAP.stubFor(owmForecast().willReturn(okJsonFile("openweathermap-forecast.json")));
        OPEN_WEATHER_MAP.stubFor(get(urlPathEqualTo("/data/2.5/weather")).withQueryParam("appid", equalTo(API_KEY))
                .willReturn(okJsonFile("openweathermap-current.json")));

        mvc.perform(withToken(apiGet("/api/today"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.current.temperature").value(18.6))
                .andExpect(jsonPath("$.current.feelsLike").value(17.9))
                .andExpect(jsonPath("$.current.windKmh").value(12.6))
                .andExpect(jsonPath("$.current.source").value("OpenWeatherMap"))
                .andExpect(jsonPath("$.weather.maxTemperature").value(21.4));
    }

    @Test
    void currentWeatherFallsBackToOpenMeteoAndShowsItsSource() throws Exception {
        String token = userAt(36.90);
        OPEN_WEATHER_MAP.stubFor(get(urlPathEqualTo("/data/2.5/forecast")).willReturn(serviceUnavailable()));
        OPEN_WEATHER_MAP.stubFor(get(urlPathEqualTo("/data/2.5/weather")).willReturn(serviceUnavailable()));
        OPEN_METEO.stubFor(openMeteoForecast().willReturn(okJsonFile("open-meteo-forecast.json")));
        OPEN_METEO.stubFor(get(urlPathEqualTo("/v1/forecast")).withQueryParam("current", matching(".+"))
                .willReturn(okJsonFile("open-meteo-current.json")));

        mvc.perform(withToken(apiGet("/api/today"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.current.temperature").value(17.3))
                .andExpect(jsonPath("$.current.source").value("Open-Meteo"))
                .andExpect(jsonPath("$.weather.maxTemperature").value(19.8));
    }

    // --- Şehir arama ---

    @Test
    void citySearchSendsTurkishQueryAndReturnsResults() throws Exception {
        String token = userAt(37.10);
        GEOCODING.stubFor(get(urlPathEqualTo("/v1/search"))
                .withQueryParam("name", equalTo("Eskişehir"))
                .withQueryParam("language", equalTo("tr"))
                .withQueryParam("count", equalTo("5"))
                .willReturn(okJsonFile("geocoding-search.json")));

        mvc.perform(withToken(apiGet("/api/cities"), token).param("query", "Eskişehir"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Eskişehir"))
                .andExpect(jsonPath("$[0].region").value("Eskişehir"))
                .andExpect(jsonPath("$[0].country").value("Türkiye"))
                .andExpect(jsonPath("$[0].latitude").value(39.77667));
    }

    @Test
    void citySearchReportsUnavailableServiceWithoutLeakingDetails() throws Exception {
        String token = userAt(37.20);
        GEOCODING.stubFor(get(urlPathEqualTo("/v1/search")).willReturn(serviceUnavailable()));

        mvc.perform(withToken(apiGet("/api/cities"), token).param("query", "Ankara"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("Dış servis kullanılamıyor"))
                .andExpect(jsonPath("$.detail").value(containsString("Open-Meteo Geocoding")))
                .andExpect(jsonPath("$.detail").value(not(containsString(GEOCODING.baseUrl()))));
    }

    // --- Yardımcılar ---

    private static MappingBuilder owmForecast() {
        return get(urlPathEqualTo("/data/2.5/forecast")).withQueryParam("appid", equalTo(API_KEY));
    }

    private static MappingBuilder openMeteoForecast() {
        return get(urlPathEqualTo("/v1/forecast")).withQueryParam("daily", matching(".+"));
    }

    private static ResponseDefinitionBuilder okJsonFile(String file) {
        return okJson(null).withBodyFile(file);
    }

    /** Open-Meteo örnek yanıtındaki değerler; OpenWeatherMap'inkilerden farklıdır, kaynağı ayırt ettirir. */
    private void expectOpenMeteoForecast(String token) throws Exception {
        mvc.perform(withToken(apiGet("/api/me/forecast"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].maxTemperature").value(19.8))
                .andExpect(jsonPath("$[1].precipitationMm").value(3.2));
    }

    /** Yeni bir kullanıcı oluşturur, verilen enlemde (boylam 32.85) bir konum seçer ve token'ını döndürür. */
    private String userAt(double latitude) throws Exception {
        String email = String.format(Locale.ROOT, "hava-%.2f@ornek.com", latitude);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s", "displayName": "Hava Testi"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated());
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");
        mvc.perform(withToken(put("/api/me/location"), token).contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(Locale.ROOT,
                                "{\"cityName\": \"Deneme\", \"latitude\": %.2f, \"longitude\": 32.85}", latitude)))
                .andExpect(status().isOk());
        return token;
    }

    /** Uygulamaya GET isteği (WireMock'un {@code get} eşleştiricisiyle karışmaması için ayrı ad). */
    private static MockHttpServletRequestBuilder apiGet(String path) {
        return MockMvcRequestBuilders.get(path);
    }

    private static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }
}
