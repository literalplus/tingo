package li.l1t.tingo.security.auth;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import jakarta.servlet.http.Cookie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {
    private final TokenHandler tokenHandler = mock(TokenHandler.class);
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(tokenHandler);
    private final UserDetails user = User.withUsername("registered")
            .password("unused")
            .authorities("default")
            .build();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @BeforeEach
    void authenticateMockTokensAsTheRegisteredUser() {
        when(tokenHandler.parseUserFromToken("header-token")).thenReturn(user);
        when(tokenHandler.parseUserFromToken("cookie-token")).thenReturn(user);
    }

    @Test
    void prefersBearerHeaderToCookie() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/teacher/list");
        request.addHeader("Authorization", "Bearer header-token");
        request.setCookies(new Cookie("tingo-token-cookie", "cookie-token"));

        Authentication authentication = filter.attemptAuthentication(request, response);

        assertEquals("registered", authentication.getName());
        verify(tokenHandler).parseUserFromToken("header-token");
    }

    @Test
    void acceptsTheExistingAuthenticationCookie() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/teacher/list");
        request.setCookies(new Cookie("tingo-token-cookie", "cookie-token"));

        Authentication authentication = filter.attemptAuthentication(request, response);

        assertEquals("registered", authentication.getName());
        verify(tokenHandler).parseUserFromToken("cookie-token");
    }

    @Test
    void rejectsRequestsWithoutEitherTokenSource() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/teacher/list");

        assertThrows(InsufficientAuthenticationException.class,
                () -> filter.attemptAuthentication(request, response));
    }

    @Test
    void rejectsInvalidBearerTokens() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/teacher/list");
        request.addHeader("Authorization", "Bearer invalid-token");
        when(tokenHandler.parseUserFromToken("invalid-token")).thenThrow(new JwtException("invalid"));

        assertThrows(InsufficientAuthenticationException.class,
                () -> filter.attemptAuthentication(request, response));
    }

    @Test
    void returnsUnauthorizedForDisabledUsers() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/teacher/list");
        request.setRequestURI("/api/teacher/list");
        request.addHeader("Authorization", "Bearer disabled-token");
        when(tokenHandler.parseUserFromToken("disabled-token")).thenThrow(new DisabledException("disabled"));
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertNull(chain.getRequest());
    }
}
