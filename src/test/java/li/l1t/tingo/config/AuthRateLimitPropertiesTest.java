package li.l1t.tingo.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AuthRateLimitPropertiesTest {
    @Test
    void defaultsToLocalIpv4AndIpv6UlaRanges() {
        assertEquals(List.of("10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16",
                "127.0.0.0/8", "169.254.0.0/16", "fc00::/7"),
                new AuthRateLimitProperties().getTrustedProxies());
    }

    @Test
    void bindsHelmProxyEnvironmentVariable() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new SystemEnvironmentPropertySource(
                "test", Map.of("TINGO_AUTH_RATE_LIMIT_TRUSTED_PROXIES", "10.0.0.1,10.1.0.0/16")));

        AuthRateLimitProperties properties = Binder.get(environment)
                .bind("tingo.auth.rate-limit", Bindable.of(AuthRateLimitProperties.class)).get();

        assertEquals(List.of("10.0.0.1", "10.1.0.0/16"), properties.getTrustedProxies());
    }

    @Test
    void allowsAnEmptyProxyList() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new SystemEnvironmentPropertySource(
                "test", Map.of("TINGO_AUTH_RATE_LIMIT_TRUSTED_PROXIES", "")));

        AuthRateLimitProperties properties = Binder.get(environment)
                .bind("tingo.auth.rate-limit", Bindable.of(AuthRateLimitProperties.class)).get();

        assertEquals(List.of(), properties.getTrustedProxies());
    }
}
