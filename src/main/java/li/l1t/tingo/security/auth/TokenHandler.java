package li.l1t.tingo.security.auth;

import io.jsonwebtoken.Jwts;
import li.l1t.tingo.misc.PersistentTokenGenerator;
import li.l1t.tingo.model.GuestUser;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.authentication.DisabledException;
import org.springframework.stereotype.Service;

import java.security.Principal;
import java.util.Date;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Handles generation and validation of JWT tokens using the jjwt library.
 *
 * @since 2016-03-05
 */
@Service
public class TokenHandler {
    private final PersistentTokenGenerator tokenGenerator;
    private final UserDetailsService userDetailsService;

    public TokenHandler(PersistentTokenGenerator tokenGenerator, UserDetailsService userDetailsService) {
        this.tokenGenerator = tokenGenerator;
        this.userDetailsService = userDetailsService;
    }

    public UserDetails parseUserFromToken(String token) {
        String username = Jwts.parser()
                .verifyWith(tokenGenerator.getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
        if(GuestUser.NAME.equals(username)) {
            return GuestUserDetails.INSTANCE;
        }
        UserDetails user = userDetailsService.loadUserByUsername(username);
        if (!user.isEnabled()) {
            throw new DisabledException("User is disabled");
        }
        return user;
    }

    public String createTokenForUser(Principal user) {
        return Jwts.builder()
                .subject(user.getName())
                .signWith(tokenGenerator.getSigningKey(), Jwts.SIG.HS256)
                .expiration(Date.from(LocalDateTime.now().plusDays(7).atZone(ZoneId.systemDefault()).toInstant()))
                .compact();
    }

    public String createGuestToken() {
        return Jwts.builder()
                .subject(GuestUser.NAME)
                .signWith(tokenGenerator.getSigningKey(), Jwts.SIG.HS256)
                .expiration(Date.from(LocalDateTime.now().plusDays(2).atZone(ZoneId.systemDefault()).toInstant()))
                .compact();
    }
}
