package li.l1t.tingo.security.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import li.l1t.tingo.config.AuthRateLimitProperties;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;

/**
 * Limits authentication attempts per client in this application instance.
 */
public class AuthRateLimitFilter extends OncePerRequestFilter {
    private static final Set<String> PATHS = Set.of("/auth/login", "/auth/register", "/auth/guest");
    private final int requests;
    private final int maxClients;
    private final long windowNanos;
    private final List<IpAddressMatcher> trustedProxies;
    private final LongSupplier clock;
    private final Counter rejectedRequests;
    private final Map<String, Window> clients = new LinkedHashMap<>();

    public AuthRateLimitFilter(AuthRateLimitProperties properties, MeterRegistry meterRegistry) {
        this(properties, meterRegistry, System::nanoTime);
    }

    AuthRateLimitFilter(AuthRateLimitProperties properties, MeterRegistry meterRegistry, LongSupplier clock) {
        if (properties.getRequests() <= 0 || properties.getMaxClients() <= 0 ||
                properties.getWindow() == null || properties.getWindow().isZero() ||
                properties.getWindow().isNegative()) {
            throw new IllegalArgumentException("Authentication rate limit settings must be positive");
        }
        this.requests = properties.getRequests();
        this.maxClients = properties.getMaxClients();
        this.windowNanos = properties.getWindow().toNanos();
        this.trustedProxies = properties.getTrustedProxies().stream().map(IpAddressMatcher::new).toList();
        this.clock = clock;
        this.rejectedRequests = Counter.builder("tingo.auth.rate_limit.rejected")
                .description("Authentication requests rejected by the per-instance rate limiter")
                .register(meterRegistry);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !PATHS.contains(request.getServletPath());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long retryAfter = acquire(clientAddress(request));
        if (retryAfter > 0) {
            rejectedRequests.increment();
            response.setHeader("Retry-After", Long.toString(retryAfter));
            response.sendError(429, "Too many authentication attempts");
            return;
        }
        chain.doFilter(request, response);
    }

    private synchronized long acquire(String client) {
        long now = clock.getAsLong();
        Iterator<Window> iterator = clients.values().iterator();
        while (iterator.hasNext()) {
            if (now - iterator.next().started < windowNanos) {
                break;
            }
            iterator.remove();
        }
        Window window = clients.get(client);
        if (window == null) {
            // Do not evict active clients: cycling addresses must not reset their limits.
            if (clients.size() >= maxClients) {
                return secondsRemaining(windowNanos - (now - clients.values().iterator().next().started));
            }
            clients.put(client, new Window(now));
            return 0;
        }
        if (window.count >= requests) {
            return secondsRemaining(windowNanos - (now - window.started));
        }
        window.count++;
        return 0;
    }

    private static long secondsRemaining(long nanos) {
        return Math.max(1, 1 + (nanos - 1) / 1_000_000_000L);
    }

    private String clientAddress(HttpServletRequest request) {
        String peer = normalizeAddress(request.getRemoteAddr());
        if (peer == null) {
            return "unknown";
        }
        if (!isTrusted(peer)) {
            return peer;
        }
        List<String> forwarded = new ArrayList<>();
        Enumeration<String> headers = request.getHeaders("X-Forwarded-For");
        int length = 0;
        while (headers.hasMoreElements()) {
            String header = headers.nextElement();
            length += header.length();
            if (length > 4096) {
                return peer;
            }
            for (String part : header.split(",", -1)) {
                String address = normalizeAddress(part.trim());
                if (address == null || forwarded.size() >= 32) {
                    return peer;
                }
                forwarded.add(address);
            }
        }
        String client = peer;
        for (int i = forwarded.size() - 1; i >= 0 && isTrusted(client); i--) {
            client = forwarded.get(i);
        }
        return client;
    }

    private boolean isTrusted(String address) {
        return trustedProxies.stream().anyMatch(matcher -> matcher.matches(address));
    }

    private static String normalizeAddress(String address) {
        if (address == null || !address.matches("[0-9a-fA-F:.]+") ||
                (!address.contains(".") && !address.contains(":"))) {
            return null;
        }
        if (!address.contains(":")) {
            String[] parts = address.split("\\.", -1);
            if (parts.length != 4) {
                return null;
            }
            for (String part : parts) {
                if (!part.matches("[0-9]{1,3}") || Integer.parseInt(part) > 255) {
                    return null;
                }
            }
        }
        try {
            return InetAddress.getByName(address).getHostAddress();
        } catch (UnknownHostException e) {
            return null;
        }
    }

    private static class Window {
        private final long started;
        private int count = 1;

        private Window(long started) {
            this.started = started;
        }
    }
}
