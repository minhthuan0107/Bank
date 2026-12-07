package com.example.bank.common.config.infini;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "infini")
@Getter
@Setter
public class InfiniProperties {
    private boolean enabled = false;
    private String baseUrl = "https://openapi-sandbox.infini.money";
    private String keyId;
    private String privateKeyPath;
    private String tokenType = "USDT";
    // No default: set INFINI_APPLICANT_EMAIL (an Infini organization member email).
    private String applicantEmail;
    private Integer productId = 2;
    // Applies the card balance reported by Infini to cards and wallets (spending, refunds). Changes money.
    private boolean balanceSyncEnabled = false;
    // HMAC key for webhook signatures (Infini Developer > Webhook Settings). Empty: webhooks are rejected.
    private String webhookSecret;
    // Handled webhook events (PROCESSED, IGNORED) older than this are deleted. 0 or less keeps them forever.
    private int webhookRetentionDays = 90;
}
