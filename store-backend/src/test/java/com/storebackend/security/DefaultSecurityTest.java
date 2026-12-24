package com.storebackend.security;

import com.storebackend.config.RsaKeyConfiguration;
import com.storebackend.controller.UserController;
import com.storebackend.entities.User;
import com.storebackend.service.UserService;
import com.storebackend.repository.UserRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, RsaKeyConfiguration.class})
class DefaultSecurityTest {
    private static Path directory;
    @Autowired
    MockMvc mvc;
    @Autowired
    JwtEncoder encoder;
    @MockitoBean
    UserService userService;
    @MockitoBean
    UserRepository userRepository;

    @DynamicPropertySource
    static void externalKeys(DynamicPropertyRegistry properties) throws Exception {
        directory = Files.createTempDirectory("store-security-test-");
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        Path publicKey = writePem("public.pem", "PUBLIC KEY", pair.getPublic().getEncoded());
        Path privateKey = writePem("private.pem", "PRIVATE KEY", pair.getPrivate().getEncoded());
        properties.add("rsa.public-key", () -> publicKey.toUri().toString());
        properties.add("rsa.private-key", () -> privateKey.toUri().toString());
        properties.add("rsa.generate-ephemeral-key", () -> "false");
    }

    @AfterAll
    static void removeKeys() throws Exception {
        if (directory != null) {
            Files.deleteIfExists(directory.resolve("private.pem"));
            Files.deleteIfExists(directory.resolve("public.pem"));
            Files.deleteIfExists(directory);
        }
    }

    @Test
    void anonymousRequestsAreRejected() throws Exception {
        mvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized());
        verifyNoInteractions(userService);
    }

    @Test
    void developmentCredentialsAreUnavailable() throws Exception {
        mvc.perform(get("/api/v1/users").with(httpBasic("anas", "1234")))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(userService);
    }

    @Test
    void externalKeysVerifyAdminJwt() throws Exception {
        mvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + token("ADMIN")))
                .andExpect(status().isOk());
        verify(userService).getAllUsers();
    }

    @Test
    void signedOrdinaryUserCannotInvokeAdminMethod() throws Exception {
        mvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + token("USER")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(userService);
    }

    @Test
    void invalidBearerTokenIsRejected() throws Exception {
        mvc.perform(get("/api/v1/users").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(userService);
    }

    private String token(String scope) {
        var account = new User();
        account.setRole(scope);
        when(userRepository.findById("external-user")).thenReturn(Optional.of(account));
        Instant now = Instant.now();
        return encoder.encode(JwtEncoderParameters.from(JwtClaimsSet.builder()
                .subject("external-user").issuer("Store_Hsina").issuedAt(now).expiresAt(now.plusSeconds(300))
                .claim("scope", scope).build())).getTokenValue();
    }

    private static Path writePem(String name, String type, byte[] encoded) throws Exception {
        return Files.writeString(directory.resolve(name), "-----BEGIN " + type + "-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(encoded)
                + "\n-----END " + type + "-----\n");
    }
}
