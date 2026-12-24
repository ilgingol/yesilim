package com.yesilim.exception;

/** Aynı e-posta adresiyle ikinci bir kayıt denendiğinde fırlatılır. */
public class EmailAlreadyUsedException extends RuntimeException {

    public EmailAlreadyUsedException(String email) {
        super("Bu e-posta adresi zaten kayıtlı: " + email);
    }
}
