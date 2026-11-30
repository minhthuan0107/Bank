package com.example.bank.service.auth.user.impl;

import com.example.bank.common.config.properties.OtpProperties;
import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.constants.RedisKeys;
import com.example.bank.common.exception.auth.OtpException;
import com.example.bank.common.exception.auth.UnauthorizedException;
import com.example.bank.dto.response.otp.OtpEnqueuedResponse;
import com.example.bank.service.auth.user.LoginOtpService;
import com.example.bank.service.mail.MailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoginOtpServiceImpl implements LoginOtpService {

    static final int MAX_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redis;
    private final OtpProperties otpProperties;
    private final MailService mailService;

    @Override
    public OtpEnqueuedResponse send(Long userId, String email, String ip) {
        String id = idKey(userId);
        String cooldownKey = RedisKeys.otpCooldownKey(id);
        // Atomic: two quick clicks cannot both send a code.
        Boolean first = redis.opsForValue().setIfAbsent(cooldownKey, "1",
                otpProperties.getCooldownSeconds(), TimeUnit.SECONDS);
        if (!Boolean.TRUE.equals(first)) {
            throw new OtpException(MessageKeys.OTP_COOLDOWN_ACTIVE, remaining(cooldownKey));
        }
        limit(RedisKeys.otpIpHourlyKey(ip), otpProperties.getLimit().getIpHourly(), MessageKeys.RATE_LIMIT_NETWORK);
        limit(RedisKeys.otpHourlyKey(id), otpProperties.getLimit().getPerHour(), MessageKeys.RATE_LIMIT_HOURLY);

        String otp = String.valueOf(RANDOM.nextInt(900000) + 100000);
        redis.opsForValue().set(RedisKeys.otpValueKey(id), otp, otpProperties.getTtlSeconds(), TimeUnit.SECONDS);
        redis.delete(attemptKey(id));
        mailService.sendOtp(email, otp);
        log.info("LOGIN-OTP-SENT userId={} ip={}", userId, ip);

        return new OtpEnqueuedResponse(null, mask(email),
                otpProperties.getTtlSeconds(), otpProperties.getCooldownSeconds());
    }

    @Override
    public void consume(Long userId, String otp) {
        String id = idKey(userId);
        String valueKey = RedisKeys.otpValueKey(id);
        String expected = redis.opsForValue().get(valueKey);
        if (expected == null) throw rejected(userId, MessageKeys.OTP_EXPIRED_OR_NOT_FOUND);

        // Counted before comparing, so parallel guesses are limited too.
        Long attempts = redis.opsForValue().increment(attemptKey(id));
        if (attempts != null && attempts == 1) {
            redis.expire(attemptKey(id), otpProperties.getTtlSeconds(), TimeUnit.SECONDS);
        }
        if (attempts != null && attempts > MAX_ATTEMPTS) {
            redis.delete(valueKey);
            throw rejected(userId, MessageKeys.LOGIN_OTP_TOO_MANY_ATTEMPTS);
        }
        if (otp == null || !expected.equals(otp.trim())) throw rejected(userId, MessageKeys.OTP_INVALID);

        // Only the request that removes the code may use it.
        if (!Boolean.TRUE.equals(redis.delete(valueKey))) {
            throw rejected(userId, MessageKeys.OTP_EXPIRED_OR_NOT_FOUND);
        }
        redis.delete(attemptKey(id));
    }

    private void limit(String key, int max, String messageKey) {
        Long count = redis.opsForValue().increment(key);
        if (count != null && count == 1) redis.expire(key, 3600, TimeUnit.SECONDS);
        if (count != null && count > max) throw new OtpException(messageKey, remaining(key));
    }

    private Integer remaining(String key) {
        Long seconds = redis.getExpire(key, TimeUnit.SECONDS);
        return seconds == null ? null : seconds.intValue();
    }

    private UnauthorizedException rejected(Long userId, String messageKey) {
        log.warn("LOGIN-OTP-REJECTED userId={} reason={}", userId, messageKey);
        return new UnauthorizedException(messageKey, HttpStatus.UNAUTHORIZED);
    }

    private static String idKey(Long userId) {
        return "user-login:user:" + userId;
    }

    private static String attemptKey(String id) {
        return "otp:attempt:" + id;
    }

    private static String mask(String email) {
        int at = email.indexOf('@');
        if (at < 0) return "***";
        return email.substring(0, Math.min(2, at)) + "***" + email.substring(at);
    }
}
