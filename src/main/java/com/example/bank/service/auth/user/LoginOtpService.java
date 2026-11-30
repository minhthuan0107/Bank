package com.example.bank.service.auth.user;

import com.example.bank.dto.response.otp.OtpEnqueuedResponse;

/** One-time codes for the user sign-in. Callers must have verified the password first. */
public interface LoginOtpService {

    /** Creates a new code and emails it. Rate limited per user and per IP. */
    OtpEnqueuedResponse send(Long userId, String email, String ip);

    /** Accepts the code once; throws if it is wrong, expired or guessed too often. */
    void consume(Long userId, String otp);
}
