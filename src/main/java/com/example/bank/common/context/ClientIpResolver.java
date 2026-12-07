package com.example.bank.common.context;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.util.matcher.IpAddressMatcher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Finds the real client IP without trusting headers a client could forge.
 *
 * The connection chain is X-Forwarded-For plus the TCP peer. Walking it from the right, local
 * proxies (loopback, private networks: nginx, Docker) are skipped. The first other address is
 * the edge that talked to our infrastructure:
 *  - a Cloudflare address: CF-Connecting-IP (set by Cloudflare) is the client;
 *  - anything else: that address is the client, and CF-Connecting-IP is ignored.
 * So a request that bypasses Cloudflare cannot choose its own IP for rate limits.
 */
public final class ClientIpResolver {

    private ClientIpResolver() {}

    // https://www.cloudflare.com/ips/ (checked 2026-12-07)
    static final List<String> CLOUDFLARE = List.of(
            "173.245.48.0/20", "103.21.244.0/22", "103.22.200.0/22", "103.31.4.0/22",
            "141.101.64.0/18", "108.162.192.0/18", "190.93.240.0/20", "188.114.96.0/20",
            "197.234.240.0/22", "198.41.128.0/17", "162.158.0.0/15", "104.16.0.0/13",
            "104.24.0.0/14", "172.64.0.0/13", "131.0.72.0/22",
            "2400:cb00::/32", "2606:4700::/32", "2803:f800::/32", "2405:b500::/32",
            "2405:8100::/32", "2a06:98c0::/29", "2c0f:f248::/32"
    );

    static final List<String> LOCAL = List.of(
            "127.0.0.0/8", "10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16",
            "::1/128", "fc00::/7", "fe80::/10"
    );

    private static final Pattern IPV4 = Pattern.compile("^(\\d{1,3})(\\.\\d{1,3}){3}$");
    private static final Pattern IPV6 = Pattern.compile("^[0-9a-fA-F:.]+$");

    private static volatile List<IpAddressMatcher> cloudflare = matchers(CLOUDFLARE);
    private static final List<IpAddressMatcher> local = matchers(LOCAL);

    /** Replaces the Cloudflare ranges, e.g. when Cloudflare publishes new ones. */
    public static void setCloudflareRanges(List<String> ranges) {
        if (ranges != null && !ranges.isEmpty()) {
            cloudflare = matchers(ranges);
        }
    }

    public static String resolve(HttpServletRequest request) {
        return resolve(request.getRemoteAddr(),
                request.getHeader("X-Forwarded-For"),
                request.getHeader("CF-Connecting-IP"));
    }

    static String resolve(String peer, String forwardedFor, String cfConnectingIp) {
        List<String> chain = new ArrayList<>();
        if (forwardedFor != null) {
            Arrays.stream(forwardedFor.split(","))
                    .map(String::trim)
                    .filter(ClientIpResolver::isIpLiteral)
                    .forEach(chain::add);
        }
        String safePeer = peer == null ? "" : peer.trim();
        chain.add(safePeer);

        int i = chain.size() - 1;
        while (i >= 0 && isIpLiteral(chain.get(i)) && matches(local, chain.get(i))) {
            i--;
        }
        if (i < 0) {
            // Only local addresses: local development or a health check.
            return normalize(safePeer);
        }
        String edge = chain.get(i);
        if (isIpLiteral(edge) && matches(cloudflare, edge)) {
            String client = cfConnectingIp == null ? "" : cfConnectingIp.trim();
            if (isIpLiteral(client)) {
                return normalize(client);
            }
            return i > 0 ? normalize(chain.get(i - 1)) : normalize(edge);
        }
        return normalize(edge);
    }

    static boolean isIpLiteral(String value) {
        if (value == null || value.isBlank() || value.length() > 45) return false;
        if (IPV4.matcher(value).matches()) {
            for (String part : value.split("\\.")) {
                if (Integer.parseInt(part) > 255) return false;
            }
            return true;
        }
        return value.contains(":") && IPV6.matcher(value).matches();
    }

    private static boolean matches(List<IpAddressMatcher> ranges, String ip) {
        for (IpAddressMatcher range : ranges) {
            try {
                if (range.matches(ip)) return true;
            } catch (IllegalArgumentException ignored) {
                // Different address family.
            }
        }
        return false;
    }

    private static List<IpAddressMatcher> matchers(List<String> ranges) {
        return ranges.stream().map(String::trim).filter(r -> !r.isEmpty()).map(IpAddressMatcher::new).toList();
    }

    static String normalize(String ip) {
        if ("0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) return "127.0.0.1";
        return ip;
    }
}
