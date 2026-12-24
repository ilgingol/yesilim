package com.yesilim.exception;

/** Tek bir alanın değeri geçersiz (ör. katalogda olmayan tür). API'de alan hatasıyla 400 olarak döner. */
public class InvalidFieldException extends RuntimeException {

    private final String field;

    public InvalidFieldException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
