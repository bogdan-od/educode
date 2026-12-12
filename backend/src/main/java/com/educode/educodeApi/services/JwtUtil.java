package com.educode.educodeApi.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.security.core.GrantedAuthority;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    private final long tokenExpirationTime = 1000L * 60 * 60 * 2;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public String generateToken(String username, Long id, String accessToken, List<String> permissions) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("username", username);
        claims.put("id", id);
        claims.put("access_token", accessToken);
        claims.put("permissions", permissions);

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(username)
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + tokenExpirationTime))
                .signWith(SignatureAlgorithm.HS256, secret)
                .compact();
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject, false);
    }

    public List<String> extractPermissions(String token) {
        return extractClaim(token, claims -> claims.get("permissions", List.class), false);
    }

    public String extractAccessToken(String token) {
        return extractClaim(token, claims -> claims.get("access_token", String.class), false);
    }

    public String extractAccessToken(String token, boolean ignoreExpiration) {
        return extractClaim(token, claims -> claims.get("access_token", String.class), ignoreExpiration);
    }

    private <T> T extractClaim(String token, Function<Claims, T> claimsResolver, boolean ignoreExpiration) {
        final Claims claims = extractAllClaims(token, ignoreExpiration);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token, boolean ignoreExpiration) {
        try {
            if (ignoreExpiration) {
                return Jwts.parserBuilder()
                        .setSigningKey(secret)
                        .setAllowedClockSkewSeconds(Integer.MAX_VALUE)
                        .build()
                        .parseClaimsJws(token)
                        .getBody();
            }

            return Jwts.parserBuilder()
                    .setSigningKey(secret)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();

        } catch (ExpiredJwtException e) {
            if (ignoreExpiration) {
                return e.getClaims();
            }
            throw e;
        }
    }

    private Boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration, false);
    }
}
