package com.example.bank.common.context;

import jakarta.servlet.http.HttpServletRequest;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@AllArgsConstructor
@Builder
public class AuthContext {
    private final String ip;
    private final String userAgent;


    public static AuthContext from(HttpServletRequest req) {
        String ip        = resolveClientIp(req);
        String userAgent = normalizeUserAgent(req.getHeader("User-Agent"));

        return new AuthContext(ip,userAgent);
    }

    /**
     * Rút gọn User-Agent để tránh log quá dài
     */
    private static String normalizeUserAgent(String ua) {
        if (ua == null) return "";
        return ua.length() > 80 ? ua.substring(0, 80) + "..." : ua;
    }
    /**
     * Lấy IP thật của client; chỉ tin header khi request đi qua Cloudflare (xem ClientIpResolver)
     */
    public static String resolveClientIp(HttpServletRequest req) {
        return ClientIpResolver.resolve(req);
    }


    // Chuyển IPv6 localhost -> IPv4 cho dễ đọc
    public static String normalizeIp(String ip) {
        if ("0:0:0:0:0:0:0:1".equals(ip)) return "127.0.0.1";
        return ip;
    }
}
