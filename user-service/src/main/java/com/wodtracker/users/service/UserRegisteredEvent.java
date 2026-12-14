package com.wodtracker.users.service;

/**
 * Published when an athlete signs up; the welcome e-mail with the verification link is sent once the transaction
 * commits. The token only travels to that e-mail.
 */
public record UserRegisteredEvent(Long userId, String email, String name, String verificationToken) {

    @Override
    public String toString() {
        return "UserRegisteredEvent[userId=" + userId + "]";
    }
}
