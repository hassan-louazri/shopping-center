package com.storebackend.orderTests;

import com.storebackend.config.DeliveryCountries;
import com.storebackend.config.RsaKeyConfiguration;
import com.storebackend.controller.OrderController;
import com.storebackend.controller.ProductController;
import com.storebackend.entities.Order;
import com.storebackend.entities.Product;
import com.storebackend.entities.User;
import com.storebackend.repository.OrderRepository;
import com.storebackend.repository.ProductRepository;
import com.storebackend.repository.UserRepository;
import com.storebackend.security.SecurityConfig;
import com.storebackend.service.OrderService;
import com.storebackend.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {OrderController.class, ProductController.class}, properties = "rsa.generate-ephemeral-key=true")
@ActiveProfiles("dev")
@Import({DeliveryCountries.class, SecurityConfig.class, RsaKeyConfiguration.class, OrderService.class})
class OrderSecurityTest {
    private static final String HASH = new BCryptPasswordEncoder(12).encode("password123");
    @Autowired MockMvc mvc;
    @Autowired JwtEncoder encoder;
    @MockitoBean OrderRepository orders;
    @MockitoBean ProductRepository products;
    @MockitoBean UserRepository users;
    @MockitoBean MongoTemplate mongo;
    @MockitoBean ProductService inventory;

    @BeforeEach void fixtures() {
        for (String id : new String[]{"owner", "admin"}) {
            User user = new User();
            user.setId(id);
            user.setPasswordHash(HASH);
            user.setRole(id.equals("admin") ? "ADMIN" : "USER");
            when(users.findByMail(id + "@example.com")).thenReturn(Optional.of(user));
            when(users.findById(id)).thenReturn(Optional.of(user));
        }
        Order order = new Order("other", Map.of("a", 1), BigDecimal.ONE, BigDecimal.ZERO);
        order.setVersion(0L);
        when(orders.findById("other-order")).thenReturn(Optional.of(order));
    }

    @Test void shoppersCanBrowseWithoutSigningInButCannotChangeInventory() throws Exception {
        Product item = new Product("demo", "Lamp", BigDecimal.TEN, "", 2);
        when(inventory.getProducts("", "", "featured", false, 0, 24))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(java.util.List.of(item)));
        when(inventory.getProduct("demo")).thenReturn(item);
        mvc.perform(get("/api/v1/products")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Lamp"));
        mvc.perform(get("/api/v1/products/demo")).andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(10));
        mvc.perform(delete("/api/v1/products/demo").with(csrf())).andExpect(status().isUnauthorized());
        verify(inventory, never()).deleteProduct(any());
    }

    @Test void anonymousOrderReadsAndMutationsAreDenied() throws Exception {
        mvc.perform(get("/api/v1/orders/other-order")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/orders").with(csrf()).contentType("application/json").content(basket("owner")))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/orders/other-order").with(csrf()).contentType("application/json").content(basket("owner")))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/orders/other-order").with(csrf())).andExpect(status().isUnauthorized());
        verifyNoInteractions(mongo);
    }

    @ParameterizedTest @ValueSource(strings = {"basic", "jwt"})
    void customersCannotReadTheWorkQueueOrRecordPayment(String scheme) throws Exception {
        var auth = authorization(scheme, "owner");
        mvc.perform(get("/api/v1/orders").header("Authorization", auth)).andExpect(status().isForbidden());
        mvc.perform(patch("/api/v1/orders/other-order/status").with(csrf()).header("Authorization", auth)
                .contentType("application/json").content("{\"status\":\"COMPLETED\",\"version\":0,\"cashReceived\":true}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(orders, mongo);
    }

    @Test void queueAndPaymentRequireAnAdministratorEvenOnUnauthenticatedRequests() throws Exception {
        mvc.perform(get("/api/v1/orders")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/v1/orders/other-order/status").with(csrf()).contentType("application/json")
                .content("{\"status\":\"READY\",\"version\":0}")).andExpect(status().isUnauthorized());
        verifyNoInteractions(orders, mongo);
    }

    @ParameterizedTest @ValueSource(strings = {"missing", "basic", "bearer"})
    void authenticationErrorsUseProblemDetailsAndKeepChallenges(String kind) throws Exception {
        var request = get("/api/v1/orders/other-order");
        if (kind.equals("basic")) request.header("Authorization", "Basic " +
                Base64.getEncoder().encodeToString("owner:wrong".getBytes(StandardCharsets.UTF_8)));
        if (kind.equals("bearer")) request.header("Authorization", "Bearer invalid-token");
        mvc.perform(request).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(401)).andExpect(jsonPath("$.detail").value("Invalid credentials"))
                .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.startsWith(
                        kind.equals("bearer") ? "Bearer" : "Basic")));
    }

    @Test void csrfErrorsUseProblemDetails() throws Exception {
        mvc.perform(post("/api/v1/orders").header("Authorization", authorization("basic", "owner"))
                        .contentType("application/json").content(basket("owner")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value("Access denied"));
        verifyNoInteractions(mongo);
    }

    @ParameterizedTest @ValueSource(strings = {"basic", "jwt"})
    void missingOrderUserIsInvalidInputWithoutWeakeningOwnership(String scheme) throws Exception {
        for (String body : new String[]{"{\"products\":{\"a\":1}}",
                "{\"user\":null,\"products\":{\"a\":1}}", "{\"user\":\" \",\"products\":{\"a\":1}}"}) {
            mvc.perform(post("/api/v1/orders").with(csrf()).header("Authorization", authorization(scheme, "owner"))
                            .contentType("application/json").content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        }
        verify(orders, never()).save(any());
        verifyNoInteractions(mongo);
    }

    @ParameterizedTest @ValueSource(strings = {"basic", "jwt"})
    void otherUsersCannotReadReplaceCancelOrCreateOrdersForAnotherUser(String scheme) throws Exception {
        String authorization = authorization(scheme, "owner");
        mvc.perform(get("/api/v1/orders/other-order").header("Authorization", authorization)).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/orders/other-order").with(csrf()).header("Authorization", authorization)
                        .contentType("application/json").content(basket("other"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/orders/other-order").with(csrf()).header("Authorization", authorization)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/orders").with(csrf()).header("Authorization", authorization)
                        .contentType("application/json").content(basket("other"))).andExpect(status().isForbidden());
        verifyNoInteractions(mongo);
        verify(orders, never()).save(any());
    }

    @ParameterizedTest @ValueSource(strings = {"basic", "jwt"})
    void ordinaryUsersCannotModifyInventory(String scheme) throws Exception {
        String authorization = authorization(scheme, "owner");
        String body = "{\"name\":\"Item\",\"price\":1.25,\"quantity\":5}";
        mvc.perform(post("/api/v1/products").with(csrf()).header("Authorization", authorization).contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/products/a").with(csrf()).header("Authorization", authorization).contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/products/a").with(csrf()).header("Authorization", authorization)).andExpect(status().isForbidden());
        verifyNoInteractions(inventory);
    }

    @ParameterizedTest @ValueSource(strings = {"basic", "jwt"})
    void administratorCanReadAndMutateInventory(String scheme) throws Exception {
        String authorization = authorization(scheme, "admin");
        mvc.perform(get("/api/v1/orders/other-order").header("Authorization", authorization)).andExpect(status().isOk());
        mvc.perform(put("/api/v1/products/a").with(csrf()).header("Authorization", authorization)
                        .contentType("application/json").content("{\"name\":\"Item\",\"price\":1.25,\"quantity\":0,\"version\":1}"))
                .andExpect(status().isNoContent());
        verify(inventory).updateProduct(eq("a"), any());
    }

    @ParameterizedTest @ValueSource(strings = {"1.5", "2147483648", "null", "0", "-1"})
    void invalidQuantitiesReturnBadRequest(String quantity) throws Exception {
        mvc.perform(post("/api/v1/orders").header("Authorization", authorization("jwt", "owner"))
                        .contentType("application/json").content("{\"user\":\"owner\",\"products\":{\"a\":" + quantity + "}}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(mongo);
        verify(orders, never()).save(any());
    }

    @Test void clientAmountsAreIgnoredAndServerTotalsAreReturned() throws Exception {
        when(users.recordOrder("owner")).thenReturn(1L);
        when(products.findById("a")).thenReturn(Optional.of(new Product("Item", new BigDecimal("0.10"), "", 2)));
        when(mongo.updateFirst(any(), any(), eq(Product.class)))
                .thenReturn(com.mongodb.client.result.UpdateResult.acknowledged(1, 1L, null));
        when(orders.save(any())).thenAnswer(call -> call.getArgument(0));
        mvc.perform(post("/api/v1/orders").header("Authorization", authorization("jwt", "owner"))
                        .contentType("application/json").content("{\"user\":\"owner\",\"products\":{\"a\":2},\"subtotal\":-999,\"shippingCost\":-99,\"total\":0}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.subtotal").value(0.20))
                .andExpect(jsonPath("$.shippingCost").value(0)).andExpect(jsonPath("$.total").value(0.20));
    }

    @Test void checkoutUsesTheAuthenticatedUserAndIgnoresInjectedPaymentAndStatus() throws Exception {
        String body = """
                {"requestId":"11111111-1111-4111-8111-111111111111","user":"other","method":"PICKUP",
                 "contact":{"name":"Client","phone":"0123456789"},"shippingCost":0,"currency":"EUR",
                 "pickup":"Studio pickup by appointment","items":{"a":{"quantity":2,"name":"Item","price":0.10}},
                 "payment":"PAID","status":"COMPLETED"}
                """;
        mvc.perform(post("/api/v1/orders/checkout").with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isUnauthorized());
        when(users.recordOrder("owner")).thenReturn(1L);
        when(products.findById("a")).thenReturn(Optional.of(new Product("Item", new BigDecimal("0.10"), "", 2)));
        when(mongo.updateFirst(any(), any(), eq(Product.class)))
                .thenReturn(com.mongodb.client.result.UpdateResult.acknowledged(1, 1L, null));
        when(orders.insert(any(Order.class))).thenAnswer(call -> call.getArgument(0));
        mvc.perform(post("/api/v1/orders/checkout").header("Authorization", authorization("jwt", "owner"))
                        .contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user").value("owner"))
                .andExpect(jsonPath("$.payment").value("DUE")).andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.total").value(0.20));
        verify(users, never()).recordOrder("other");
    }

    private String basket(String user) { return "{\"user\":\"" + user + "\",\"products\":{\"a\":2},\"version\":0}"; }
    private String authorization(String scheme, String id) {
        if (scheme.equals("basic")) return "Basic " + Base64.getEncoder().encodeToString((id + "@example.com:password123").getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(JwtClaimsSet.builder().subject(id).issuer("Store_Hsina")
                .issuedAt(now).expiresAt(now.plusSeconds(300)).claim("scope", id.equals("admin") ? "USER ADMIN" : "USER").build())).getTokenValue();
    }
}
