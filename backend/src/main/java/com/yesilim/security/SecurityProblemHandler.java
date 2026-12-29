package com.yesilim.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

/**
 * Token'sız ya da geçersiz token'lı istekler (401) ve rolün yetkisi olmayan istekler (403) için, API'nin diğer
 * hatalarıyla aynı biçimde Türkçe RFC 7807 yanıtı yazar.
 * <p>
 * Bu iki durum Spring Security filtrelerinde, controller'a ulaşmadan oluşur; {@code ApiExceptionHandler} onları göremez.
 * Önceden yanıtın gövdesi boştu. AI test ajanı bunu belgeyle ("hatalar RFC 7807 biçiminde, Türkçe döner") uyuşmayan bir
 * durum olarak raporladı.
 * <p>
 * 401'de RFC 6750'nin {@code WWW-Authenticate: Bearer} başlığı olduğu gibi korunur. Gövdeye ise token'ın neden geçersiz
 * sayıldığı (süresi dolmuş, imza tutmuyor) yazılmaz; yalnızca tekrar giriş yapılması gerektiği söylenir.
 */
public class SecurityProblemHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final BearerTokenAuthenticationEntryPoint bearer = new BearerTokenAuthenticationEntryPoint();
    private final ObjectMapper objectMapper;

    public SecurityProblemHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        bearer.commence(request, response, e);
        if (e instanceof InvalidBearerTokenException) {
            write(request, response, HttpStatus.UNAUTHORIZED, "Oturum geçersiz",
                    "Oturumunuzun süresi dolmuş ya da geçersiz; lütfen tekrar giriş yapın");
        } else {
            write(request, response, HttpStatus.UNAUTHORIZED, "Giriş gerekli", "Bu işlem için giriş yapmalısınız");
        }
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
            throws IOException {
        write(request, response, HttpStatus.FORBIDDEN, "Yetki yok", "Hesabınızın bu işlem için yetkisi yok");
    }

    private void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String title,
                       String detail) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
