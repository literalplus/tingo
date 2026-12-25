package li.l1t.tingo.security.auth;

import io.jsonwebtoken.JwtException;
import li.l1t.tingo.misc.PersistentTokenGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.authentication.DisabledException;

import java.security.SecureRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TokenHandlerTest {
    private final UserDetails registeredUser = User.withUsername("registered")
            .password("unused")
            .authorities("default")
            .build();
    private final UserDetailsService userDetailsService = username -> registeredUser;
    private final TokenHandler tokenHandler = new TokenHandler(
            new PersistentTokenGenerator(new SecureRandom()), userDetailsService);

    @Test
    void parsesGuestToken() {
        assertSame(GuestUserDetails.INSTANCE, tokenHandler.parseUserFromToken(tokenHandler.createGuestToken()));
    }

    @Test
    void parsesRegisteredUserToken() {
        String token = tokenHandler.createTokenForUser(() -> "registered");

        assertEquals("registered", tokenHandler.parseUserFromToken(token).getUsername());
    }

    @Test
    void rejectsTokenAfterUserIsDisabled() {
        UserDetails disabled = User.withUsername("registered")
                .password("unused").authorities("default").disabled(true).build();
        TokenHandler handler = new TokenHandler(
                new PersistentTokenGenerator(new SecureRandom()), username -> disabled);
        String token = handler.createTokenForUser(() -> "registered");

        assertThrows(DisabledException.class, () -> handler.parseUserFromToken(token));
    }

    @Test
    void rejectsTokenSignedWithAnotherKey() {
        String token = tokenHandler.createGuestToken();
        TokenHandler otherHandler = new TokenHandler(
                new PersistentTokenGenerator(new SecureRandom()), userDetailsService);

        assertThrows(JwtException.class, () -> otherHandler.parseUserFromToken(token));
    }
}
