package com.yesilim.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityProblemHandlerTest {

    private final ObjectMapper json = new ObjectMapper();
    private final SecurityProblemHandler handler = new SecurityProblemHandler(json);
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/plants");
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    private JsonNode body() throws Exception {
        assertThat(response.getContentType()).startsWith("application/problem+json");
        assertThat(response.getCharacterEncoding()).isEqualTo("UTF-8");
        return json.readTree(response.getContentAsString());
    }

    @Test
    void missingTokenAsksToLogIn() throws Exception {
        handler.commence(request, response, new InsufficientAuthenticationException("Full authentication is required"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        JsonNode body = body();
        assertThat(body.path("status").asInt()).isEqualTo(401);
        assertThat(body.path("title").asText()).isEqualTo("Giriş gerekli");
        assertThat(body.path("instance").asText()).isEqualTo("/api/plants");
    }

    @Test
    void invalidTokenDoesNotRevealWhyInBody() throws Exception {
        handler.commence(request, response, new InvalidBearerTokenException("Jwt expired at 2026-12-24T09:00:00Z"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Bearer error=\"invalid_token\"");
        JsonNode body = body();
        assertThat(body.path("title").asText()).isEqualTo("Oturum geçersiz");
        assertThat(body.toString()).doesNotContain("Jwt", "expired");
    }

    @Test
    void forbiddenRoleGetsTurkishProblem() throws Exception {
        handler.handle(request, response, new AccessDeniedException("Access Denied"));

        assertThat(response.getStatus()).isEqualTo(403);
        JsonNode body = body();
        assertThat(body.path("status").asInt()).isEqualTo(403);
        assertThat(body.path("title").asText()).isEqualTo("Yetki yok");
        assertThat(body.path("detail").asText()).isEqualTo("Hesabınızın bu işlem için yetkisi yok");
        assertThat(body.toString()).doesNotContain("Access Denied");
    }
}
