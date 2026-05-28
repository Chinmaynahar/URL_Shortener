package com.app.url_shortener.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidAliasException extends RuntimeException {
    public InvalidAliasException(String alias) {
        super("Alias '" + alias + "' is invalid. Use 4–20 alphanumeric characters or hyphens, and avoid reserved words.");
    }
}