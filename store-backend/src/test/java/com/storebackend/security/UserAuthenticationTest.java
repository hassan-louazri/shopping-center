package com.storebackend.security;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import com.storebackend.config.RsaKeyConfiguration;
import com.storebackend.controller.AuthController;
import com.storebackend.controller.UserController;
import com.storebackend.controller.OrderController;
import com.storebackend.entities.User;
import com.storebackend.entities.Order;
import com.storebackend.exceptions.BadRequestException;
import com.storebackend.models.OrderDTO;
import com.storebackend.models.UserDTO;
import com.storebackend.repository.OrderRepository;
import com.storebackend.repository.UserRepository;
import com.storebackend.service.UserService;
import com.storebackend.service.OrderService;
import org.bson.Document;
import jakarta.servlet.DispatcherType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.NoOpDbRefResolver;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.HashMap;
import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {AuthController.class, UserController.class, OrderController.class}, properties = "rsa.generate-ephemeral-key=true")
@ActiveProfiles("dev")
@Import({SecurityConfig.class, RsaKeyConfiguration.class, UserService.class})
class UserAuthenticationTest {
    private static final String PASSWORD = "password123";
    private static final String HASH = new BCryptPasswordEncoder(12).encode(PASSWORD);
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtDecoder decoder;
    @MockitoBean UserRepository users;
    @MockitoBean OrderRepository orders;
    @MockitoBean OrderService orderService;
    private User alice;
    private User bob;
    private User admin;

    @BeforeEach
    void accounts() {
        alice = account("alice-id", "alice@example.com", "USER");
        bob = account("bob-id", "bob@example.com", "USER");
        admin = account("admin-id", "admin@example.com", "ADMIN");
        when(users.findAll()).thenReturn(List.of(alice, bob, admin));
        when(users.existsById("alice-id")).thenReturn(true);
        when(users.existsById("bob-id")).thenReturn(true);
        when(orders.findByUser(any(), any())).thenReturn(org.springframework.data.domain.Page.empty());
        when(users.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            if (user.getId() == null) user.setId("created-id");
            return user;
        });
    }

    @Test
    void registrationWithBasicProfileNeedsNoDeliveryAddressAndCannotSetARole() throws Exception {
        var body = input("pickup@example.com", PASSWORD).put("role", "ADMIN");
        body.remove("country");
        body.remove("address");
        mvc.perform(post("/api/v1/users?profile=basic").contentType("application/json").content(body.toString()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/users?profile=basic").with(csrf())
                        .contentType("application/json").content(body.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.address").doesNotExist()).andExpect(jsonPath("$.country").doesNotExist());
        body.put("phone", "bad");
        mvc.perform(post("/api/v1/users?profile=basic").with(csrf())
                        .contentType("application/json").content(body.toString()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void currentUserComesFromTheAuthenticatedSubject() throws Exception {
        mvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized());
        String response = mvc.perform(get("/api/v1/users/me").header("Authorization", authorization("jwt", alice)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value("alice-id"))
                .andReturn().getResponse().getContentAsString();
        assertNoCredentials(response);
    }

    @Test
    void demotionAndDeletionInvalidatePreviouslyIssuedStaffTokens() throws Exception {
        String token = authorization("jwt", admin);
        admin.setRole("USER");
        mvc.perform(get("/api/v1/users").header("Authorization", token)).andExpect(status().isUnauthorized());
        when(users.findById(admin.getId())).thenReturn(Optional.empty());
        mvc.perform(get("/api/v1/users").header("Authorization", token)).andExpect(status().isUnauthorized());
        verify(users, never()).findAll();
    }

    @Test
    void accountLookupFailureDoesNotGrantAccessOrRejectValidCredentials() throws Exception {
        String token = authorization("jwt", admin);
        var outage = new DataAccessResourceFailureException("private database details");
        when(users.findById(admin.getId())).thenThrow(outage);
        when(users.findByMail(admin.getMail())).thenThrow(outage);
        for (String header : List.of(token, basic(admin.getMail(), PASSWORD))) {
            mvc.perform(get("/api/v1/users").header("Authorization", header))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.detail").value("Database unavailable; check the result before retrying"));
        }
        mvc.perform(post("/token").param("username", admin.getMail()).param("password", PASSWORD))
                .andExpect(status().isServiceUnavailable());
        verify(users, never()).findAll();
    }

    @Test
    void contactEditsLeaveLoginAndRoleAlone() throws Exception {
        var body = input("different@example.com", "new-password").put("country", "Japan")
                .put("role", "ADMIN").put("address", "Tokyo");
        mvc.perform(put("/api/v1/users/me/contact").header("Authorization", authorization("jwt", alice))
                        .contentType("application/json").content(body.toString()))
                .andExpect(status().isNoContent());
        assertThat(alice.getAddress()).isEqualTo("Tokyo");
        assertThat(alice.getMail()).isEqualTo("alice@example.com");
        assertThat(alice.getRole()).isEqualTo("USER");
        assertThat(alice.getPasswordHash()).isEqualTo(HASH);
    }

    @Test
    void publicRegistrationHashesPasswordAndCannotAssignPrivilegesOrIdentity() throws Exception {
        ObjectNode body = input("new@example.com", PASSWORD);
        body.put("id", "admin-id").put("role", "ADMIN").put("passwordHash", "attacker");
        body.putArray("authorities").add("ADMIN");
        String response = mvc.perform(post("/api/v1/users").with(csrf())
                        .contentType("application/json").content(body.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.id").value("created-id")).andReturn().getResponse().getContentAsString();
        var captured = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(users).save(captured.capture());
        User saved = captured.getValue();
        assertThat(saved.getRole()).isEqualTo("USER");
        assertThat(saved.getPasswordHash()).startsWith("$2a$12$").isNotEqualTo(PASSWORD);
        assertThat(passwords.matches(PASSWORD, saved.getPasswordHash())).isTrue();
        assertNoCredentials(response);
        when(users.findByMail(saved.getMail())).thenReturn(Optional.of(saved));
        var jwt = decoder.decode(login(saved.getMail(), PASSWORD));
        assertThat(jwt.getSubject()).isEqualTo("created-id");
        assertThat(jwt.getClaimAsString("scope")).isEqualTo("USER");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "short", "                                                                         ", "ééééééééééééééééééééééééééééééééééééé"})
    void invalidOrTruncatedPasswordsAreRejected(String password) throws Exception {
        mvc.perform(post("/api/v1/users").with(csrf()).contentType("application/json")
                        .content(input("new@example.com", password).toString()))
                .andExpect(status().isBadRequest());
        verify(users, never()).save(any());
    }

    @Test
    void absentPasswordIsRejected() throws Exception {
        var body = input("new@example.com", PASSWORD);
        body.remove("password");
        mvc.perform(post("/api/v1/users").with(csrf()).contentType("application/json").content(body.toString()))
                .andExpect(status().isBadRequest());
        verify(users, never()).save(any());
    }

    @Test
    void duplicateRegistrationRaceIsRejectedWithoutExposingCredentials() throws Exception {
        when(users.save(any())).thenThrow(new DuplicateKeyException("password=" + HASH));
        String response = mvc.perform(post("/api/v1/users").with(csrf()).contentType("application/json")
                        .content(input("new@example.com", PASSWORD).toString()))
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
        assertNoCredentials(response);
    }

    @Test
    void anonymousUserManagementIsDenied() throws Exception {
        mvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/alice-id")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/alice-id/orders")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/users/alice-id").with(csrf()).contentType("application/json")
                .content(input(alice.getMail(), PASSWORD).toString())).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/users/alice-id").with(csrf())).andExpect(status().isUnauthorized());
        verify(users, never()).save(any());
        verify(users, never()).deleteById(any());
        verifyNoInteractions(orders);
    }

    @Test
    void internalErrorDispatchDoesNotMakeTheErrorPathPublic() throws Exception {
        mvc.perform(get("/error")).andExpect(status().isUnauthorized());
        mvc.perform(get("/error").requestAttr(jakarta.servlet.RequestDispatcher.ERROR_STATUS_CODE, 403)
                        .with(request -> {
                            request.setDispatcherType(DispatcherType.ERROR);
                            return request;
                        })).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"basic", "jwt"})
    void ordinaryUserCannotReadOrModifyAnotherUserOrTheirOrders(String scheme) throws Exception {
        String authorization = authorization(scheme, alice);
        mvc.perform(get("/api/v1/users/bob-id").header("Authorization", authorization)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/users/bob-id/orders").header("Authorization", authorization)).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/users/bob-id").with(csrf()).header("Authorization", authorization)
                        .contentType("application/json").content(input(bob.getMail(), PASSWORD).toString()))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/users/bob-id").with(csrf()).header("Authorization", authorization))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/users").header("Authorization", authorization)).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/users/admin-id").with(csrf()).header("Authorization", authorization)
                        .contentType("application/json").content(input(admin.getMail(), PASSWORD).toString()))
                .andExpect(status().isForbidden());
        verify(users, never()).findById("bob-id");
        verify(users, never()).findById("admin-id");
        verify(users, never()).save(any());
        verify(users, never()).deleteById(any());
        verifyNoInteractions(orders);
    }

    @ParameterizedTest
    @ValueSource(strings = {"basic", "jwt"})
    void ownerCanReadUpdateAndDeleteSelfWithoutEscalatingPrivileges(String scheme) throws Exception {
        String authorization = authorization(scheme, alice);
        String response = mvc.perform(get("/api/v1/users/alice-id").header("Authorization", authorization))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertNoCredentials(response);
        mvc.perform(get("/api/v1/users/alice-id/orders").header("Authorization", authorization))
                .andExpect(status().isOk());
        ObjectNode body = input(alice.getMail(), "replacement123");
        body.put("id", "admin-id").put("role", "ADMIN").put("passwordHash", "attacker");
        mvc.perform(put("/api/v1/users/alice-id").with(csrf()).header("Authorization", authorization)
                        .contentType("application/json").content(body.toString()))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        assertThat(alice.getId()).isEqualTo("alice-id");
        assertThat(alice.getRole()).isEqualTo("USER");
        assertThat(passwords.matches("replacement123", alice.getPasswordHash())).isTrue();
        mvc.perform(get("/api/v1/users/me").header("Authorization", authorization))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/token").param("username", alice.getMail()).param("password", PASSWORD))
                .andExpect(status().isUnauthorized());
        String current = "Bearer " + login(alice.getMail(), "replacement123");
        mvc.perform(get("/api/v1/users").header("Authorization", current)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/users/alice-id").header("Authorization", current)).andExpect(status().isNoContent());
        verify(users).deleteById("alice-id");
    }

    @ParameterizedTest
    @ValueSource(strings = {"basic", "jwt"})
    void adminCanManageAnotherAccountWithoutExposingOrChangingItsRole(String scheme) throws Exception {
        String authorization = authorization(scheme, admin);
        String list = mvc.perform(get("/api/v1/users").header("Authorization", authorization))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertNoCredentials(list);
        String detail = mvc.perform(get("/api/v1/users/bob-id").header("Authorization", authorization))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertNoCredentials(detail);
        mvc.perform(get("/api/v1/users/bob-id/orders").header("Authorization", authorization)).andExpect(status().isOk());
        mvc.perform(put("/api/v1/users/bob-id").with(csrf()).header("Authorization", authorization)
                        .contentType("application/json").content(input(bob.getMail(), PASSWORD).toString()))
                .andExpect(status().isNoContent());
        assertThat(bob.getRole()).isEqualTo("USER");
        mvc.perform(delete("/api/v1/users/bob-id").with(csrf()).header("Authorization", authorization))
                .andExpect(status().isNoContent());
        verify(users).deleteById("bob-id");
    }

    @ParameterizedTest
    @ValueSource(strings = {"basic", "jwt"})
    void directOrderRoutesCannotBypassUserOwnershipChecks(String scheme) throws Exception {
        when(orderService.getOrder("own-order")).thenReturn(new Order("alice-id", new HashMap<>(), BigDecimal.ZERO, BigDecimal.ZERO));
        when(orderService.getOrder("other-order")).thenReturn(new Order("bob-id", new HashMap<>(), BigDecimal.ZERO, BigDecimal.ZERO));
        when(orderService.getOrder("missing-order")).thenThrow(new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Order not found"));
        when(orderService.newOrder(any())).thenReturn(new Order("alice-id", new HashMap<>(), BigDecimal.ZERO, BigDecimal.ZERO));
        String authorization = authorization(scheme, alice);
        mvc.perform(get("/api/v1/orders/own-order").header("Authorization", authorization)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/orders/other-order").header("Authorization", authorization)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/orders/missing-order").header("Authorization", authorization)).andExpect(status().isNotFound());
        var body = mapper.createObjectNode().put("user", "bob-id").put("subtotal", 0).put("shippingCost", 0);
        body.putObject("products");
        mvc.perform(post("/api/v1/orders").with(csrf()).header("Authorization", authorization)
                        .contentType("application/json").content(body.toString()))
                .andExpect(status().isForbidden());
        verify(orderService, never()).newOrder(any());
        body.put("user", "alice-id");
        mvc.perform(post("/api/v1/orders").with(csrf()).header("Authorization", authorization)
                        .contentType("application/json").content(body.toString()))
                .andExpect(status().isCreated());
        verify(orderService).newOrder(any(OrderDTO.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"basic", "jwt"})
    void administratorCanAccessDirectOrdersForAnotherUser(String scheme) throws Exception {
        when(orderService.getOrder("other-order")).thenReturn(new Order("bob-id", new HashMap<>(), BigDecimal.ZERO, BigDecimal.ZERO));
        when(orderService.newOrder(any())).thenReturn(new Order("bob-id", new HashMap<>(), BigDecimal.ZERO, BigDecimal.ZERO));
        String authorization = authorization(scheme, admin);
        mvc.perform(get("/api/v1/orders/other-order").header("Authorization", authorization)).andExpect(status().isOk());
        var body = mapper.createObjectNode().put("user", "bob-id").put("subtotal", 0).put("shippingCost", 0);
        body.putObject("products");
        mvc.perform(post("/api/v1/orders").with(csrf()).header("Authorization", authorization)
                        .contentType("application/json").content(body.toString()))
                .andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"plaintext", "bcrypt-looking"})
    void legacyPasswordFieldNeverAuthenticatesEvenWhenItLooksLikeAHash(String format) throws Exception {
        String legacy = "plaintext".equals(format) ? PASSWORD : HASH;
        var converter = new MappingMongoConverter(NoOpDbRefResolver.INSTANCE, new MongoMappingContext());
        converter.afterPropertiesSet();
        User old = converter.read(User.class, new Document("_id", "legacy-id")
                .append("mail", "legacy@example.com").append("password", legacy).append("role", "ADMIN"));
        assertThat(old.getPasswordHash()).isNull();
        when(users.findByMail(old.getMail())).thenReturn(Optional.of(old));
        mvc.perform(post("/token").param("username", old.getMail()).param("password", legacy))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users").header("Authorization", basic(old.getMail(), legacy)))
                .andExpect(status().isUnauthorized());
        verify(users, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"plaintext", "{noop}password123", "$2a$12$broken"})
    void malformedOrPlaintextHashFieldFailsClosed(String hash) throws Exception {
        alice.setPasswordHash(hash);
        mvc.perform(post("/token").param("username", alice.getMail()).param("password", PASSWORD))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/alice-id").header("Authorization", basic(alice.getMail(), PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownDatabaseRoleCannotGrantAuthorities() throws Exception {
        alice.setRole("SUPERUSER");
        mvc.perform(post("/token").param("username", alice.getMail()).param("password", PASSWORD))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginCannotSilentlyTruncateOverlongPasswords() throws Exception {
        String password = "a".repeat(72);
        alice.setPasswordHash(passwords.encode(password));
        String overlong = password + "suffix";
        mvc.perform(post("/token").param("username", alice.getMail()).param("password", overlong))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/alice-id").header("Authorization", basic(alice.getMail(), overlong)))
                .andExpect(status().isUnauthorized());
        assertThat(decoder.decode(login(alice.getMail(), password)).getSubject()).isEqualTo("alice-id");
    }

    @Test
    void emailChangesCannotTakeOverAnotherAccountAndPreservePrincipalId() throws Exception {
        String authorization = authorization("jwt", alice);
        mvc.perform(put("/api/v1/users/alice-id").header("Authorization", authorization).contentType("application/json")
                        .content(input(bob.getMail(), PASSWORD).toString())).andExpect(status().isBadRequest());
        verify(users, never()).save(any());
        mvc.perform(put("/api/v1/users/alice-id").header("Authorization", authorization).contentType("application/json")
                        .content(input("renamed@example.com", PASSWORD).toString())).andExpect(status().isNoContent());
        when(users.findByMail("alice@example.com")).thenReturn(Optional.empty());
        when(users.findByMail(alice.getMail())).thenReturn(Optional.of(alice));
        assertThat(decoder.decode(login(alice.getMail(), PASSWORD)).getSubject()).isEqualTo("alice-id");
        mvc.perform(get("/api/v1/users/alice-id").header("Authorization", basic(alice.getMail(), PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void requestAndEntitySerializationDoNotExposePasswords() throws Exception {
        var input = new UserDTO("Alice", PASSWORD, alice.getMail(), "0123456789", "USA", "Address");
        assertNoCredentials(mapper.writeValueAsString(input));
        assertNoCredentials(mapper.writeValueAsString(alice));
        assertThat(input.toString()).doesNotContain(PASSWORD);
    }

    private User account(String id, String mail, String role) {
        User user = new User(new UserDTO(id, PASSWORD, mail, "0123456789", "USA", "Address"));
        user.setId(id);
        user.setRole(role);
        user.setPasswordHash(HASH);
        when(users.findByMail(mail)).thenReturn(Optional.of(user));
        when(users.findById(id)).thenReturn(Optional.of(user));
        return user;
    }

    private ObjectNode input(String mail, String password) {
        return mapper.createObjectNode().put("name", "Name").put("password", password)
                .put("mail", mail).put("phone", "0123456789").put("country", "USA").put("address", "Address");
    }

    private String login(String mail, String password) throws Exception {
        String response = mvc.perform(post("/token").param("username", mail).param("password", password))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).get("accessToken").asString();
    }

    private String authorization(String scheme, User user) throws Exception {
        return "basic".equals(scheme) ? basic(user.getMail(), PASSWORD) : "Bearer " + login(user.getMail(), PASSWORD);
    }

    private String basic(String mail, String password) {
        return "Basic " + Base64.getEncoder().encodeToString((mail + ":" + password).getBytes(StandardCharsets.UTF_8));
    }

    private void assertNoCredentials(String response) {
        assertThat(response).doesNotContain("password", "passwordHash", PASSWORD, HASH, "replacement123");
    }
}
