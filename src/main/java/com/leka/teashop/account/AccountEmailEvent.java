package com.leka.teashop.account;

/**
 * Account e-mails to send once the current transaction commits.
 */
public sealed interface AccountEmailEvent {

    Long userId();

    /** Registration (renewal = false) or a re-sent verification link (renewal = true). */
    record VerificationRequested(Long userId, boolean renewal) implements AccountEmailEvent {
    }

    record PasswordResetRequested(Long userId) implements AccountEmailEvent {
    }
}
