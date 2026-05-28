package com.app.url_shortener.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class AliasTakenException extends RuntimeException {
    public AliasTakenException(String alias) {
        super("Alias '" + alias + "' is already taken. Please choose a different one.");
    }
}