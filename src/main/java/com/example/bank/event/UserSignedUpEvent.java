package com.example.bank.event;

import java.time.Instant;

// Published when a user account is created; handled after the signup transaction commits.
public record UserSignedUpEvent(
        Long userId,
        String username,
        String email,
        Instant signedUpAt
) {
}
