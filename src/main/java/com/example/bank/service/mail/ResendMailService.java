package com.example.bank.service.mail;

import com.example.bank.event.DepositOrderCreatedEvent;
import com.example.bank.event.UserSignedUpEvent;
import com.example.bank.event.WithdrawOrderPendingAdminEvent;
import com.resend.Resend;
import com.resend.core.exception.ResendException;
import com.resend.services.emails.model.CreateEmailOptions;
import com.resend.services.emails.model.CreateEmailResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ResendMailService implements MailService {

    private final Resend resend;

    @Value("${resend.from.email}")
    private String fromEmail;

    @Value("${resend.from.name}")
    private String fromName;

    @Override
    @Async("mailTaskExecutor")
    public void sendOtp(String email, String otp) {
        String subject = "Your VCC Card Ads verification code";

        String body = """
                Your VCC Card Ads verification code is:

                %s

                This code will expire in 3 minutes.

                If you did not request this code, you can safely ignore this email.
                For your security, do not share this code with anyone.

                VCC Card Ads
                """.formatted(otp);

        sendTextEmail(email, subject, body, "OTP");
    }

    @Override
    @Async("mailTaskExecutor")
    public void sendDepositOrderCreatedToAdmin(
            String adminEmail,
            DepositOrderCreatedEvent event
    ) {
        String subject = "[VCC Card Ads] Deposit order pending review";

        String body = """
                A new deposit order has been created and is waiting for admin review.

                Order details:
                - Order ID: %s
                - Order No: %s
                - User ID: %s

                Payment details:
                - Currency: %s
                - Network: %s
                - Amount: %s
                - Fee: %s
                - Expected Amount: %s
                - Receiving address (ours): %s

                Please log in to the VCC Card Ads admin dashboard to review this order.

                VCC Card Ads
                """.formatted(
                event.orderId(),
                event.orderNo(),
                event.userId(),
                event.currency(),
                event.network(),
                event.amount(),
                event.fee(),
                event.expectedAmount(),
                event.destinationAddress()
        );

        sendTextEmail(adminEmail, subject, body, "DEPOSIT_ORDER_CREATED");
    }

    @Override
    @Async("mailTaskExecutor")
    public void sendWithdrawOrderPendingAdminToAdmin(
            String adminEmail,
            WithdrawOrderPendingAdminEvent event
    ) {
        String subject = "[VCC Card Ads] Withdrawal request pending approval";

        String body = """
                A withdrawal request has been verified by OTP and is waiting for admin approval.

                Order details:
                - Order ID: %s
                - Order No: %s
                - User ID: %s

                Withdrawal details:
                - Currency: %s
                - Network: %s
                - Amount: %s
                - To Address: %s

                Please log in to the VCC Card Ads admin dashboard to review this withdrawal request.

                VCC Card Ads
                """.formatted(
                event.orderId(),
                event.orderNo(),
                event.userId(),
                event.currency(),
                event.network(),
                event.amount(),
                event.toAddress()
        );

        sendTextEmail(adminEmail, subject, body, "WITHDRAW_ORDER_PENDING_ADMIN");
    }

    @Override
    @Async("mailTaskExecutor")
    public void sendUserSignedUpToAdmin(String adminEmail, UserSignedUpEvent event) {
        String subject = "[VCC Card Ads] New user registered";

        String body = """
                A new user has registered on VCC Card Ads.

                User details:
                - User ID: %s
                - Username: %s
                - Email: %s
                - Registered at (UTC): %s

                Remember to enter this user's deposit address in the admin dashboard so they can top up.

                VCC Card Ads
                """.formatted(
                event.userId(),
                event.username(),
                event.email(),
                event.signedUpAt()
        );

        sendTextEmail(adminEmail, subject, body, "USER_SIGNED_UP");
    }

    @Override
    @Async("mailTaskExecutor")
    public void sendCardAuthorizationCode(
            String email,
            String cardName,
            String lastFour,
            String code,
            java.time.Instant expiresAt
    ) {
        String card = (cardName == null || cardName.isBlank() ? "Your card" : cardName)
                + (lastFour == null || lastFour.isBlank() ? "" : " ending in " + lastFour);
        String validity = expiresAt == null
                ? "This code expires in a few minutes."
                : "This code expires at %s UTC.".formatted(
                        java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                                .withZone(java.time.ZoneOffset.UTC)
                                .format(expiresAt));

        String subject = "Your VCC Card Ads card verification code";

        String body = """
                A payment with %s needs to be verified.

                Your verification code is:

                %s

                %s

                Enter this code only on the payment page you are using right now.
                If you are not making a payment, do not share this code with anyone
                and contact VCC Card Ads support.

                VCC Card Ads
                """.formatted(card, code, validity);

        sendTextEmail(email, subject, body, "CARD_AUTHORIZATION_CODE");
    }

    private void sendTextEmail(
            String to,
            String subject,
            String body,
            String mailType
    ) {
        if (to == null || to.isBlank()) {
            log.warn("{} email skipped because recipient is empty", mailType);
            return;
        }

        CreateEmailOptions email = CreateEmailOptions.builder()
                .from("%s <%s>".formatted(fromName, fromEmail))
                .to(to)
                .subject(subject)
                .text(body)
                .build();

        try {
            CreateEmailResponse response = resend.emails().send(email);

            log.info(
                    "{} email sent successfully to {} resendEmailId={}",
                    mailType,
                    maskEmail(to),
                    response.getId()
            );
        } catch (ResendException e) {
            log.error(
                    "{} email failed to send to {}",
                    mailType,
                    maskEmail(to),
                    e
            );
        }
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }

        int at = email.indexOf("@");

        if (at <= 2) {
            return "***" + email.substring(at);
        }

        return email.substring(0, 2)
                + "***"
                + email.substring(at);
    }
}
