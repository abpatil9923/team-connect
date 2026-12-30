package com.cdac.teamconnect.exception;

import org.springframework.http.HttpStatus;

/** Register: the email is already taken (409). */
public class EmailAlreadyExistsException extends ApiException {
    public EmailAlreadyExistsException() {
        super(HttpStatus.CONFLICT, "Email is already registered");
    }
}