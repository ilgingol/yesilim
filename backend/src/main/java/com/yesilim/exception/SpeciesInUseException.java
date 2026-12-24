package com.yesilim.exception;

/** Kullanıcı bitkilerinin bağlı olduğu bir tür silinmek istendi. API'de 409 olarak döner. */
public class SpeciesInUseException extends RuntimeException {

    public SpeciesInUseException(long plantCount) {
        super("Bu türe bağlı " + plantCount + " bitki var; silmek yerine bilgilerini düzenleyin");
    }
}
