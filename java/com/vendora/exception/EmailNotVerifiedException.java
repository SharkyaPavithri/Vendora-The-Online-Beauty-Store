package com.vendora.exception;

public class EmailNotVerifiedException extends RuntimeException {

    private final String email;

    public EmailNotVerifiedException(String email) {
        super("Confirm your email before signing in.");
        this.email = email;
    }

    public String getEmail() {
        return email;
    }
}
