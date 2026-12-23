package com.yesilim.web;

import com.yesilim.advice.QuestionStateException;
import com.yesilim.catalog.InvalidFieldException;
import com.yesilim.catalog.SpeciesInUseException;
import com.yesilim.user.EmailAlreadyUsedException;
import com.yesilim.weather.ExternalServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * API hatalarını RFC 7807 "Problem Details" biçiminde döndürür (application/problem+json).
 * Yalnızca REST controller'lara uygulanır.
 */
@RestControllerAdvice(annotations = RestController.class)
public class ApiExceptionHandler {

    @ExceptionHandler(NoSuchElementException.class)
    public ProblemDetail notFound(NoSuchElementException e) {
        return problem(HttpStatus.NOT_FOUND, "Kayıt bulunamadı", e.getMessage());
    }

    @ExceptionHandler(EmailAlreadyUsedException.class)
    public ProblemDetail emailAlreadyUsed(EmailAlreadyUsedException e) {
        return problem(HttpStatus.CONFLICT, "E-posta zaten kayıtlı", e.getMessage());
    }

    @ExceptionHandler(SpeciesInUseException.class)
    public ProblemDetail speciesInUse(SpeciesInUseException e) {
        return problem(HttpStatus.CONFLICT, "Tür kullanımda", e.getMessage());
    }

    @ExceptionHandler(QuestionStateException.class)
    public ProblemDetail questionState(QuestionStateException e) {
        return problem(HttpStatus.CONFLICT, "İşlem yapılamadı", e.getMessage());
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ProblemDetail badCredentials(BadCredentialsException e) {
        return problem(HttpStatus.UNAUTHORIZED, "Giriş başarısız", e.getMessage());
    }

    @ExceptionHandler(ExternalServiceException.class)
    public ProblemDetail externalService(ExternalServiceException e) {
        // İç hata ayrıntısı (adres, istisna) istemciye gönderilmez; yalnızca hangi servisin kullanılamadığı söylenir.
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Dış servis kullanılamıyor",
                e.getService() + " şu anda yanıt vermiyor, lütfen daha sonra tekrar deneyin");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail validation(MethodArgumentNotValidException e) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Geçersiz istek", "Bazı alanlar hatalı");
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(InvalidFieldException.class)
    public ProblemDetail invalidField(InvalidFieldException e) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Geçersiz istek", "Bazı alanlar hatalı");
        problem.setProperty("errors", Map.of(e.getField(), e.getMessage()));
        return problem;
    }

    /** Sunucunun çok parçalı istek sınırı (application.properties) aşıldığında. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail uploadTooLarge(MaxUploadSizeExceededException e) {
        return problem(HttpStatus.PAYLOAD_TOO_LARGE, "Dosya çok büyük", "Fotoğraf en fazla 2 MB olabilir");
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ProblemDetail missingPart(MissingServletRequestPartException e) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Geçersiz istek", "Bazı alanlar hatalı");
        problem.setProperty("errors", Map.of(e.getRequestPartName(), "Dosya seçilmedi"));
        return problem;
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
