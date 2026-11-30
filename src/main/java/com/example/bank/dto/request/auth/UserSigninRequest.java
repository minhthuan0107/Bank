package com.example.bank.dto.request.auth;

import com.example.bank.common.constants.MessageKeys;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

/** User sign-in: username, password and the code emailed by /auth/request-login-otp. */
@Getter
@Setter
public class UserSigninRequest extends SigninRequest {

    @NotBlank(message = "{" + MessageKeys.VALIDATION_OTP_NOT_BLANK + "}")
    @Pattern(regexp = "^\\d{6}$", message = "{" + MessageKeys.VALIDATION_OTP_INVALID + "}")
    private String otp;
}
