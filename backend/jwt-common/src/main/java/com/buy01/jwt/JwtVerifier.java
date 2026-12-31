package com.buy01.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * The only place that checks a token: verifies the signature (and expiry) with the public key.
 * Tokens are issued by user-service, which is the only service holding the private key.
 */
public class JwtVerifier {

    private final PublicKey publicKey;

    /** @param base64PublicKey single-line base64 X.509 (SubjectPublicKeyInfo) RSA public key */
    public JwtVerifier(String base64PublicKey) {
        PublicKey key;
        try {
            byte[] der = Base64.getDecoder().decode(base64PublicKey);
            key = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("jwt.public-key must be a base64 X.509 (SubjectPublicKeyInfo) RSA public key", e);
        }
        this.publicKey = key;
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(publicKey).build().parseSignedClaims(token).getPayload();
    }
}
