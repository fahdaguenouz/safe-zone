package com.buy01.jwt;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/** Registers the JwtVerifier bean in any service that depends on this module and sets jwt.public-key. */
@AutoConfiguration
public class JwtAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public JwtVerifier jwtVerifier(@Value("${jwt.public-key}") String publicKey) {
        return new JwtVerifier(publicKey);
    }
}
