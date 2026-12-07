package com.example.bank.dto.response.auth;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokenResponse {
    @JsonProperty(value = "access_token")
    private String accessToken;

    // Sent only as an HttpOnly cookie, never in the response body.
    @JsonIgnore
    private String refreshToken;
}
