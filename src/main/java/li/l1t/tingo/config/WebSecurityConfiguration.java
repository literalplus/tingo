package li.l1t.tingo.config;

import io.micrometer.core.instrument.MeterRegistry;
import li.l1t.tingo.security.auth.JwtAuthenticationFilter;
import li.l1t.tingo.security.auth.AuthRateLimitFilter;
import li.l1t.tingo.security.auth.TokenHandler;
import li.l1t.tingo.service.UserService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;

/**
 * Configures Spring Security.
 *
 * @since 2016-02-09
 */
@Configuration
public class WebSecurityConfiguration {
    private final TokenHandler tokenHandler;
    private final UserService userService;

    public WebSecurityConfiguration(TokenHandler tokenHandler, UserService userService) {
        this.tokenHandler = tokenHandler;
        this.userService = userService;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, AuthRateLimitProperties rateLimitProperties,
                                                   MeterRegistry meterRegistry) throws Exception {
        http
                .authorizeHttpRequests(authorize -> authorize
//                .requestMatchers("/api/**", "/auth/status").authenticated() -> disabled for guest users
                        .anyRequest().permitAll())
                .addFilterBefore(new JwtAuthenticationFilter(tokenHandler), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new AuthRateLimitFilter(rateLimitProperties, meterRegistry), UsernamePasswordAuthenticationFilter.class)
                .csrf(AbstractHttpConfigurer::disable); // We use Bearer auth, not forms or anything
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationProvider authenticationProvider(PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationProvider authenticationProvider) {
        return new ProviderManager(authenticationProvider);
    }
}
