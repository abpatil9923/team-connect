package com.cdac.teamconnect.exception;

import org.springframework.http.HttpStatus;

/** Login: wrong email, wrong password or inactive account (401). One message for all, on purpose. */
public class InvalidCredentialsException extends ApiException {
    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "Invalid email or password");
    }
}
