package com.example.bank.service.auth;

import com.example.bank.common.config.properties.OtpProperties;
import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.auth.OtpException;
import com.example.bank.common.exception.auth.UnauthorizedException;
import com.example.bank.service.auth.user.impl.LoginOtpServiceImpl;
import com.example.bank.service.mail.MailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoginOtpServiceTest {
    @Mock StringRedisTemplate redis;
    @Mock ValueOperations<String, String> values;
    @Mock MailService mail;
    final Map<String, String> store = new HashMap<>();
    LoginOtpServiceImpl service;

    // A map stands in for Redis (expiry is not simulated).
    @BeforeEach void setup() {
        OtpProperties properties = new OtpProperties();
        properties.setTtlSeconds(180);
        properties.setCooldownSeconds(60);
        properties.getLimit().setPerHour(5);
        properties.getLimit().setIpHourly(20);
        lenient().when(redis.opsForValue()).thenReturn(values);
        lenient().when(values.get(any())).thenAnswer(i -> store.get(i.<String>getArgument(0)));
        lenient().doAnswer(i -> store.put(i.getArgument(0), i.getArgument(1)))
                .when(values).set(anyString(), anyString(), anyLong(), any(TimeUnit.class));
        lenient().when(values.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class)))
                .thenAnswer(i -> store.putIfAbsent(i.getArgument(0), i.getArgument(1)) == null);
        lenient().when(values.increment(anyString())).thenAnswer(i -> Long.parseLong(
                store.merge(i.getArgument(0), "1", (a, b) -> String.valueOf(Long.parseLong(a) + 1))));
        lenient().when(redis.delete(anyString())).thenAnswer(i -> store.remove(i.<String>getArgument(0)) != null);
        service = new LoginOtpServiceImpl(redis, properties, mail);
    }

    private String sendAndRead() {
        service.send(1L, "someone@example.com", "10.0.0.1");
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(mail, atLeastOnce()).sendOtp(eq("someone@example.com"), code.capture());
        return code.getValue();
    }

    private String errorOf(String otp) {
        return assertThrows(UnauthorizedException.class, () -> service.consume(1L, otp)).getMessage();
    }

    @Test void correctCodeWorksOnlyOnce() {
        String code = sendAndRead();
        assertTrue(code.matches("[0-9]{6}"));
        service.consume(1L, code);
        assertEquals(MessageKeys.OTP_EXPIRED_OR_NOT_FOUND, errorOf(code));
    }

    @Test void wrongCodeIsRejectedAndTheRightOneStillWorks() {
        String code = sendAndRead();
        assertEquals(MessageKeys.OTP_INVALID, errorOf("000000"));
        service.consume(1L, code);
    }

    @Test void codeIsDroppedAfterTooManyWrongGuesses() {
        String code = sendAndRead();
        for (int i = 0; i < 5; i++) assertEquals(MessageKeys.OTP_INVALID, errorOf("000000"));
        assertEquals(MessageKeys.LOGIN_OTP_TOO_MANY_ATTEMPTS, errorOf(code));
        assertEquals(MessageKeys.OTP_EXPIRED_OR_NOT_FOUND, errorOf(code));
    }

    @Test void codeBelongsToOneUser() {
        String code = sendAndRead();
        assertThrows(UnauthorizedException.class, () -> service.consume(2L, code));
    }

    @Test void secondRequestDuringCooldownSendsNothing() {
        sendAndRead();
        assertThrows(OtpException.class, () -> service.send(1L, "someone@example.com", "10.0.0.1"));
        verify(mail, times(1)).sendOtp(any(), any());
    }

    @Test void hourlyLimitStopsSending() {
        for (int i = 0; i < 5; i++) {
            service.send(1L, "someone@example.com", "10.0.0.1");
            store.remove("otp:cooldown:user-login:user:1");
        }
        assertThrows(OtpException.class, () -> service.send(1L, "someone@example.com", "10.0.0.1"));
        verify(mail, times(5)).sendOtp(any(), any());
    }
}
