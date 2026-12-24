package com.storebackend.security;

import tools.jackson.databind.ObjectMapper;
import com.storebackend.config.RsaKeyConfiguration;
import com.storebackend.controller.AuthController;
import com.storebackend.controller.UserController;
import com.storebackend.service.UserService;
import com.storebackend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AuthController.class, UserController.class}, properties = "rsa.generate-ephemeral-key=true")
@ActiveProfiles("dev")
@Import({SecurityConfig.class, RsaKeyConfiguration.class, JwtSecurityTest.ProtectedEndpoint.class})
class JwtSecurityTest {
    private static final String PASSWORD_HASH = new BCryptPasswordEncoder(12).encode("1234");
    @Autowired
    MockMvc mvc;
    @Autowired
    JwtEncoder encoder;
    @Autowired
    JwtDecoder decoder;
    @Autowired
    ObjectMapper mapper;
    @MockitoBean
    UserService userService;
    @MockitoBean
    UserRepository userRepository;
    @BeforeEach
    void databaseAccounts() {
        for (String id : new String[]{"anas", "hassan"}) {
            var user = new com.storebackend.entities.User();
            user.setId(id);
            user.setRole("anas".equals(id) ? "ADMIN" : "USER");
            user.setPasswordHash(PASSWORD_HASH);
            when(userRepository.findByMail(id + "@example.com")).thenReturn(Optional.of(user));
            when(userRepository.findById(id)).thenReturn(Optional.of(user));
        }
    }

    @Test
    void tokenEndpointPreservesResponseClaimsAndBearerAuthentication() throws Exception {
        String token = login();
        var jwt = decoder.decode(token);
        assertThat(jwt.getHeaders().get("alg")).isEqualTo("RS256");
        assertThat(jwt.getSubject()).isEqualTo("anas");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("Store_Hsina");
        assertThat(jwt.getClaimAsString("scope").split(" ")).containsExactlyInAnyOrder("USER", "ADMIN");
        assertThat(ChronoUnit.SECONDS.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(300);
        mvc.perform(get("/jwt-test-protected").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(content().string("anas"));
    }

    @Test
    void invalidCredentialsStillReturnUnauthorized() throws Exception {
        mvc.perform(post("/token").param("username", "anas@example.com").param("password", "wrong"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointRequiresAuthentication() throws Exception {
        mvc.perform(get("/jwt-test-protected")).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"basic", "jwt"})
    void adminAuthoritiesAndMethodAuthorizationAgree(String scheme) throws Exception {
        String authorization = authorization(scheme, "anas");
        mvc.perform(get("/jwt-test-authorities").header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(content().string(
                        scheme.equals("basic") ? "ADMIN FACTOR_PASSWORD USER" : "ADMIN FACTOR_BEARER USER"));
        mvc.perform(get("/api/v1/users").header("Authorization", authorization))
                .andExpect(status().isOk());
        verify(userService).getAllUsers();
    }

    @ParameterizedTest
    @ValueSource(strings = {"basic", "jwt"})
    void ordinaryUserCannotInvokeAdminMethod(String scheme) throws Exception {
        String authorization = authorization(scheme, "hassan");
        mvc.perform(get("/jwt-test-authorities").header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(content().string(
                        scheme.equals("basic") ? "FACTOR_PASSWORD USER" : "FACTOR_BEARER USER"));
        mvc.perform(get("/api/v1/users").header("Authorization", authorization))
                .andExpect(status().isForbidden());
        verifyNoInteractions(userService);
    }

    @Test
    void basicWritesRequireCsrf() throws Exception {
        mvc.perform(post("/jwt-test-protected").with(httpBasic("anas@example.com", "1234")))
                .andExpect(status().isForbidden());
        var response = mvc.perform(get("/jwt-test-protected").with(httpBasic("anas@example.com", "1234")))
                .andExpect(status().isOk()).andReturn().getResponse();
        var cookie = response.getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        mvc.perform(post("/jwt-test-protected").with(httpBasic("anas@example.com", "1234"))
                        .cookie(cookie).header("X-XSRF-TOKEN", "wrong"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/jwt-test-protected").with(httpBasic("anas@example.com", "1234"))
                        .cookie(cookie).header("X-XSRF-TOKEN", cookie.getValue()))
                .andExpect(status().isOk()).andExpect(content().string("anas"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Bearer", "bearer"})
    void bearerWritesRemainStatelessWithoutCsrf(String scheme) throws Exception {
        mvc.perform(post("/jwt-test-protected").header("Authorization", scheme + " " + login()))
                .andExpect(status().isOk()).andExpect(content().string("anas"));
    }

    @Test
    void tokenSubpathsAreNotPublic() throws Exception {
        mvc.perform(get("/token/other")).andExpect(status().isUnauthorized());
    }

    @Test
    void tamperedClaimsAreRejectedByDecoderAndBearerFilter() throws Exception {
        String[] parts = login().split("\\.");
        var claims = mapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
        ((tools.jackson.databind.node.ObjectNode) claims).put("sub", "attacker");
        parts[1] = Base64.getUrlEncoder().withoutPadding().encodeToString(
                mapper.writeValueAsString(claims).getBytes(StandardCharsets.UTF_8));
        String tampered = String.join(".", parts);
        assertThatThrownBy(() -> decoder.decode(tampered)).isInstanceOf(JwtException.class);
        mvc.perform(get("/jwt-test-protected").header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void differentVerificationKeyRejectsSignature() throws Exception {
        String token = login();
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var other = NimbusJwtDecoder.withPublicKey((RSAPublicKey) generator.generateKeyPair().getPublic()).build();
        assertThatThrownBy(() -> other.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void signedTokensRequireTheShopIssuerAndExpiry() {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().subject("anas").issuedAt(now).claim("scope", "USER ADMIN");
        String noExpiry = encoder.encode(JwtEncoderParameters.from(claims.issuer("Store_Hsina").build())).getTokenValue();
        String otherShop = encoder.encode(JwtEncoderParameters.from(claims.issuer("other")
                .expiresAt(now.plusSeconds(300)).build())).getTokenValue();
        assertThatThrownBy(() -> decoder.decode(noExpiry)).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> decoder.decode(otherShop)).isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        Instant issued = Instant.now().minusSeconds(301);
        String expired = encoder.encode(JwtEncoderParameters.from(JwtClaimsSet.builder()
                .subject("anas").issuer("Store_Hsina").issuedAt(issued).expiresAt(issued.plusSeconds(300))
                .claim("scope", "USER ADMIN").build())).getTokenValue();
        assertThatThrownBy(() -> decoder.decode(expired)).isInstanceOf(JwtException.class);
        mvc.perform(get("/jwt-test-protected").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    private String login() throws Exception {
        return login("anas");
    }

    private String login(String username) throws Exception {
        String response = mvc.perform(post("/token").param("username", username + "@example.com").param("password", "1234"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var json = mapper.readTree(response);
        assertThat(json.size()).isEqualTo(1);
        return json.get("accessToken").asString();
    }

    private String authorization(String scheme, String username) throws Exception {
        return "basic".equals(scheme)
                ? "Basic " + Base64.getEncoder().encodeToString((username + "@example.com:1234").getBytes(StandardCharsets.UTF_8))
                : "Bearer " + login(username);
    }

    @RestController
    static class ProtectedEndpoint {
        @GetMapping("/jwt-test-protected")
        String principal(Authentication authentication) {
            return authentication.getName();
        }

        @PostMapping("/jwt-test-protected")
        String write(Authentication authentication) {
            return authentication.getName();
        }

        @GetMapping("/jwt-test-authorities")
        String authorities(Authentication authentication) {
            return authentication.getAuthorities().stream().map(authority -> authority.getAuthority())
                    .sorted().collect(Collectors.joining(" "));
        }
    }
}
