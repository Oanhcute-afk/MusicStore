package vn.edu.iuh.musicstore.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import io.jsonwebtoken.Claims;
import vn.edu.iuh.musicstore.model.User;

@Service
public class JwtService {
    private final SecretKey key;
    private final long expiry;
    public JwtService(@Value("${app.jwt.secret}") String secret, @Value("${app.jwt.expiration-ms}") long expiry) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32)
            throw new IllegalArgumentException("JWT_SECRET must have at least 32 UTF-8 bytes. Set environment variable JWT_SECRET.");
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiry = expiry;
    }

    public String generate(User user) {
        long now = System.currentTimeMillis();
        int version = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
        return Jwts.builder()
            .subject(user.getUsername())
            .claim("tv", version)
            .issuedAt(new Date(now))
            .expiration(new Date(now + expiry))
            .signWith(key)
            .compact();
    }

    public Claims claims(String token) {
        return Jwts.parser().verifyWith(key).build()
            .parseSignedClaims(token).getPayload();
    }

    public String username(String token) {
        return claims(token).getSubject();
    }
}
