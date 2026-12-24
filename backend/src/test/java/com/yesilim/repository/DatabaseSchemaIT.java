package com.yesilim.repository;

import com.yesilim.testsupport.TestDatabase;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.Arrays;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Veritabanı şemasının gerçek PostgreSQL'de doğrulanması.
 * <p>
 * Flyway migration'larının hepsi üretimdeki veritabanı motorunda (PostgreSQL 17) eksiksiz uygulanır ve
 * Hibernate şemayı entity'lerle uyumlu bulur (ddl-auto=validate; uyumsuzlukta bağlam hiç açılmaz).
 * Veritabanı kuralları (CHECK, UNIQUE, yabancı anahtar) uygulamanın doğrulamasından bağımsız olarak
 * doğrudan SQL ile sınanır: uygulamada bir doğrulama atlansa bile hatalı veri tabloya giremez.
 * Her test bir işlem içinde çalışır ve sonunda geri alınır; diğer testlerin verisine dokunmaz.
 */
@SpringBootTest
@Transactional
class DatabaseSchemaIT {

    /** V6 (32 tür) + V13 (87 tür). Bahçıvanın eklediği türler 1000'den başlar. */
    private static final int SEEDED_SPECIES = 119;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry);
    }

    @Autowired
    private Flyway flyway;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void runsOnPostgreSql17LikeProduction() {
        Integer majorVersion = jdbc.queryForObject("SELECT current_setting('server_version_num')::int / 10000", Integer.class);

        assertThat(majorVersion).isEqualTo(17);
    }

    @Test
    void appliesEveryMigrationFileSuccessfully() throws IOException {
        Resource[] files = new PathMatchingResourcePatternResolver().getResources("classpath:db/migration/V*__*.sql");
        int latestVersion = Arrays.stream(files)
                .map(Resource::getFilename)
                .filter(Objects::nonNull)
                .mapToInt(name -> Integer.parseInt(name.substring(1, name.indexOf("__"))))
                .max().orElseThrow();

        MigrationInfo[] applied = flyway.info().applied();

        assertThat(files).isNotEmpty();
        assertThat(applied).hasSize(files.length)
                .allSatisfy(migration -> assertThat(migration.getState()).isEqualTo(MigrationState.SUCCESS));
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo(String.valueOf(latestVersion));
    }

    @Test
    void seedsTheWholeCatalogWithUniqueSlugs() {
        Integer seeded = jdbc.queryForObject("SELECT COUNT(*) FROM plant_species WHERE id < 1000", Integer.class);
        Integer distinctSlugs = jdbc.queryForObject(
                "SELECT COUNT(DISTINCT slug) FROM plant_species WHERE id < 1000", Integer.class);
        Long sequenceStart = jdbc.queryForObject(
                "SELECT start_value FROM pg_sequences WHERE sequencename = 'plant_species_seq'", Long.class);

        assertThat(seeded).isEqualTo(SEEDED_SPECIES);
        assertThat(distinctSlugs).isEqualTo(SEEDED_SPECIES);
        assertThat(sequenceStart).isEqualTo(1000L);
    }

    @Test
    void rejectsWateringIntervalOutsideOneToSixtyDays() {
        long owner = insertUser("sinir@ornek.com", "USER");

        insertPlant(owner, 60);
        assertThatThrownBy(() -> insertPlant(owner, 61))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_plant_watering_interval");
    }

    @Test
    void rejectsSecondAccountWithSameEmail() {
        insertUser("ayni@ornek.com", "USER");

        assertThatThrownBy(() -> insertUser("ayni@ornek.com", "USER"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_app_user_email");
    }

    @Test
    void rejectsUnknownRole() {
        assertThatThrownBy(() -> insertUser("rol@ornek.com", "SUPERUSER"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_user_role");
    }

    @Test
    void allowsOnlyOneCareEventOfATypePerPlantPerDay() {
        long plant = insertPlant(insertUser("bakim@ornek.com", "USER"), 7);

        insertCareEvent(plant, "WATERED");
        insertCareEvent(plant, "FERTILIZED");
        assertThatThrownBy(() -> insertCareEvent(plant, "WATERED"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_care_event_per_day");
    }

    @Test
    void deletingUserDeletesTheirPlantsAndCareHistory() {
        long owner = insertUser("silinecek@ornek.com", "USER");
        long plant = insertPlant(owner, 7);
        insertCareEvent(plant, "WATERED");

        jdbc.update("DELETE FROM app_user WHERE id = ?", owner);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM plant WHERE owner_id = ?", Integer.class, owner)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM care_event WHERE plant_id = ?", Integer.class, plant)).isZero();
    }

    private long insertUser(String email, String role) {
        return Objects.requireNonNull(jdbc.queryForObject("""
                INSERT INTO app_user (email, password_hash, display_name, created_at, role)
                VALUES (?, 'ozet', 'Deneme', NOW(), ?) RETURNING id
                """, Long.class, email, role));
    }

    private void insertCareEvent(long plant, String type) {
        jdbc.update("INSERT INTO care_event (plant_id, type, occurred_on, created_at) VALUES (?, ?, DATE '2026-04-15', NOW())",
                plant, type);
    }

    private long insertPlant(long owner, int wateringIntervalDays) {
        return Objects.requireNonNull(jdbc.queryForObject("""
                INSERT INTO plant (name, watering_interval_days, last_watered, owner_id)
                VALUES ('Deneme', ?, DATE '2026-04-15', ?) RETURNING id
                """, Long.class, wateringIntervalDays, owner));
    }
}
