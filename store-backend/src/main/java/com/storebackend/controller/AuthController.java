package com.storebackend.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.storebackend.exceptions.BadRequestException;
import com.storebackend.security.ShopPrincipal;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
public class AuthController {
    private final JwtEncoder jwtEncoder;
    private final AuthenticationManager authenticationManager;

    public AuthController(JwtEncoder jwtEncoder, AuthenticationManager authenticationManager) {
        this.jwtEncoder = jwtEncoder;
        this.authenticationManager = authenticationManager;

    }

    @PostMapping("/token")
    public ResponseEntity<Map<String, String>> jwtToken(
            @RequestParam("username") String username,
            @RequestParam("password") String password) {

        if (username.isBlank() || password.isBlank()) throw new BadRequestException("Credentials are required");

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(username, password)
        );

        ShopPrincipal account = (ShopPrincipal) authentication.getPrincipal();
        String scope = authentication.getAuthorities()
                .stream().map(GrantedAuthority::getAuthority)
                .filter(role -> "USER".equals(role) || "ADMIN".equals(role))
                .collect(Collectors.joining(" "));

        Instant instant = Instant.now();
        JwtClaimsSet jwtClaimsSet = JwtClaimsSet.builder()
                .subject(account.getUsername())
                .issuedAt(instant)
                .expiresAt(instant.plus(5, ChronoUnit.MINUTES))
                .issuer(ShopPrincipal.ISSUER)
                .claim("ver", account.credentialVersion())
                .claim("scope", scope)
                .build();

        String jwtAccessToken = jwtEncoder.encode(JwtEncoderParameters.from(jwtClaimsSet)).getTokenValue();

        return ResponseEntity.ok(Map.of("accessToken", jwtAccessToken));
    }

}
