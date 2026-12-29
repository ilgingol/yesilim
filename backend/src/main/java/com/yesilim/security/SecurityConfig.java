package com.yesilim.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yesilim.model.Role;
import com.yesilim.repository.UserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

/**
 * İki güvenlik zinciri:
 * <ol>
 *   <li><b>/api/**</b> – durumsuz (stateless): her istek "Authorization: Bearer &lt;JWT&gt;" taşır.
 *       Oturum çerezi kullanılmadığı için CSRF koruması gerekmez; token'sız istek 401 alır.</li>
 *   <li><b>Arayüz</b> – React uygulamasının dosyaları (HTML, JS, CSS) herkese açıktır; veriye erişim
 *       yalnızca API üzerinden ve token ile olur. Sıkı bir Content-Security-Policy, sayfaya yalnızca
 *       uygulamanın kendi betiklerinin yüklenmesine izin verir.</li>
 * </ol>
 * <p>Roller birbirinden tamamen ayrıdır ve {@link RoleAccess} ile denetlenir: {@code /api/admin/**} yalnızca yönetici,
 * {@code /api/gardener/**} (sorular) ve {@code /api/catalog/**} (katalog düzenleme) yalnızca bahçıvan içindir.
 * Bitkiler, Bugün paneli, takvim, istatistik, konum ve "Bahçıvana sor" ise yalnızca Kullanıcı rolüne açıktır;
 * yönetici ve bahçıvan hesapları bitki tutmaz. Tüm rollere açık olanlar: oturumdaki kullanıcı bilgisi
 * ({@code /api/auth/me}) ve kataloğu okumak ({@code GET /api/species}). Token'sız istek 401, yetkisi olmayan
 * kullanıcı 403 alır; ikisi de diğer API hataları gibi Türkçe RFC 7807 gövdesiyle döner ({@link SecurityProblemHandler}).</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    static final String CONTENT_SECURITY_POLICY = String.join("; ",
            "default-src 'self'",
            "script-src 'self'",
            "style-src 'self'",
            "img-src 'self' data: blob:",
            "connect-src 'self'",
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self'",
            "frame-ancestors 'none'");

    @Bean
    @Order(1)
    SecurityFilterChain apiSecurity(HttpSecurity http, UserRepository userRepository, ObjectMapper objectMapper)
            throws Exception {
        SecurityProblemHandler problems = new SecurityProblemHandler(objectMapper);
        http.securityMatcher("/api/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers("/api/admin/**").access(new RoleAccess(userRepository, Role.ADMIN))
                        .requestMatchers("/api/gardener/**").access(new RoleAccess(userRepository, Role.GARDENER))
                        .requestMatchers("/api/catalog/**").access(new RoleAccess(userRepository, Role.GARDENER))
                        .requestMatchers(HttpMethod.GET, "/api/auth/me", "/api/species").authenticated()
                        // Ad ve şifre her rolün kendi hesabıdır; konum ve hava tahmini ise bitki bakımına ait
                        // olduğundan Kullanıcı'ya özeldir.
                        .requestMatchers(HttpMethod.PUT, "/api/me/name", "/api/me/password").authenticated()
                        // Geri kalan her şey (bitkiler, bugün, takvim, istatistik, konum, sorular) yalnızca
                        // Kullanıcı rolü içindir.
                        .anyRequest().access(new RoleAccess(userRepository, Role.USER)))
                // 401 ve 403 de diğer API hataları gibi Türkçe RFC 7807 yanıtı alır
                .exceptionHandling(errors -> errors.authenticationEntryPoint(problems).accessDeniedHandler(problems))
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(problems).accessDeniedHandler(problems));
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain frontendSecurity(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
