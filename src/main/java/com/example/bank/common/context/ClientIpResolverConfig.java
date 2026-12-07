package com.example.bank.common.context;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;

/** Lets CLOUDFLARE_IP_RANGES (comma separated) replace the built-in Cloudflare ranges. */
@Configuration
public class ClientIpResolverConfig {

    @Value("${security.cloudflare-ip-ranges:}")
    private String cloudflareIpRanges;

    @PostConstruct
    void apply() {
        if (cloudflareIpRanges != null && !cloudflareIpRanges.isBlank()) {
            ClientIpResolver.setCloudflareRanges(Arrays.asList(cloudflareIpRanges.split(",")));
        }
    }
}
