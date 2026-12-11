package com.vaultvision.service;

import java.util.List;

/** One or more fields failed validation; the form should be shown again. */
public class ValidationException extends BankException {

    private static final long serialVersionUID = 1L;

    private final transient List<String> errors;

    public ValidationException(List<String> errors) {
        super(String.join("\n", errors), false);
        this.errors = List.copyOf(errors);
    }

    public ValidationException(String error) {
        this(List.of(error));
    }

    public List<String> getErrors() {
        return errors;
    }
}
