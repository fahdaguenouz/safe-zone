package com.buy01.user_service.security;

import com.buy01.jwt.JwtVerifier;
import com.buy01.user_service.models.User; // Make sure to import your User model!
import io.jsonwebtoken.Jwts;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Service
public class JwtService {

    // The private key exists ONLY in this service: it is the single place where tokens are issued.
    private final PrivateKey privateKey;

    private final JwtVerifier verifier;

    @Value("${jwt.expiration}")
    private long jwtExpiration;

    public JwtService(@Value("${jwt.private-key}") String privateKey, JwtVerifier verifier) {
        this.privateKey = parsePrivateKey(privateKey);
        this.verifier = verifier;
    }

    public String extractUsername(String token) {
        return verifier.parse(token).getSubject();
    }

    // --- NEW: Extract Custom Claims ---
    public String extractUserId(String token) {
        return verifier.parse(token).get("userId", String.class);
    }

    public String extractRole(String token) {
        return verifier.parse(token).get("role", String.class);
    }

    // --- UPDATED: Automatically inject UUID and Role ---
    public String generateToken(UserDetails userDetails) {
        Map<String, Object> extraClaims = new HashMap<>();

        // Check if the userDetails is our custom User model.
        // If so, grab the UUID and Role!
        if (userDetails instanceof User user) {
            extraClaims.put("userId", user.getId());
            extraClaims.put("role", user.getRole().name());
        }

        return generateToken(extraClaims, userDetails);
    }

    public String generateToken(Map<String, Object> extraClaims, UserDetails userDetails) {
        return Jwts.builder()
                .claims(extraClaims)
                .subject(userDetails.getUsername())
                .issuedAt(new Date(System.currentTimeMillis()))
               .expiration(new Date(System.currentTimeMillis() + jwtExpiration))
                .signWith(privateKey, Jwts.SIG.RS256)
                .compact();
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        // parse() already rejects a bad signature and an expired token
        return extractUsername(token).equals(userDetails.getUsername());
    }

    private static PrivateKey parsePrivateKey(String value) {
        try {
            byte[] der = Base64.getDecoder().decode(value);
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("jwt.private-key must be a base64 PKCS#8 RSA private key", e);
        }
    }
}
