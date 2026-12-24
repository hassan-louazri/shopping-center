package com.storebackend.security;

import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import com.storebackend.config.RsakeysConfig;
import com.storebackend.repository.UserRepository;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;
import java.time.Duration;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
    private RsakeysConfig rsakeysConfig;
    private PasswordEncoder passwordEncoder;

    public SecurityConfig(RsakeysConfig rsakeysConfig, PasswordEncoder passwordEncoder) {
        this.rsakeysConfig = rsakeysConfig;
        this.passwordEncoder = passwordEncoder;
    }

    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService){
        var authProvider = new DaoAuthenticationProvider(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(authProvider);
    }

    @Bean
    public UserDetailsService userDetailsService(UserRepository repository){
        return mail -> {
            var user = repository.findByMail(mail)
                    .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
            // Legacy password fields are never used, even if they look like BCrypt.
            String hash = user.getPasswordHash();
            if (user.getId() == null || hash == null
                    || !hash.matches("\\$2[aby]\\$(1[0-9]|2[0-9]|3[01])\\$[./A-Za-z0-9]{53}")
                    || !("USER".equals(user.getRole()) || "ADMIN".equals(user.getRole()))) {
                throw new UsernameNotFoundException("Invalid credentials");
            }
            return new ShopPrincipal(user);
        };
    }
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity httpSecurity, UserRepository repository,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) throws Exception {
        var bearerChallenge = new BearerTokenAuthenticationEntryPoint();
        var bearerDenied = new BearerTokenAccessDeniedHandler();
        AuthenticationEntryPoint basicErrors = (request, response, exception) -> {
            response.setHeader("WWW-Authenticate", "Basic realm=\"Realm\"");
            errors.resolveException(request, response, null, exception);
        };
        AuthenticationEntryPoint bearerErrors = (request, response, exception) -> {
            bearerChallenge.commence(request, response, exception);
            errors.resolveException(request, response, null, exception);
        };
        AccessDeniedHandler deniedErrors = (request, response, exception) -> {
            bearerDenied.handle(request, response, exception);
            errors.resolveException(request, response, null, exception);
        };
        var authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthorityPrefix("");
        var authentication = new JwtAuthenticationConverter();
        authentication.setJwtGrantedAuthoritiesConverter(jwt -> {
            String id = jwt.getSubject();
            if (id == null || id.isBlank()) throw new InvalidBearerTokenException("Missing account");
            var granted = authorities.convert(jwt);
            String role = granted.stream().anyMatch(a -> "ADMIN".equals(a.getAuthority())) ? "ADMIN" : "USER";
            // Tokens predating credential versions correspond to unchanged accounts.
            String version = jwt.hasClaim("ver") ? jwt.getClaimAsString("ver") : "0";
            try {
                repository.findById(id)
                        .filter(user -> role.equals(user.getRole()))
                        .filter(user -> Long.toString(user.getCredentialVersion()).equals(version))
                        .orElseThrow(() -> new InvalidBearerTokenException("Account access changed"));
            } catch (DataAccessException failure) {
                throw new OAuth2AuthenticationException(new OAuth2Error("temporarily_unavailable"), failure);
            }
            return granted;
        });
        var csrfHandler = new CsrfTokenRequestAttributeHandler();
        csrfHandler.setCsrfRequestAttributeName(null);
        return httpSecurity
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(csrfHandler)
                        .ignoringRequestMatchers("/token")
                        .ignoringRequestMatchers(request -> {
                            String authorization = request.getHeader("Authorization");
                            return authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7);
                        }))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/token", "/api/v1/users").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health/liveness", "/actuator/health/readiness").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/shop", "/api/v1/shop/countries",
                                "/api/v1/products", "/api/v1/products/*").permitAll()
                        .anyRequest().authenticated())
                .sessionManagement(sess->sess.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errorsConfig -> errorsConfig
                        .authenticationEntryPoint(basicErrors).accessDeniedHandler(deniedErrors))
                .oauth2ResourceServer((oauth2) -> oauth2
                        .authenticationEntryPoint(bearerErrors).accessDeniedHandler(deniedErrors)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(authentication)))
                .httpBasic(basic -> basic.authenticationEntryPoint(basicErrors))
                .build();
    }
    @Bean
    JwtDecoder jwtDecoder(){
        var decoder = NimbusJwtDecoder.withPublicKey(rsakeysConfig.publicKey()).build();
        var time = new JwtTimestampValidator(Duration.ZERO);
        time.setAllowEmptyExpiryClaim(false);
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(
                new JwtIssuerValidator(ShopPrincipal.ISSUER), time));
        return decoder;
    }
    @Bean
    JwtEncoder jwtEncoder(){
        JWK jwk= new RSAKey.Builder(rsakeysConfig.publicKey()).privateKey(rsakeysConfig.privateKey()).build();
        JWKSource<SecurityContext> jwkSource= new ImmutableJWKSet<>(new JWKSet(jwk));
        return new NimbusJwtEncoder(jwkSource);
    }

}
