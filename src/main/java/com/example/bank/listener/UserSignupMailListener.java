package com.example.bank.listener;

import com.example.bank.event.UserSignedUpEvent;
import com.example.bank.repository.user.UserRepository;
import com.example.bank.service.mail.MailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/**
 * Tells admins about a new account.
 * Runs only after the signup commits, and on another thread, so a mail or lookup
 * failure never fails or slows down the signup itself.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class UserSignupMailListener {

    private final UserRepository userRepository;
    private final MailService mailService;

    @Async("mailTaskExecutor")
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onUserSignedUp(UserSignedUpEvent event) {
        try {
            List<String> adminEmails = userRepository.findActiveAdminEmails();

            if (adminEmails == null || adminEmails.isEmpty()) {
                log.warn("USER-SIGNUP-MAIL-SKIP reason=NO_ACTIVE_ADMIN_EMAIL userId={}", event.userId());
                return;
            }

            for (String adminEmail : adminEmails) {
                mailService.sendUserSignedUpToAdmin(adminEmail, event);
            }

            log.info("USER-SIGNUP-MAIL-ENQUEUED userId={} adminCount={}", event.userId(), adminEmails.size());
        } catch (RuntimeException ex) {
            log.error("USER-SIGNUP-MAIL-FAIL userId={}", event.userId(), ex);
        }
    }
}
