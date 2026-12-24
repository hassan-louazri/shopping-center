package com.storebackend.controller;

import com.storebackend.config.DeliveryCountries;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import com.mongodb.MongoException;
import com.storebackend.entities.Order;
import com.storebackend.repository.OrderRepository;
import com.storebackend.repository.ProductRepository;
import com.storebackend.repository.UserRepository;
import com.storebackend.security.TestSecurityConfig;
import com.storebackend.service.OrderService;
import com.storebackend.service.ProductService;
import com.storebackend.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({UserController.class, ProductController.class, OrderController.class, AuthController.class})
@Import({DeliveryCountries.class, TestSecurityConfig.class, UserService.class, ProductService.class, OrderService.class})
class ApiValidationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @MockitoBean UserRepository users;
    @MockitoBean ProductRepository products;
    @MockitoBean OrderRepository orders;
    @MockitoBean MongoTemplate mongo;
    @MockitoBean AuthenticationManager authentication;
    @MockitoBean JwtEncoder encoder;

    @ParameterizedTest
    @ValueSource(strings = {"name", "password", "mail", "phone", "country", "address"})
    void rejectsMissingNullAndBlankUserFieldsOnCreationAndUpdate(String field) throws Exception {
        for (String kind : new String[]{"missing", "null", "empty", "blank"}) {
            ObjectNode body = validUser();
            switch (kind) {
                case "missing" -> body.remove(field);
                case "null" -> body.putNull(field);
                case "empty" -> body.put(field, "");
                case "blank" -> body.put(field, "   ");
            }
            problem(send(post("/api/v1/users"), body.toString()), 400);
            problem(send(put("/api/v1/users/owner"), body.toString()), 400);
        }
        verifyNoInteractions(users, orders, products, mongo);
    }

    @ParameterizedTest
    @CsvSource({"password,short", "mail,wrong@com", "phone,123", "phone,+0123456789", "country,Unknown"})
    void rejectsInvalidUserFields(String field, String value) throws Exception {
        ObjectNode body = validUser().put(field, value);
        problem(send(post("/api/v1/users"), body.toString()), 400);
        problem(send(put("/api/v1/users/owner"), body.toString()), 400);
        verifyNoInteractions(users, orders);
    }

    @ParameterizedTest
    @ValueSource(strings = {"name", "price", "quantity"})
    void rejectsMissingAndNullProductFieldsForBothMutations(String field) throws Exception {
        for (boolean missing : new boolean[]{true, false}) {
            ObjectNode body = mapper.createObjectNode().put("name", "Product").put("price", 1.25).put("quantity", 2);
            if (missing) body.remove(field); else body.putNull(field);
            problem(send(post("/api/v1/products"), body.toString()), 400);
            problem(send(put("/api/v1/products/product"), body.toString()), 400);
        }
        verifyNoInteractions(products, mongo);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"name\":\" \" ,\"price\":1,\"quantity\":1}",
            "{\"name\":\"P\",\"price\":0,\"quantity\":1}",
            "{\"name\":\"P\",\"price\":-1,\"quantity\":1}",
            "{\"name\":\"P\",\"price\":1.001,\"quantity\":1}",
            "{\"name\":\"P\",\"price\":1,\"quantity\":-1}",
            "{\"name\":\"P\",\"price\":1,\"quantity\":1.5}",
            "{\"name\":\"P\",\"price\":1,\"quantity\":2147483648}",
            "{\"name\":\"P\",\"price\":1,\"quantity\":1,\"version\":-1}"})
    void rejectsInvalidProductFields(String body) throws Exception {
        problem(send(post("/api/v1/products"), body), 400);
        problem(send(put("/api/v1/products/product"), body), 400);
        verifyNoInteractions(products, mongo);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"user\":null,\"products\":{\"p\":1}}",
            "{\"user\":\" \",\"products\":{\"p\":1}}", "{\"user\":\"owner\"}",
            "{\"user\":\"owner\",\"products\":null}", "{\"user\":\"owner\",\"products\":{}}",
            "{\"user\":\"owner\",\"products\":{\"p\":null}}", "{\"user\":\"owner\",\"products\":{\"p\":0}}",
            "{\"user\":\"owner\",\"products\":{\"p\":-1}}", "{\"user\":\"owner\",\"products\":{\"p\":1.5}}",
            "{\"user\":\"owner\",\"products\":{\"p\":1},\"version\":-1}"})
    void rejectsInvalidOrderFieldsOnCreationAndReplacement(String body) throws Exception {
        problem(send(post("/api/v1/orders"), body), 400);
        verifyNoInteractions(orders, users, products, mongo);
        Order existing = new Order("owner", Map.of("p", 1), new java.math.BigDecimal("1.00"), java.math.BigDecimal.ZERO);
        when(orders.findById("order")).thenReturn(Optional.of(existing));
        problem(send(put("/api/v1/orders/order"), body), 400);
        verifyNoInteractions(users, products, mongo);
        verify(orders, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "[]", "{"})
    void malformedAndMissingBodiesUseSameErrorFormat(String body) throws Exception {
        for (String resource : new String[]{"users", "products", "orders"}) {
            problem(send(post("/api/v1/" + resource), body), 400);
            problem(send(put("/api/v1/" + resource + "/id"), body), 400);
        }
        verifyNoInteractions(users, products, orders, mongo);
    }

    @Test void missingResourcesAre404RatherThan400Or500() throws Exception {
        for (String resource : new String[]{"users", "products", "orders"}) {
            problem(mvc.perform(get("/api/v1/" + resource + "/missing")), 404);
        }
        problem(mvc.perform(delete("/api/v1/users/missing")), 404);
        problem(mvc.perform(delete("/api/v1/products/missing")), 404);
        problem(send(put("/api/v1/users/missing"), validUser().toString()), 404);
        problem(mvc.perform(get("/api/v1/users/missing/orders")), 404);
    }

    @Test void missingOrBlankLoginFieldsAre400AndBadCredentialsAre401() throws Exception {
        problem(mvc.perform(post("/token")), 400);
        problem(mvc.perform(post("/token").param("username", "owner")), 400);
        problem(mvc.perform(post("/token").param("password", "password123")), 400);
        problem(mvc.perform(post("/token").param("username", " ").param("password", "password123")), 400);
        problem(mvc.perform(post("/token").param("username", "owner").param("password", " ")), 400);
        verifyNoInteractions(authentication, encoder);
        when(authentication.authenticate(any())).thenThrow(new BadCredentialsException("private credential detail"));
        problem(mvc.perform(post("/token").param("username", "owner").param("password", "password123")), 401)
                .andExpect(jsonPath("$.detail").value("Invalid credentials"));
    }

    @Test void internalFailuresAreSanitizedAndTransactionsKeepTheirStatus() throws Exception {
        when(users.findAll()).thenThrow(new RuntimeException("private database password"));
        problem(mvc.perform(get("/api/v1/users")), 500)
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred"));
        doThrow(new DataAccessResourceFailureException("private database address")).when(mongo).count(any(org.springframework.data.mongodb.core.query.Query.class), eq(com.storebackend.entities.Product.class));
        problem(mvc.perform(get("/api/v1/products")), 503);
        doThrow(new OptimisticLockingFailureException("stale")).when(mongo).count(any(org.springframework.data.mongodb.core.query.Query.class), eq(com.storebackend.entities.Product.class));
        problem(mvc.perform(get("/api/v1/products")), 409);
        MongoException conflict = new MongoException("write conflict");
        conflict.addLabel("TransientTransactionError");
        doThrow(new DataAccessResourceFailureException("abort", conflict)).when(mongo).count(any(org.springframework.data.mongodb.core.query.Query.class), eq(com.storebackend.entities.Product.class));
        problem(mvc.perform(get("/api/v1/products")), 409);
    }

    @Test void orderUserSetterAssignsAndClearsUser() {
        Order order = new Order();
        order.setUser("owner");
        assertThat(order.getUser()).isEqualTo("owner");
        order.setUser(null);
        assertThat(order.getUser()).isNull();
    }

    private ObjectNode validUser() {
        return mapper.createObjectNode().put("name", "Owner").put("password", "password123")
                .put("mail", "owner@example.com").put("phone", "+33612345678")
                .put("country", "France").put("address", "Street");
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(user("owner").authorities(
                new org.springframework.security.core.authority.SimpleGrantedAuthority("USER")))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions problem(ResultActions result, int code) throws Exception {
        return result.andExpect(status().is(code))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(code)).andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").isString()).andExpect(jsonPath("$.detail").isString())
                .andExpect(jsonPath("$.instance").isString());
    }
}
