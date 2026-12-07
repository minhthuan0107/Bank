package com.example.bank.listener;

import com.example.bank.event.UserSignedUpEvent;
import com.example.bank.repository.user.UserRepository;
import com.example.bank.service.mail.MailService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserSignupMailListenerTest {
    @Mock UserRepository userRepository;
    @Mock MailService mailService;
    @InjectMocks UserSignupMailListener listener;

    private final UserSignedUpEvent event = new UserSignedUpEvent(10006L, "minh", "minh@example.com", Instant.now());

    @Test void mailsEveryActiveAdmin() {
        when(userRepository.findActiveAdminEmails()).thenReturn(List.of("a@example.com", "b@example.com"));

        listener.onUserSignedUp(event);

        verify(mailService).sendUserSignedUpToAdmin("a@example.com", event);
        verify(mailService).sendUserSignedUpToAdmin("b@example.com", event);
    }

    @Test void skipsWhenThereIsNoAdmin() {
        when(userRepository.findActiveAdminEmails()).thenReturn(List.of());

        listener.onUserSignedUp(event);

        verify(mailService, never()).sendUserSignedUpToAdmin(anyString(), any());
    }

    @Test void failuresStayInsideTheListener() {
        when(userRepository.findActiveAdminEmails()).thenThrow(new RuntimeException("db down"));

        assertDoesNotThrow(() -> listener.onUserSignedUp(event));
    }
}
