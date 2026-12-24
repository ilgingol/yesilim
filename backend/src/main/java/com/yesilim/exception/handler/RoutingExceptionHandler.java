package com.yesilim.exception.handler;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Hiçbir controller'a ulaşmayan istekler: olmayan bir adres (404) veya adresin desteklemediği metot (405).
 * Bu hatalar controller seçilmeden önce oluştuğu için {@link ApiExceptionHandler} onları göremez; burada da
 * diğer hatalar gibi Türkçe RFC 7807 yanıtına çevrilir. Spring'in varsayılan İngilizce gövdesi dönmez.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class RoutingExceptionHandler {

    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail notFound(HttpServletRequest request) {
        return ApiExceptionHandler.problem(HttpStatus.NOT_FOUND, "Adres bulunamadı",
                "Böyle bir adres yok: " + request.getRequestURI());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> methodNotAllowed(HttpRequestMethodNotSupportedException e, HttpServletRequest request) {
        ProblemDetail body = ApiExceptionHandler.problem(HttpStatus.METHOD_NOT_ALLOWED, "Desteklenmeyen metot",
                request.getMethod() + " bu adreste kullanılamaz");
        ResponseEntity.BodyBuilder response = ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED);
        if (e.getSupportedHttpMethods() != null && !e.getSupportedHttpMethods().isEmpty()) {
            response.header(HttpHeaders.ALLOW, e.getSupportedHttpMethods().stream()
                    .map(Object::toString).sorted().reduce((a, b) -> a + ", " + b).orElse(""));
        }
        return response.body(body);
    }
}
