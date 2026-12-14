package com.wodtracker.users.service;

/** Published when an unverified athlete asks for a new verification link; the e-mail is sent after the commit. */
public record VerificationLinkResentEvent(Long userId, String email, String name, String verificationToken) {

    @Override
    public String toString() {
        return "VerificationLinkResentEvent[userId=" + userId + "]";
    }
}
