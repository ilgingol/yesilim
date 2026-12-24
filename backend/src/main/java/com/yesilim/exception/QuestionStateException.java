package com.yesilim.exception;

/** Sorunun durumu istenen işleme uygun değil (ör. zaten yanıtlanmış). API'de 409 olarak döner. */
public class QuestionStateException extends RuntimeException {

    public QuestionStateException(String message) {
        super(message);
    }
}
