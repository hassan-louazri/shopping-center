package com.storebackend.orderTests;

import com.storebackend.config.DeliveryCountries;
import com.mongodb.client.result.UpdateResult;
import com.storebackend.entities.Order;
import com.storebackend.entities.Product;
import com.storebackend.exceptions.BadRequestException;
import com.storebackend.models.OrderDTO;
import com.storebackend.repository.OrderRepository;
import com.storebackend.repository.ProductRepository;
import com.storebackend.repository.UserRepository;
import com.storebackend.service.OrderService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    @Mock OrderRepository orders;
    @Mock ProductRepository products;
    @Mock UserRepository users;
    @Mock MongoTemplate mongo;
    OrderService service;
    final DeliveryCountries destinations = new DeliveryCountries("*");

    @BeforeEach void setUp() {
        service = new OrderService(orders, products, users, mongo, new BigDecimal("1.25"), "EUR", "Studio pickup", destinations);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "user", "unused", List.of(new SimpleGrantedAuthority("USER"))));
    }
    @AfterEach void clearAuthentication() { SecurityContextHolder.clearContext(); }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "0.001", "10000000.00", "90071992547409.93"})
    void invalidDeliveryChargesPreventStartup(String amount) {
        assertThatIllegalArgumentException().isThrownBy(() ->
                new OrderService(orders, products, users, mongo, new BigDecimal(amount), "EUR", "Desk", destinations))
                .withMessageContaining("Shipping cost");
    }

    @Test void maximumDeliveryChargeKeepsExactCents() {
        service = new OrderService(orders, products, users, mongo, new BigDecimal("9999999.990"), "EUR", "Desk", destinations);
        when(users.recordOrder("user")).thenReturn(1L);
        product("a", "0.02", 1);
        successfulWrites();
        Order order = service.newOrder(new OrderDTO("user", Map.of("a", 1)));
        assertThat(order.getTotal()).isEqualByComparingTo("10000000.01");
    }

    @Test void calculatesDecimalTotalsAndReservesInventory() {
        when(users.recordOrder("user")).thenReturn(1L);
        product("a", "0.10", 3);
        product("b", "0.20", 1);
        successfulWrites();
        Order order = service.newOrder(new OrderDTO("user", Map.of("a", 3, "b", 1)));
        assertThat(order.getSubtotal()).isEqualByComparingTo("0.50");
        assertThat(order.getTotal()).isEqualByComparingTo("1.75");
        assertThat(order.getStatus()).isEqualTo(Order.Status.PLACED);
        verify(mongo, times(2)).updateFirst(any(Query.class), any(Update.class), eq(Product.class));
    }

    @Test void rejectsNullDtoBeforeDatabaseAccess() {
        assertThatThrownBy(() -> service.newOrder(null)).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(users, products, orders, mongo);
    }

    @ParameterizedTest @ValueSource(strings = {"missing-user", "null-products", "empty-products", "blank-id", "unsafe-id", "null-quantity", "zero", "negative"})
    void rejectsInvalidBasketsBeforeDatabaseWrites(String kind) {
        Map<String, Integer> basket = new HashMap<>(Map.of("a", 1));
        OrderDTO input = new OrderDTO("user", basket);
        switch (kind) {
            case "missing-user" -> input.setUser(null);
            case "null-products" -> input.setProducts(null);
            case "empty-products" -> basket.clear();
            case "blank-id" -> { basket.clear(); basket.put(" ", 1); }
            case "unsafe-id" -> { basket.clear(); basket.put("a.b", 1); }
            case "null-quantity" -> basket.put("a", null);
            case "zero" -> basket.put("a", 0);
            case "negative" -> basket.put("a", -1);
        }
        assertThatThrownBy(() -> service.newOrder(input)).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(users, products, orders, mongo);
    }

    @Test void rejectsNonexistentUsers() {
        assertThatThrownBy(() -> service.newOrder(new OrderDTO("user", Map.of("a", 1))))
                .isInstanceOf(BadRequestException.class).hasMessage("User not found");
        verifyNoInteractions(products, orders, mongo);
    }

    @Test void rejectsMissingProducts() {
        when(users.recordOrder("user")).thenReturn(1L);
        assertThatThrownBy(() -> service.newOrder(new OrderDTO("user", Map.of("a", 1))))
                .isInstanceOf(BadRequestException.class).hasMessage("Product not found");
        verifyNoInteractions(orders, mongo);
    }

    @ParameterizedTest @ValueSource(strings = {"null-price", "negative-price", "fractional-cent", "null-stock", "negative-stock"})
    void rejectsInvalidStoredProducts(String kind) {
        when(users.recordOrder("user")).thenReturn(1L);
        Product product = new Product("Item", new BigDecimal("1.00"), "", 2);
        switch (kind) {
            case "null-price" -> product.setPrice(null);
            case "negative-price" -> product.setPrice(new BigDecimal("-1"));
            case "fractional-cent" -> product.setPrice(new BigDecimal("0.001"));
            case "null-stock" -> product.setQuantity(null);
            case "negative-stock" -> product.setQuantity(-1);
        }
        when(products.findById("a")).thenReturn(Optional.of(product));
        assertThatThrownBy(() -> service.newOrder(new OrderDTO("user", Map.of("a", 1))))
                .isInstanceOf(BadRequestException.class);
        verifyNoInteractions(orders, mongo);
    }

    @Test void rejectsInsufficientStock() {
        when(users.recordOrder("user")).thenReturn(1L);
        product("a", "1.00", 1);
        assertConflict(() -> service.newOrder(new OrderDTO("user", Map.of("a", 2))));
        verifyNoInteractions(orders, mongo);
    }

    @Test void rejectsFailedConditionalStockUpdate() {
        when(users.recordOrder("user")).thenReturn(1L);
        product("a", "1.00", 1);
        when(mongo.updateFirst(any(Query.class), any(Update.class), eq(Product.class)))
                .thenReturn(UpdateResult.acknowledged(0, 0L, null));
        assertConflict(() -> service.newOrder(new OrderDTO("user", Map.of("a", 1))));
        verifyNoInteractions(orders);
    }

    @Test void replacementAdjustsOnlyQuantityDifferencesAndReprices() {
        Order order = placed(Map.of("a", 3));
        OrderDTO input = new OrderDTO("user", Map.of("a", 1, "b", 3));
        input.setVersion(0L);
        when(users.existsById("user")).thenReturn(true);
        product("a", "0.10", 2);
        product("b", "0.20", 3);
        successfulWrites();
        service.updateOrder("order", input);
        assertThat(order.getSubtotal()).isEqualByComparingTo("0.70");
        var updates = ArgumentCaptor.forClass(Update.class);
        verify(mongo, times(2)).updateFirst(any(Query.class), updates.capture(), eq(Product.class));
        assertThat(updates.getAllValues().get(0).getUpdateObject().get("$inc", org.bson.Document.class).get("quantity")).isEqualTo(2L);
        assertThat(updates.getAllValues().get(1).getUpdateObject().get("$inc", org.bson.Document.class).get("quantity")).isEqualTo(-3L);
    }

    @Test void staleReplacementAndOwnershipTransferAreRejected() {
        placed(Map.of("a", 1));
        OrderDTO input = new OrderDTO("user", Map.of("a", 2));
        input.setVersion(99L);
        assertConflict(() -> service.updateOrder("order", input));
        input.setVersion(0L);
        input.setUser("other");
        assertThatThrownBy(() -> service.updateOrder("order", input)).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(mongo, products);
    }

    @Test void cancellationRestoresStockExactlyOnce() {
        Order order = placed(Map.of("a", 2));
        product("a", "1.00", 3);
        successfulWrites();
        service.cancelOrder("order");
        service.cancelOrder("order");
        assertThat(order.getStatus()).isEqualTo(Order.Status.CANCELLED);
        verify(orders).save(order);
        verify(mongo).updateFirst(any(Query.class), any(Update.class), eq(Product.class));
        verifyNoInteractions(users);
    }

    @Test void legacyOrdersCannotCreateStockOnCancellation() {
        Order legacy = new Order();
        legacy.setUser("user");
        when(orders.findById("order")).thenReturn(Optional.of(legacy));
        assertConflict(() -> service.cancelOrder("order"));
        verifyNoInteractions(products, mongo);
    }

    @Test void unauthorizedReadsAndMutationsCannotReachInventory() {
        Order order = new Order("other", Map.of("a", 1), BigDecimal.ONE, BigDecimal.ZERO);
        when(orders.findById("order")).thenReturn(Optional.of(order));
        assertThatThrownBy(() -> service.getOrder("order")).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.updateOrder("order", new OrderDTO("other", Map.of("a", 2))))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.cancelOrder("order")).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.newOrder(new OrderDTO("other", Map.of("a", 1))))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(users, products, mongo);
    }

    private Order placed(Map<String, Integer> basket) {
        Order order = new Order("user", basket, BigDecimal.ONE, BigDecimal.ZERO);
        order.setVersion(0L);
        when(orders.findById("order")).thenReturn(Optional.of(order));
        return order;
    }
    private void product(String id, String price, int stock) {
        when(products.findById(id)).thenReturn(Optional.of(new Product("Item", new BigDecimal(price), "", stock)));
    }
    private void successfulWrites() {
        when(mongo.updateFirst(any(Query.class), any(Update.class), eq(Product.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));
        when(orders.save(any())).thenAnswer(call -> call.getArgument(0));
    }
    private void assertConflict(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode().value()).isEqualTo(409));
    }
}
