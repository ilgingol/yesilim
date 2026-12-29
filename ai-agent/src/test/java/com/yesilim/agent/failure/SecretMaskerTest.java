package com.yesilim.agent.failure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SecretMaskerTest {

    @Test
    void masksTheRealSecretValuesFromTheEnvironmentWhereverTheyAppear() {
        SecretMasker masker = SecretMasker.fromEnvironment(Map.of(
                "LLM_API_KEY", "anahtar-degeri-123", "DB_PASSWORD", "veritabani-sifresi", "PATH", "/usr/bin/gorunur"));

        String masked = masker.mask("bağlanılamadı (anahtar-degeri-123) kullanıcı=veritabani-sifresi; /usr/bin/gorunur");

        assertThat(masked).isEqualTo("bağlanılamadı (***) kullanıcı=***; /usr/bin/gorunur");
        assertThat(masker.count()).isEqualTo(2);
    }

    @Test
    void ignoresMissingAndTooShortSecretValuesSoOrdinaryWordsStayReadable() {
        SecretMasker masker = SecretMasker.fromEnvironment(Map.of("JWT_SECRET", "abc", "GH_TOKEN", "   "));

        assertThat(masker.mask("abc sırası")).isEqualTo("abc sırası");
        assertThat(masker.count()).isZero();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "password=hunter22 sonra             | password=*** sonra",
        "\"apiKey\": \"degerim99\"           | \"apiKey\": \"***\"",
        "GET /weather?q=Ankara&appid=1a2b3c4d | GET /weather?q=Ankara&appid=***",
        "client_secret: s3cr3tdeger         | client_secret: ***",
        "Authorization: Bearer abc.def.ghi123 | Authorization: Bearer ***",
        "jwt eyJhbGciOi.eyJzdWIiOi.c2lnbmF0dXJl | jwt ***",
        "anahtar gsk_ABCDEFGHIJKLMNOPQRST1234 | anahtar ***",
        "anahtar sk-proj-ABCDEFGHIJKLMNOPQRST | anahtar ***",
        "jeton ghp_ABCDEFGHIJKLMNOPQRSTUVWX   | jeton ***",
        "jdbc:postgresql://yesilim:gizli@db:5432/x | jdbc:postgresql://yesilim:***@db:5432/x"
    })
    void masksKnownSecretFormats(String text, String expected) {
        SecretMasker masker = new SecretMasker(List.of());

        assertThat(masker.mask(text)).isEqualTo(expected);
        assertThat(masker.count()).isEqualTo(1);
    }

    @Test
    void leavesOrdinaryLogLinesAlone() {
        SecretMasker masker = new SecretMasker(List.of());
        String line = "Tests run: 5, Failures: 0, Errors: 0 · token süresi doldu · http://localhost:8090/api/plants";

        assertThat(masker.mask(line)).isEqualTo(line);
        assertThat(masker.mask(null)).isEmpty();
        assertThat(masker.mask("")).isEmpty();
        assertThat(masker.count()).isZero();
    }

    @Test
    void aValueAlreadyMaskedIsNotCountedTwice() {
        SecretMasker masker = new SecretMasker(Arrays.asList("gizli-sifre", null));

        assertThat(masker.mask("postgresql://yesilim:gizli-sifre@db/x")).isEqualTo("postgresql://yesilim:***@db/x");
        assertThat(masker.count()).isEqualTo(1);
    }
}
