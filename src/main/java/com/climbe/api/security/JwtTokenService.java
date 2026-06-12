package com.climbe.api.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import io.jsonwebtoken.security.Keys;

@Service
public class JwtTokenService {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    private SecretKey getKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String gerarToken(Authentication auth, String tipo) {
        Date agora = new Date();
        Date exp = new Date(agora.getTime() + expiration);

        List<String> roles = auth.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .collect(Collectors.toList());

        var builder = Jwts.builder()
            .subject(auth.getName())
            .claim("tipo", tipo)
            .claim("roles", roles)
            .issuedAt(agora)
            .expiration(exp)
            .signWith(getKey());

        if ("USUARIO".equals(tipo) && auth.getPrincipal() instanceof UsuarioPrincipal p) {
            builder.claim("id", p.getId())
                   .claim("cargo", p.getCargo());
        } else if ("EMPRESA".equals(tipo) && auth.getPrincipal() instanceof EmpresaPrincipal p) {
            builder.claim("id", p.getId())
                   .claim("razaoSocial", p.getRazaoSocial());
        }

        return builder.compact();
    }

    public boolean validarToken(String token) {
        try {
            Jwts.parser().verifyWith(getKey()).build().parseSignedClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public String extrairEmail(String token) {
        return getClaims(token).getSubject();
    }

    public String extrairTipo(String token) {
        return getClaims(token).get("tipo", String.class);
    }

    private Claims getClaims(String token) {
        return Jwts.parser()
            .verifyWith(getKey())
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }
}
