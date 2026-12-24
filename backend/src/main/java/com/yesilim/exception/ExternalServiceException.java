package com.yesilim.exception;

/** Bir dış servise (hava durumu, şehir arama) ulaşılamadığında veya kullanılamaz yanıt döndüğünde fırlatılır. */
public class ExternalServiceException extends RuntimeException {

    private final String service;

    public ExternalServiceException(String service, String message, Throwable cause) {
        super(service + ": " + message, cause);
        this.service = service;
    }

    public ExternalServiceException(String service, String message) {
        this(service, message, null);
    }

    public String getService() {
        return service;
    }
}
