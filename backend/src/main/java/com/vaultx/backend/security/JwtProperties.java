package com.vaultx.backend.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "app.security.jwt")
public class JwtProperties {
    private String secret = "dGhpcy1pcy1hLXNlY3VyZS1hbmQtc3Ryb25nLXNlY3JldC1rZXktZm9yLXZhdWx0eC1hcGktMjAyNg=="; // 256-bit base64 minimum
    private long accessTokenExpirationMs = 900000; // 15 mins
    private long refreshTokenExpirationMs = 604800000; // 7 days
}
