package li.l1t.tingo.security.auth;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import li.l1t.tingo.config.AuthRateLimitProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthRateLimitFilterTest {
    private final AtomicLong clock = new AtomicLong();
    private final AuthRateLimitProperties properties = properties();
    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();

    private AuthRateLimitFilter filter() {
        return new AuthRateLimitFilter(properties, meterRegistry, clock::get);
    }

    private static AuthRateLimitProperties properties() {
        AuthRateLimitProperties properties = new AuthRateLimitProperties();
        properties.setRequests(2);
        properties.setWindow(Duration.ofSeconds(60));
        properties.setTrustedProxies(List.of());
        return properties;
    }

    private MockHttpServletResponse request(AuthRateLimitFilter filter, String path, String peer, String... forwarded)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setServletPath(path);
        request.setRemoteAddr(peer);
        for (String header : forwarded) {
            request.addHeader("X-Forwarded-For", header);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        if (response.getStatus() == 429) {
            assertNull(chain.getRequest());
        } else {
            assertNotNull(chain.getRequest());
        }
        return response;
    }

    @Test
    void sharesLimitAcrossAuthenticationEndpointsAndExpires() throws Exception {
        AuthRateLimitFilter filter = filter();
        assertEquals(200, request(filter, "/auth/login", "192.0.2.1").getStatus());
        assertEquals(200, request(filter, "/auth/register", "192.0.2.1").getStatus());
        MockHttpServletResponse blocked = request(filter, "/auth/guest", "192.0.2.1");
        assertEquals(429, blocked.getStatus());
        assertEquals("60", blocked.getHeader("Retry-After"));
        assertEquals(1.0, meterRegistry.counter("tingo.auth.rate_limit.rejected").count());
        assertEquals(200, request(filter, "/auth/login", "192.0.2.2").getStatus());
        assertEquals(200, request(filter, "/api/teacher/list", "192.0.2.1").getStatus());
        clock.addAndGet(Duration.ofSeconds(60).toNanos());
        assertEquals(200, request(filter, "/auth/login", "192.0.2.1").getStatus());
    }

    @Test
    void ignoresForwardedHeadersFromUntrustedPeers() throws Exception {
        AuthRateLimitFilter filter = filter();
        assertEquals(200, request(filter, "/auth/login", "192.0.2.1", "198.51.100.1").getStatus());
        assertEquals(200, request(filter, "/auth/login", "192.0.2.1", "198.51.100.2").getStatus());
        assertEquals(429, request(filter, "/auth/login", "192.0.2.1", "198.51.100.3").getStatus());
    }

    @Test
    void defaultLocalRangesTrustForwardedAddresses() throws Exception {
        properties.setTrustedProxies(new AuthRateLimitProperties().getTrustedProxies());
        for (String peer : List.of("10.1.2.3", "172.16.1.1", "192.168.1.1",
                "127.0.0.1", "169.254.1.1", "fd12::1")) {
            AuthRateLimitFilter filter = filter();
            assertEquals(200, request(filter, "/auth/login", peer, "198.51.100.1").getStatus());
            assertEquals(200, request(filter, "/auth/login", peer, "198.51.100.1").getStatus());
            assertEquals(429, request(filter, "/auth/login", peer, "198.51.100.1").getStatus());
            assertEquals(200, request(filter, "/auth/login", peer, "198.51.100.2").getStatus());
        }
    }

    @Test
    void selectsFirstUntrustedAddressFromRightAcrossHeaders() throws Exception {
        properties.setTrustedProxies(List.of("10.0.0.0/8"));
        AuthRateLimitFilter filter = filter();
        assertEquals(200, request(filter, "/auth/login", "10.0.0.1", "203.0.113.1, 198.51.100.1", "10.0.0.2").getStatus());
        assertEquals(200, request(filter, "/auth/login", "10.0.0.1", "203.0.113.2, 198.51.100.1, 10.0.0.2").getStatus());
        assertEquals(429, request(filter, "/auth/login", "10.0.0.1", "203.0.113.3, 198.51.100.1, 10.0.0.2").getStatus());
        assertEquals(200, request(filter, "/auth/login", "10.0.0.1", "198.51.100.2, 10.0.0.2").getStatus());
    }

    @Test
    void malformedForwardedAddressesFallBackToPeer() throws Exception {
        properties.setTrustedProxies(List.of("10.0.0.1"));
        AuthRateLimitFilter filter = filter();
        assertEquals(200, request(filter, "/auth/login", "10.0.0.1", "1.a.2.3").getStatus());
        assertEquals(200, request(filter, "/auth/login", "10.0.0.1", "client.example").getStatus());
        assertEquals(429, request(filter, "/auth/login", "10.0.0.1", "").getStatus());
    }

    @Test
    void normalizesIpv6Addresses() throws Exception {
        AuthRateLimitFilter filter = filter();
        assertEquals(200, request(filter, "/auth/login", "2001:db8::1").getStatus());
        assertEquals(200, request(filter, "/auth/login", "2001:0db8:0:0:0:0:0:1").getStatus());
        assertEquals(429, request(filter, "/auth/login", "2001:db8::1").getStatus());
    }

    @Test
    void fullTableRejectsNewClientsWithoutEvictingActiveOnes() throws Exception {
        properties.setMaxClients(1);
        AuthRateLimitFilter filter = filter();
        assertEquals(200, request(filter, "/auth/login", "192.0.2.1").getStatus());
        assertEquals(429, request(filter, "/auth/login", "192.0.2.2").getStatus());
        assertEquals(200, request(filter, "/auth/login", "192.0.2.1").getStatus());
        assertEquals(429, request(filter, "/auth/login", "192.0.2.1").getStatus());
        clock.addAndGet(Duration.ofSeconds(60).toNanos());
        assertEquals(200, request(filter, "/auth/login", "192.0.2.2").getStatus());
    }

    @Test
    void concurrentRequestsCannotExceedLimit() throws Exception {
        AuthRateLimitFilter filter = filter();
        AtomicInteger allowed = new AtomicInteger();
        var executor = Executors.newFixedThreadPool(8);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < 50; i++) {
                futures.add(executor.submit(() -> {
                    try {
                        if (request(filter, "/auth/login", "192.0.2.1").getStatus() == 200) {
                            allowed.incrementAndGet();
                        }
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                }));
            }
        } finally {
            executor.shutdown();
        }
        assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        for (Future<?> future : futures) {
            future.get();
        }
        assertEquals(2, allowed.get());
    }
}
