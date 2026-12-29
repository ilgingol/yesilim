package com.yesilim.agent.run;

/** Sınanan uygulamaya ulaşılamadı ya da test hesapları hazırlanamadı; ajan sonuç üretemez. */
public class AppUnavailableException extends RuntimeException {

    public AppUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public AppUnavailableException(String message) {
        super(message);
    }
}
