package com.storebackend.orderTests;

import com.mongodb.MongoException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.storebackend.config.InventoryTransactionConfig;
import com.storebackend.entities.Order;
import com.storebackend.entities.Product;
import com.storebackend.entities.User;
import com.storebackend.models.OrderDTO;
import com.storebackend.models.ProductDTO;
import com.storebackend.repository.OrderRepository;
import com.storebackend.repository.ProductRepository;
import com.storebackend.service.OrderService;
import com.storebackend.service.ProductService;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.*;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.SimpleMongoClientDatabaseFactory;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import java.util.concurrent.atomic.AtomicInteger;
import com.storebackend.exceptions.BadRequestException;

import static org.assertj.core.api.Assertions.*;

@SpringJUnitConfig(OrderInventoryIntegrationTest.Config.class)
@TestPropertySource(properties = "orders.shipping-cost=1.25")
@EnabledIfEnvironmentVariable(named = "ORDER_TEST_MONGODB_URI", matches = "mongodb.*")
class OrderInventoryIntegrationTest {
    private static final String DATABASE = "order-inventory-test-" + UUID.randomUUID();
    @Configuration
    @EnableTransactionManagement
    @EnableMongoRepositories(basePackageClasses = OrderRepository.class)
    @Import({InventoryTransactionConfig.class, OrderService.class, ProductService.class})
    static class Config {
        @Bean(destroyMethod = "close") MongoClient client() {
            return MongoClients.create(System.getenv("ORDER_TEST_MONGODB_URI"));
        }
        @Bean MongoDatabaseFactory factory(MongoClient client) {
            return new SimpleMongoClientDatabaseFactory(client, DATABASE);
        }
        @Bean MongoTemplate mongoTemplate(MongoDatabaseFactory factory) { return new MongoTemplate(factory); }
    }
    @Autowired MongoTemplate mongo;
    @Autowired OrderService orders;
    @Autowired ProductService inventory;

    @BeforeEach void fixtures() {
        for (Class<?> type : List.of(User.class, Product.class, Order.class)) {
            if (!mongo.collectionExists(type)) mongo.createCollection(type);
            mongo.remove(new Query(), type);
        }
        User user = new User();
        user.setId("user");
        mongo.insert(user);
        authenticate();
    }
    @AfterEach void clearAuthentication() { SecurityContextHolder.clearContext(); }
    @AfterAll static void removeOnlyIsolatedTestDatabase(@Autowired MongoTemplate mongo) {
        assertThat(mongo.getDb().getName()).isEqualTo(DATABASE);
        mongo.getDb().drop();
    }

    @Test void catalogFiltersSortsAndPagesWithoutTreatingSearchTextAsRegex() {
        for (int i = 1; i <= 3; i++) {
            var item = new ProductDTO("Desk " + i, BigDecimal.valueOf(i), "/images/desk.webp", i - 1);
            item.setCategory("Furniture");
            item.setDescription("Oak [natural]");
            inventory.addProduct(item);
        }
        assertThat(inventory.categories()).containsExactly("Furniture");
        var results = inventory.getProducts("[NATURAL]", "Furniture", "high", true, 1, 1);
        assertThat(results.getTotalElements()).isEqualTo(2);
        assertThat(results.getContent()).extracting(Product::getName).containsExactly("Desk 2");
        assertThat(inventory.getProducts(".*", "", "low", false, 0, 10)).isEmpty();
        assertThat(inventory.getProducts("oak", "Lighting", "featured", false, 0, 10)).isEmpty();
    }

    @Test void storesServerTotalsAsDecimalsAndDecrementsStock() {
        product("a", "0.10", 5);
        product("b", "0.20", 2);
        Order order = orders.newOrder(new OrderDTO("user", Map.of("a", 3, "b", 1)));
        assertThat(order.getSubtotal()).isEqualByComparingTo("0.50");
        assertThat(order.getTotal()).isEqualByComparingTo("1.75");
        assertThat(stock("a")).isEqualTo(2);
        assertThat(stock("b")).isEqualTo(1);
        Document saved = mongo.getCollection("orders").find().first();
        assertThat(saved.get("subtotal")).isInstanceOf(Decimal128.class);
        assertThat(mongo.getCollection("products").find(new Document("_id", "a")).first().get("price"))
                .isInstanceOf(Decimal128.class);
    }

    @ParameterizedTest @ValueSource(strings = {"missing", "insufficient", "invalid-price"})
    void laterLineFailureRollsBackEarlierStockReservation(String failure) {
        product("a", "1.00", 5);
        if (!failure.equals("missing")) product("b", failure.equals("invalid-price") ? "0.001" : "1.00", 0);
        assertThatThrownBy(() -> orders.newOrder(new OrderDTO("user", Map.of("a", 2, "b", 1))))
                .isInstanceOf(RuntimeException.class);
        assertThat(stock("a")).isEqualTo(5);
        assertThat(mongo.findById("a", Product.class).getVersion()).isZero();
        assertThat(mongo.count(new Query(), Order.class)).isZero();
    }

    @Test void replacementAndIdempotentCancellationAdjustInventory() {
        product("a", "0.10", 5);
        product("b", "0.20", 3);
        Order order = orders.newOrder(new OrderDTO("user", Map.of("a", 3)));
        OrderDTO replacement = new OrderDTO("user", Map.of("a", 1, "b", 2));
        replacement.setVersion(order.getVersion());
        Order updated = orders.updateOrder(order.getId(), replacement);
        assertThat(updated.getSubtotal()).isEqualByComparingTo("0.50");
        assertThat(stock("a")).isEqualTo(4);
        assertThat(stock("b")).isEqualTo(1);
        orders.cancelOrder(order.getId());
        orders.cancelOrder(order.getId());
        assertThat(stock("a")).isEqualTo(5);
        assertThat(stock("b")).isEqualTo(3);
        assertThat(orders.getOrder(order.getId()).getStatus()).isEqualTo(Order.Status.CANCELLED);
        assertConflict(() -> orders.updateOrder(order.getId(), replacement));
    }

    @Test void failedReplacementPreservesOriginalOrderAndEveryStockCount() {
        product("a", "1.00", 5);
        product("b", "1.00", 0);
        Order order = orders.newOrder(new OrderDTO("user", Map.of("a", 3)));
        OrderDTO replacement = new OrderDTO("user", Map.of("a", 1, "b", 1));
        replacement.setVersion(order.getVersion());
        assertConflict(() -> orders.updateOrder(order.getId(), replacement));
        assertThat(stock("a")).isEqualTo(2);
        assertThat(stock("b")).isZero();
        assertThat(orders.getOrder(order.getId()).getProducts()).isEqualTo(Map.of("a", 3));
    }

    @Test void staleProductEditCannotOverwriteCheckoutDecrement() {
        product("a", "1.00", 5);
        ProductDTO edit = new ProductDTO("Item", new BigDecimal("2.00"), "", 5);
        edit.setVersion(mongo.findById("a", Product.class).getVersion());
        orders.newOrder(new OrderDTO("user", Map.of("a", 1)));
        assertConflict(() -> inventory.updateProduct("a", edit));
        assertThat(stock("a")).isEqualTo(4);
        assertThat(mongo.findById("a", Product.class).getPrice()).isEqualByComparingTo("1.00");
    }

    @Test void reservedProductCannotBeDeletedUntilCancellation() {
        product("a", "1.00", 5);
        Order order = orders.newOrder(new OrderDTO("user", Map.of("a", 2)));
        assertConflict(() -> inventory.deleteProduct("a"));
        assertThat(stock("a")).isEqualTo(3);
        orders.cancelOrder(order.getId());
        assertThat(inventory.deleteProduct("a")).isTrue();
        assertThat(mongo.findById("a", Product.class)).isNull();
    }

    @Test void legacyProductsCanBeEditedWithTheirMissingVersion() {
        mongo.getCollection("products").insertOne(new Document("_id", "a").append("name", "Legacy")
                .append("price", 1.25).append("quantity", 2));
        assertThat(mongo.findById("a", Product.class).getPrice()).isEqualByComparingTo("1.25");
        assertThat(inventory.updateProduct("a", new ProductDTO("Legacy", new BigDecimal("1.50"), "", 0))).isTrue();
        assertThat(stock("a")).isZero();
        assertThat(mongo.findById("a", Product.class).getVersion()).isEqualTo(1L);
    }

    @Test void concurrentCheckoutsNeverOversellOrLeaveOrphanReservations() throws Exception {
        product("a", "1.00", 3);
        List<Boolean> results = concurrently(8, () -> {
            try {
                retryAborted(() -> orders.newOrder(new OrderDTO("user", Map.of("a", 1))));
                return true;
            } catch (ResponseStatusException e) {
                assertThat(e.getStatusCode().value()).isEqualTo(409);
                return false;
            }
        });
        long accepted = results.stream().filter(Boolean::booleanValue).count();
        assertThat(accepted).isEqualTo(3);
        assertThat(stock("a")).isZero();
        assertThat(mongo.count(new Query(), Order.class)).isEqualTo(accepted);
    }

    @Test void concurrentCancellationsRestoreInventoryOnlyOnce() throws Exception {
        product("a", "1.00", 5);
        Order order = orders.newOrder(new OrderDTO("user", Map.of("a", 2)));
        concurrently(6, () -> retryAborted(() -> { orders.cancelOrder(order.getId()); return true; }));
        assertThat(stock("a")).isEqualTo(5);
        assertThat(orders.getOrder(order.getId()).getStatus()).isEqualTo(Order.Status.CANCELLED);
        assertThat(mongo.findById("a", Product.class).getVersion()).isEqualTo(2L);
    }

    @Test void concurrentReplacementsRejectTheLosingVersionWithoutStockLoss() throws Exception {
        product("a", "1.00", 4);
        Order order = orders.newOrder(new OrderDTO("user", Map.of("a", 1)));
        List<Boolean> results = concurrently(2, () -> {
            OrderDTO input = new OrderDTO("user", Map.of("a", 2));
            input.setVersion(order.getVersion());
            try {
                retryAborted(() -> orders.updateOrder(order.getId(), input));
                return true;
            } catch (ResponseStatusException e) {
                assertThat(e.getStatusCode().value()).isEqualTo(409);
                return false;
            }
        });
        assertThat(results).containsExactlyInAnyOrder(true, false);
        assertThat(stock("a")).isEqualTo(2);
        assertThat(orders.getOrder(order.getId()).getProducts()).isEqualTo(Map.of("a", 2));
    }

    @Test void concurrentProductEditCannotResetStockConsumedByCheckout() throws Exception {
        product("a", "1.00", 5);
        ProductDTO edit = new ProductDTO("Item", new BigDecimal("2.00"), "", 5);
        edit.setVersion(0L);
        AtomicInteger action = new AtomicInteger();
        concurrently(2, () -> {
            if (action.getAndIncrement() == 0) return retryAborted(() -> orders.newOrder(new OrderDTO("user", Map.of("a", 1)))) != null;
            try { return retryAborted(() -> inventory.updateProduct("a", edit)); }
            catch (ResponseStatusException e) { assertThat(e.getStatusCode().value()).isEqualTo(409); return false; }
        });
        assertThat(stock("a")).isEqualTo(4);
        assertThat(mongo.count(new Query(), Order.class)).isEqualTo(1);
        Product product = mongo.findById("a", Product.class);
        Order order = mongo.findAll(Order.class).get(0);
        assertThat(order.getSubtotal()).isEqualByComparingTo(product.getPrice());
    }

    @Test void concurrentDeletionCannotRemoveAProductReservedByAnAcceptedOrder() throws Exception {
        product("a", "1.00", 5);
        AtomicInteger action = new AtomicInteger();
        List<String> results = concurrently(2, () -> {
            if (action.getAndIncrement() == 0) {
                try { retryAborted(() -> inventory.deleteProduct("a")); return "deleted"; }
                catch (ResponseStatusException e) { assertThat(e.getStatusCode().value()).isEqualTo(409); return "reserved"; }
            }
            try { retryAborted(() -> orders.newOrder(new OrderDTO("user", Map.of("a", 1)))); return "ordered"; }
            catch (BadRequestException e) { assertThat(e.getMessage()).isEqualTo("Product not found"); return "missing"; }
        });
        if (results.contains("ordered")) {
            assertThat(results).containsExactlyInAnyOrder("ordered", "reserved");
            assertThat(stock("a")).isEqualTo(4);
            assertThat(mongo.count(new Query(), Order.class)).isEqualTo(1);
        } else {
            assertThat(results).containsExactlyInAnyOrder("deleted", "missing");
            assertThat(mongo.findById("a", Product.class)).isNull();
            assertThat(mongo.count(new Query(), Order.class)).isZero();
        }
    }

    @Test void cancellationCannotOverflowAvailableStock() {
        product("a", "1.00", Integer.MAX_VALUE);
        Order order = orders.newOrder(new OrderDTO("user", Map.of("a", 1)));
        Product current = mongo.findById("a", Product.class);
        ProductDTO restock = new ProductDTO("Item", BigDecimal.ONE, "", Integer.MAX_VALUE);
        restock.setVersion(current.getVersion());
        inventory.updateProduct("a", restock);
        assertConflict(() -> orders.cancelOrder(order.getId()));
        assertThat(stock("a")).isEqualTo(Integer.MAX_VALUE);
        assertThat(orders.getOrder(order.getId()).getStatus()).isEqualTo(Order.Status.PLACED);
    }

    @Test void unrepresentableTotalRollsBackInventoryInsteadOfRoundingMoney() {
        product("a", "9999999999999999999999999999999999", 2);
        assertThatThrownBy(() -> orders.newOrder(new OrderDTO("user", Map.of("a", 2))))
                .isInstanceOf(BadRequestException.class).hasMessage("Order total exceeds supported decimal precision");
        assertThat(stock("a")).isEqualTo(2);
        assertThat(mongo.count(new Query(), Order.class)).isZero();
    }

    private void product(String id, String price, int stock) {
        mongo.insert(new Product(id, "Item", new BigDecimal(price), "", stock));
    }
    private int stock(String id) { return mongo.findById(id, Product.class).getQuantity(); }
    private static void authenticate() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "user", "unused", List.of(new SimpleGrantedAuthority("USER"))));
    }
    private <T> List<T> concurrently(int count, Supplier<T> action) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(count);
        CountDownLatch ready = new CountDownLatch(count), start = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < count; i++) futures.add(executor.submit(() -> {
                authenticate();
                ready.countDown();
                try { if (!start.await(10, TimeUnit.SECONDS)) throw new AssertionError("Start timeout"); return action.get(); }
                finally { SecurityContextHolder.clearContext(); }
            }));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) results.add(future.get(30, TimeUnit.SECONDS));
            return results;
        } finally { start.countDown(); executor.shutdownNow(); }
    }
    // Model clients retrying ONLY a transaction that MongoDB confirms was aborted.
    private <T> T retryAborted(Supplier<T> action) {
        for (int attempt = 0; ; attempt++) {
            try { return action.get(); }
            catch (RuntimeException e) {
                boolean aborted = false;
                for (Throwable cause = e; cause != null; cause = cause.getCause()) {
                    if (cause instanceof MongoException mongo && mongo.hasErrorLabel("TransientTransactionError")) aborted = true;
                }
                if (!aborted || attempt >= 20) throw e;
            }
        }
    }
    private void assertConflict(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode().value()).isEqualTo(409));
    }
}
