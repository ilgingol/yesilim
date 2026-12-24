package com.yesilim.testsupport;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Entegrasyon testlerinin veritabanı: Docker'da çalışan gerçek bir PostgreSQL (Testcontainers).
 * <p>
 * İmaj, yerel geliştirme veritabanıyla (docker-compose.yml) aynıdır; böylece testler üretimdeki veritabanı
 * motorunda, aynı Flyway migration'larıyla çalışır. Konteyner ilk kullanımda bir kez açılır ve tüm test
 * sınıfları tarafından paylaşılır; test süreci bitince Testcontainers onu kendiliğinden kaldırır. Testlerin
 * çalışması için Docker'ın açık olması yeterlidir; elle kurulum veya şifre gerekmez.
 */
public final class TestDatabase {

    /** docker-compose.yml ile aynı imaj. */
    public static final DockerImageName IMAGE = DockerImageName.parse("postgres:17-alpine");

    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(IMAGE)
            .withDatabaseName("yesilim")
            .withUsername("yesilim")
            .withPassword("yesilim");

    private TestDatabase() {
    }

    /** Konteyneri (gerekirse) başlatır ve Spring'in veritabanı bağlantı ayarlarını ona yönlendirir. */
    public static void register(DynamicPropertyRegistry registry) {
        start();
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    private static synchronized void start() {
        if (!POSTGRES.isRunning()) {
            POSTGRES.start();
        }
    }
}
