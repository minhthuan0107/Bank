package com.example.bank.common.context;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ClientIpResolverTest {
    static final String CF = "172.64.1.1";       // Cloudflare
    static final String CF6 = "2606:4700::1";     // Cloudflare IPv6
    static final String NGINX = "172.18.0.2";     // Docker network
    static final String CLIENT = "14.161.20.5";
    static final String ATTACKER = "45.77.10.10";

    @Test void cloudflareDirectlyToTheApp() {
        assertEquals(CLIENT, ClientIpResolver.resolve(CF, CLIENT, CLIENT));
        assertEquals(CLIENT, ClientIpResolver.resolve(CF6, null, CLIENT));
    }

    @Test void cloudflareThenNginx() {
        assertEquals(CLIENT, ClientIpResolver.resolve(NGINX, CLIENT + ", " + CF, CLIENT));
    }

    @Test void directRequestCannotChooseItsIp() {
        assertEquals(ATTACKER, ClientIpResolver.resolve(ATTACKER, "1.2.3.4", "1.2.3.4"));
    }

    @Test void requestToNginxBypassingCloudflareCannotChooseItsIp() {
        // nginx appends the real peer to the forged header.
        assertEquals(ATTACKER, ClientIpResolver.resolve(NGINX, "1.2.3.4, " + ATTACKER, "1.2.3.4"));
    }

    @Test void localDevelopmentUsesThePeer() {
        assertEquals("127.0.0.1", ClientIpResolver.resolve("0:0:0:0:0:0:0:1", null, null));
        // A local proxy in front: its forwarded address is used, CF-Connecting-IP is not.
        assertEquals("9.9.9.9", ClientIpResolver.resolve("127.0.0.1", "9.9.9.9", "1.1.1.1"));
    }

    @Test void garbageHeadersAreIgnored() {
        assertEquals(ATTACKER, ClientIpResolver.resolve(ATTACKER, "evil.com, <script>", "not-an-ip"));
        assertEquals(CF, ClientIpResolver.resolve(CF, null, "not-an-ip"));
    }

    @Test void ipLiteralCheck() {
        assertTrue(ClientIpResolver.isIpLiteral("10.0.0.1"));
        assertTrue(ClientIpResolver.isIpLiteral("2606:4700::1"));
        assertFalse(ClientIpResolver.isIpLiteral("300.1.1.1"));
        assertFalse(ClientIpResolver.isIpLiteral("example.com"));
    }
}
