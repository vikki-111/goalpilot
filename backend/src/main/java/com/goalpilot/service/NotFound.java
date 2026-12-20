package com.goalpilot.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** One 404 constructor instead of a copy-pasted private helper in every service. */
public final class NotFound {

    private NotFound() {}

    public static ResponseStatusException of(String what) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " not found");
    }
}
