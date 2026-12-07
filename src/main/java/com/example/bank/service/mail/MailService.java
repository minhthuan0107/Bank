package com.example.bank.service.mail;

import com.example.bank.event.DepositOrderCreatedEvent;
import com.example.bank.event.UserSignedUpEvent;
import com.example.bank.event.WithdrawOrderPendingAdminEvent;

public interface MailService {

    void sendOtp(String email, String otp);

    void sendDepositOrderCreatedToAdmin(String adminEmail, DepositOrderCreatedEvent event);


    void sendWithdrawOrderPendingAdminToAdmin(
            String adminEmail,
            WithdrawOrderPendingAdminEvent event
    );

    void sendUserSignedUpToAdmin(String adminEmail, UserSignedUpEvent event);

    /** One-time code for a card payment, sent to the user who owns the card. */
    void sendCardAuthorizationCode(String email, String cardName, String lastFour, String code, java.time.Instant expiresAt);
}
