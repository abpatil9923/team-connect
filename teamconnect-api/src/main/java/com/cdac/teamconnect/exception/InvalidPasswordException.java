package com.cdac.teamconnect.exception;

import org.springframework.http.HttpStatus;

/** Register: the password cannot be used, for example it is too long for BCrypt (400). */
public class InvalidPasswordException extends ApiException {
    public InvalidPasswordException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
