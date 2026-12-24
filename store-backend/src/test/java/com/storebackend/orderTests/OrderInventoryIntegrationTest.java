package com.storebackend.orderTests;

import com.storebackend.config.DeliveryCountries;
import com.mongodb.MongoException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.storebackend.config.InventoryTransactionConfig;
import com.storebackend.entities.Order;
import com.storebackend.entities.Product;
import com.storebackend.entities.User;
import com.storebackend.models.OrderDTO;
import com.storebackend.models.Contact;
import com.storebackend.models.Checkout;
import com.storebackend.models.ProductDTO;
import com.storebackend.repository.OrderRepository;
import com.storebackend.repository.ProductRepository;
import com.storebackend.service.OrderService;
import com.storebackend.service.ProductService;
import com.storebackend.service.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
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
@TestPropertySource(properties = {"orders.shipping-cost=1.25", "shop.delivery-countries=MA"})
@EnabledIfEnvironmentVariable(named = "ORDER_TEST_MONGODB_URI", matches = "mongodb.*")
class OrderInventoryIntegrationTest {
    private static final String DATABASE = "order-inventory-test-" + UUID.randomUUID();
    @Configuration
    @EnableTransactionManagement
    @EnableMongoRepositories(basePackageClasses = OrderRepository.class)
    @Import({DeliveryCountries.class, InventoryTransactionConfig.class, OrderService.class, ProductService.class, UserService.class})
    static class Config {
        @Bean PasswordEncoder passwords() { return new BCryptPasswordEncoder(12); }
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
    @Autowired UserService accounts;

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

    private Checkout pickup() {
        return new Checkout(UUID.randomUUID().toString(), Order.Method.PICKUP,
                new Contact("Customer", "0123456789", null, null),
                "EUR", BigDecimal.ZERO, "Studio pickup by appointment",
                Map.of("a", new Checkout.Item(2, new BigDecimal("4.50"), "Item")));
    }

    @Test void pickupIsAnImmutableReceiptWithNoShippingCharge() {
        product("a", "4.50", 2);
        Checkout checkout = pickup();
        Order created = orders.checkout("user", checkout);
        assertThat(stock("a")).isZero();
        assertThat(created.getPayment()).isEqualTo(Order.Payment.DUE);
        assertThat(created.getTotal()).isEqualByComparingTo("9.00");
        assertThat(created.getPickup()).isEqualTo("Studio pickup by appointment");
        assertThat(created.getCreatedAt()).isNotNull();
        Document saved = mongo.getCollection("orders").find().first();
        assertThat(saved.getList("lines", Document.class).get(0).get("price")).isInstanceOf(Decimal128.class);
        var replacement = new OrderDTO("user", Map.of("a", 1));
        replacement.setVersion(created.getVersion());
        assertConflict(() -> orders.updateOrder(created.getId(), replacement));
        ProductDTO edit = new ProductDTO("New name", new BigDecimal("9.00"), "", 0);
        edit.setVersion(1L);
        inventory.updateProduct("a", edit);
        var receipt = orders.checkout("user", checkout);
        assertThat(receipt.getId()).isEqualTo(created.getId());
        assertThat(receipt.getLines()).containsExactly(new Order.Line("a", "Item", "", 2, new BigDecimal("4.50")));
        assertThat(receipt.getContact()).isEqualTo(checkout.contact());
        assertThat(receipt.getVersion()).isZero();
        orders.cancelOrder(receipt.getId());
        assertThat(orders.checkout("user", checkout).getPayment()).isEqualTo(Order.Payment.VOID);
        assertThat(stock("a")).isEqualTo(2);
        assertThat(mongo.count(new Query(), Order.class)).isEqualTo(1);
    }

    @Test void checkoutRetryWithDifferentDetailsCannotOverwriteTheOriginal() {
        product("a", "4.50", 6);
        var request = pickup();
        orders.checkout("user", request);
        var changed = new Checkout(request.requestId(), request.method(),
                new Contact("Other", "0123456789", null, null), "EUR", BigDecimal.ZERO, request.pickup(), request.items());
        assertConflict(() -> orders.checkout("user", changed));
        assertThat(stock("a")).isEqualTo(4);
        assertThat(mongo.count(new Query(), Order.class)).isEqualTo(1);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "other", "unused", List.of(new SimpleGrantedAuthority("USER"))));
        assertConflict(() -> orders.checkout("other", request));
    }

    @ParameterizedTest @ValueSource(strings = {"price", "name", "currency", "pickup", "shipping"})
    void quoteChangesRollBackEveryReservation(String change) {
        product("a", "4.50", 4);
        Checkout request = pickup();
        Checkout stale = new Checkout(request.requestId(), request.method(), request.contact(),
                change.equals("currency") ? "USD" : "EUR", change.equals("shipping") ? BigDecimal.ONE : BigDecimal.ZERO,
                change.equals("pickup") ? "Old studio" : request.pickup(),
                Map.of("a", new Checkout.Item(2, new BigDecimal(change.equals("price") ? "3.50" : "4.50"),
                        change.equals("name") ? "Other" : "Item")));
        assertConflict(() -> orders.checkout("user", stale));
        assertThat(stock("a")).isEqualTo(4);
        assertThat(mongo.findById("a", Product.class).getVersion()).isZero();
        assertThat(mongo.count(new Query(), Order.class)).isZero();
        assertThat(mongo.getCollection("users").find().first().get("ordersPlaced", Number.class).longValue()).isZero();
    }

    @Test void unsupportedDeliveryLeavesStockAndRequestIdAvailableForPickup() {
        product("a", "4.50", 2);
        var request = pickup();
        var delivery = new Checkout(request.requestId(), Order.Method.DELIVERY,
                new Contact("Customer", "0123456789", "France", "Example address"),
                "EUR", new BigDecimal("1.25"), null, request.items());
        assertThatThrownBy(() -> orders.checkout("user", delivery))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("Delivery unavailable");
        assertThat(stock("a")).isEqualTo(2);
        assertThat(orders.checkout("user", request).getMethod()).isEqualTo(Order.Method.PICKUP);
        assertThat(stock("a")).isZero();
    }

    @Test void deliveryRequiresAnAddressAndSnapshotsMultipleLineItems() {
        product("a", "4.50", 2);
        product("b", "0.10", 5);
        Checkout request = pickup();
        var items = Map.of("a", request.items().get("a"),
                "b", new Checkout.Item(3, new BigDecimal("0.10"), "Item"));
        var invalid = new Checkout(request.requestId(), Order.Method.DELIVERY, request.contact(),
                "EUR", new BigDecimal("1.25"), null, items);
        assertThatThrownBy(() -> orders.checkout("user", invalid)).isInstanceOf(BadRequestException.class);
        var delivery = new Checkout(request.requestId(), Order.Method.DELIVERY,
                new Contact("Customer", "+212 600-123-456", "Morocco", "Example address"),
                "EUR", new BigDecimal("1.25"), null, items);
        var receipt = orders.checkout("user", delivery);
        assertThat(receipt.getTotal()).isEqualByComparingTo("10.55");
        assertThat(receipt.getShippingCost()).isEqualByComparingTo("1.25");
        assertThat(receipt.getContact()).isEqualTo(delivery.contact());
        assertThat(receipt.getLines()).hasSize(2);
        assertThat(stock("a")).isZero();
        assertThat(stock("b")).isEqualTo(2);
    }

    @Test void concurrentIdenticalRequestsCreateOnlyOneReceipt() throws Exception {
        product("a", "4.50", 10);
        var request = pickup();
        var ids = concurrently(5, () -> retryAborted(() -> orders.checkout("user", request)).getId());
        assertThat(new HashSet<>(ids)).hasSize(1);
        assertThat(mongo.count(new Query(), Order.class)).isEqualTo(1);
        assertThat(stock("a")).isEqualTo(8);
        assertThat(mongo.getCollection("users").find().first().get("ordersPlaced", Number.class).longValue()).isEqualTo(1);
    }

    @Test void orderHistoryIsRestrictedToTheBuyerAndSurvivesACancellation() {
        product("a", "4.50", 4);
        var first = orders.checkout("user", pickup());
        orders.cancelOrder(first.getId());
        var other = new User();
        other.setId("other");
        mongo.insert(other);
        assertThat(accounts.getUserOrders("other", 0)).isEmpty();
        assertThat(accounts.getUserOrders("user", 0)).extracting(Order::getId).containsExactly(first.getId());
        assertConflict(() -> accounts.deleteUser("user"));
        assertThat(mongo.findById("user", User.class)).isNotNull();
        assertThat(accounts.getUserOrders("user", 1)).isEmpty();
    }

    @Test void concurrentAccountDeletionCannotOrphanAReceipt() throws Exception {
        product("a", "4.50", 4);
        AtomicInteger action = new AtomicInteger();
        List<String> results = concurrently(2, () -> {
            if (action.getAndIncrement() == 0) {
                try { retryAborted(() -> accounts.deleteUser("user")); return "deleted"; }
                catch (ResponseStatusException e) { assertThat(e.getStatusCode().value()).isEqualTo(409); return "retained"; }
            }
            var request = pickup();
            try { retryAborted(() -> orders.checkout("user", request)); return "ordered"; }
            catch (BadRequestException e) { assertThat(e.getMessage()).isEqualTo("User not found"); return "missing"; }
        });
        if (results.contains("ordered")) {
            assertThat(results).containsExactlyInAnyOrder("ordered", "retained");
            assertThat(stock("a")).isEqualTo(2);
            assertThat(mongo.findById("user", User.class)).isNotNull();
        } else {
            assertThat(results).containsExactlyInAnyOrder("deleted", "missing");
            assertThat(stock("a")).isEqualTo(4);
            assertThat(mongo.count(new Query(), Order.class)).isZero();
        }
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

    private static void staff() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "operator", "unused", List.of(new SimpleGrantedAuthority("ADMIN"))));
    }

    private Order next(Order order, Order.Status status, boolean cash) {
        return orders.fulfill(order.getId(), new OrderService.Action(order.getVersion(), status, cash));
    }

    @Test void onlyStaffCanProcessTheQueueAndOnlyReadyOrdersCanBePaid() {
        product("a", "4.50", 6);
        var order = orders.checkout("user", pickup());
        assertThatThrownBy(() -> orders.workQueue("OPEN", 0))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThatThrownBy(() -> next(order, Order.Status.PREPARING, false))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        staff();
        assertThat(orders.workQueue("OPEN", 0)).extracting(Order::getId).containsExactly(order.getId());
        assertConflict(() -> next(order, Order.Status.COMPLETED, true));
        assertConflict(() -> next(order, Order.Status.PREPARING, true));
        assertConflict(() -> next(order, Order.Status.READY, false));
        var preparing = next(order, Order.Status.PREPARING, false);
        assertConflict(() -> next(order, Order.Status.CANCELLED, false));
        assertConflict(() -> inventory.deleteProduct("a"));
        authenticate();
        assertConflict(() -> orders.cancelOrder(order.getId()));
        staff();
        var ready = next(preparing, Order.Status.READY, false);
        assertConflict(() -> inventory.deleteProduct("a"));
        assertConflict(() -> next(ready, Order.Status.COMPLETED, false));
        assertConflict(() -> next(ready, Order.Status.CANCELLED, true));
        var completed = next(ready, Order.Status.COMPLETED, true);
        assertThat(completed.getStatus()).isEqualTo(Order.Status.COMPLETED);
        assertThat(completed.getPayment()).isEqualTo(Order.Payment.PAID);
        assertThat(completed.getPaidAt()).isNotNull();
        assertThat(completed.getPaidBy()).isEqualTo("operator");
        assertThat(orders.workQueue("OPEN", 0)).isEmpty();
        assertThat(orders.workQueue("COMPLETED", 0)).extracting(Order::getId).containsExactly(order.getId());
        assertConflict(() -> next(completed, Order.Status.CANCELLED, false));
        assertConflict(() -> next(completed, Order.Status.COMPLETED, true));
        assertConflict(() -> orders.cancelOrder(order.getId()));
        assertThat(stock("a")).isEqualTo(4);
        assertThat(inventory.deleteProduct("a")).isTrue();
        assertThat(orders.getOrder(order.getId()).getLines().get(0).name()).isEqualTo("Item");
    }

    @Test void staffCancellationRestoresAllUnitsOfAReadyOrderOnlyOnce() {
        product("a", "4.50", 5);
        var order = orders.checkout("user", pickup());
        staff();
        var preparing = next(order, Order.Status.PREPARING, false);
        var ready = next(preparing, Order.Status.READY, false);
        var cancelled = next(ready, Order.Status.CANCELLED, false);
        assertThat(cancelled.getPayment()).isEqualTo(Order.Payment.VOID);
        assertConflict(() -> next(ready, Order.Status.CANCELLED, false));
        assertConflict(() -> next(cancelled, Order.Status.COMPLETED, true));
        assertThat(stock("a")).isEqualTo(5);
    }

    @Test void paymentAndCancellationRaceHasOnlyOneWinner() throws Exception {
        product("a", "4.50", 5);
        var order = orders.checkout("user", pickup());
        staff();
        var ready = next(next(order, Order.Status.PREPARING, false), Order.Status.READY, false);
        AtomicInteger action = new AtomicInteger();
        var results = concurrently(2, () -> {
            staff();
            boolean cash = action.getAndIncrement() == 0;
            var status = cash ? Order.Status.COMPLETED : Order.Status.CANCELLED;
            try { retryAborted(() -> next(ready, status, cash)); return true; }
            catch (ResponseStatusException e) { assertThat(e.getStatusCode().value()).isEqualTo(409); return false; }
        });
        assertThat(results).containsExactlyInAnyOrder(true, false);
        var stored = orders.getOrder(order.getId());
        if (stored.getStatus() == Order.Status.COMPLETED) {
            assertThat(stored.getPayment()).isEqualTo(Order.Payment.PAID);
            assertThat(stock("a")).isEqualTo(3);
        } else {
            assertThat(stored.getStatus()).isEqualTo(Order.Status.CANCELLED);
            assertThat(stored.getPayment()).isEqualTo(Order.Payment.VOID);
            assertThat(stock("a")).isEqualTo(5);
        }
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

    @Test void staleStaffTabCannotDeleteARepricedProduct() {
        product("a", "2.00", 4);
        var edit = new ProductDTO("Desk lamp", new BigDecimal("2.50"), "", 4);
        edit.setVersion(0L);
        inventory.updateProduct("a", edit);
        assertConflict(() -> inventory.deleteProduct("a", 0L));
        assertConflict(() -> inventory.deleteProduct("a", null));
        assertThat(inventory.getProduct("a").getPrice()).isEqualByComparingTo("2.50");
        assertThat(inventory.deleteProduct("a", 1L)).isTrue();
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
