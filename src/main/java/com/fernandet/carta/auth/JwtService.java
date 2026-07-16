package com.fernandet.carta.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final SecretKey clave;
    private final long expiracionSegundos;

    public JwtService(
            @Value("${carta.jwt.secreto}") String secreto,
            @Value("${carta.jwt.expiracion-segundos}") long expiracionSegundos) {
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        // HS256 exige una clave de al menos 256 bits. Fallar al arrancar es preferible
        // a desplegar en produccion con un secreto debil.
        if (bytes.length < 32) {
            throw new IllegalStateException(
                    "carta.jwt.secreto debe tener al menos 32 caracteres (256 bits)");
        }
        this.clave = Keys.hmacShaKeyFor(bytes);
        this.expiracionSegundos = expiracionSegundos;
    }

    public String generarToken(String username) {
        Instant ahora = Instant.now();
        return Jwts.builder()
                .subject(username)
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plusSeconds(expiracionSegundos)))
                .signWith(clave)
                .compact();
    }

    /** @return el username del token, o null si es invalido, esta caducado o manipulado. */
    public String extraerUsername(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(clave)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return claims.getSubject();
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    public long getExpiracionSegundos() {
        return expiracionSegundos;
    }
}
