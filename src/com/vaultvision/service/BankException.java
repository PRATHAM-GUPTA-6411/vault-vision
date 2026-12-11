package com.vaultvision.service;

/** An error whose message is safe and meaningful to show to the user. */
public class BankException extends Exception {

    private static final long serialVersionUID = 1L;

    private final boolean endsFlow;

    public BankException(String message) {
        this(message, true);
    }

    public BankException(String message, boolean endsFlow) {
        super(message);
        this.endsFlow = endsFlow;
    }

    /** False when the user should be allowed to try again (e.g. a wrong PIN with attempts left). */
    public boolean endsFlow() {
        return endsFlow;
    }
}
