package li.l1t.tingo.misc;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

/**
 * Generates a single random signing key at application startup and returns it afterwards.
 *
 * @author <a href="http://xxyy.github.io/">xxyy</a>
 * @since 2016-03-05
 */
@Service
public class PersistentTokenGenerator {
    private final SecretKey signingKey;

    @Autowired
    public PersistentTokenGenerator(@Value("#{new java.security.SecureRandom()}") SecureRandom random) {
        byte[] keyBytes = new byte[32];
        random.nextBytes(keyBytes);
        signingKey = new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    /**
     * @return the signing key generated at startup
     */
    public SecretKey getSigningKey() {
        return signingKey;
    }
}
