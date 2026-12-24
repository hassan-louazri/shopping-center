package com.storebackend.service;

import com.storebackend.config.DeliveryCountries;
import com.storebackend.entities.Order;
import com.storebackend.entities.Product;
import com.storebackend.exceptions.BadRequestException;
import com.storebackend.models.OrderDTO;
import com.storebackend.models.Checkout;
import com.storebackend.repository.OrderRepository;
import com.storebackend.repository.ProductRepository;
import com.storebackend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.Objects;
import org.bson.types.Decimal128;

@Service
public class OrderService {
    private final OrderRepository orders;
    private final ProductRepository products;
    private final UserRepository users;
    private final MongoTemplate mongo;
    private final BigDecimal shippingCost;
    private final String currency;
    private final String pickup;
    private final DeliveryCountries destinations;

    public OrderService(OrderRepository orders, ProductRepository products, UserRepository users,
                        MongoTemplate mongo, @Value("${orders.shipping-cost:0.00}") BigDecimal shippingCost,
                        @Value("${shop.currency:EUR}") String currency,
                        @Value("${shop.pickup:Studio pickup by appointment}") String pickup,
                        DeliveryCountries destinations) {
        this.orders = orders;
        this.products = products;
        this.users = users;
        this.mongo = mongo;
        this.currency = currency;
        this.pickup = pickup;
        this.destinations = destinations;
        // Use the same ceiling as catalog prices so web quotes preserve cents.
        if (shippingCost.signum() < 0 || shippingCost.compareTo(new BigDecimal("9999999.99")) > 0
                || shippingCost.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Shipping cost must be 0 to 9999999.99 in whole cents");
        }
        this.shippingCost = shippingCost.setScale(2, RoundingMode.UNNECESSARY);
    }

    public Order getOrder(String id) {
        if (id == null || id.isBlank()) throw new BadRequestException("Order ID is required");
        Order order = orders.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        authorize(order.getUser());
        return order;
    }

    public Page<Order> workQueue(String filter, int page) {
        requireAdmin();
        if (page < 0 || page > 10000) throw new BadRequestException("Invalid queue page");
        boolean open = "OPEN".equals(filter);
        var status = open ? Order.ACTIVE : List.of(Order.Status.valueOf(filter));
        var sort = Sort.by(open ? Sort.Direction.ASC : Sort.Direction.DESC, "createdAt", "_id");
        return orders.findByStatusIn(status, PageRequest.of(page, 20, sort));
    }

    public record Action(Long version, Order.Status status, boolean cashReceived) {}

    @Transactional
    public Order fulfill(String id, Action change) {
        String admin = requireAdmin();
        if (change == null || change.version == null || change.version < 0 || change.status == null) {
            throw new BadRequestException("Current version and next status are required");
        }
        var order = getOrder(id);
        if (!change.version.equals(order.getVersion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order changed; refresh its version");
        }
        if (change.status == Order.Status.CANCELLED && !change.cashReceived && order.getStatus() != null
                && Order.ACTIVE.contains(order.getStatus())) {
            priceAndReserve(order.getProducts(), Map.of());
            order.cancel();
        } else if (!order.advance(change.status, change.cashReceived, admin)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invalid handoff or cash confirmation");
        }
        return orders.save(order);
    }

    @Transactional
    public Order checkout(String userId, Checkout input) {
        authorize(userId);
        if (input == null) throw new BadRequestException("Checkout is required");
        Map<String, Integer> quantities = input.quantities();
        // A checkout UUID maps to one primary key, even across API instances and uncertain commits.
        String id = "co-" + input.requestId();
        var previous = orders.findById(id);
        if (previous.isPresent()) {
            Order order = previous.get();
            if (userId.equals(order.getUser()) && input.matches(order)) return order;
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Checkout ID already used");
        }
        boolean collect = input.method() == Order.Method.PICKUP;
        if (!collect && !destinations.includes(input.contact().country())) {
            throw new BadRequestException("Delivery unavailable in this country");
        }
        recordOrder(userId);
        var basket = priceAndReserve(Map.of(), quantities);
        var order = new Order(id, userId, quantities, basket.subtotal(), collect ? BigDecimal.ZERO : shippingCost,
                input.method(), currency, collect ? pickup : null, input.contact(), basket.lines());
        if (!input.matches(order)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Checkout changed; review prices and handoff");
        }
        try {
            return orders.insert(order);
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Checkout already submitted", e);
        }
    }

    @Transactional
    public Order newOrder(OrderDTO input) {
        Map<String, Integer> quantities = validate(input);
        authorize(input.getUser());
        recordOrder(input.getUser());
        BigDecimal subtotal = priceAndReserve(Map.of(), quantities).subtotal();
        return orders.save(new Order(input.getUser(), quantities, subtotal, shippingCost));
    }

    @Transactional
    public Order updateOrder(String id, OrderDTO input) {
        Order order = getOrder(id);
        requirePlaced(order);
        if (order.getMethod() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Checkout receipts cannot be replaced");
        }
        Map<String, Integer> quantities = validate(input);
        if (!Objects.equals(order.getVersion(), input.getVersion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order changed; refresh its version");
        }
        if (!order.getUser().equals(input.getUser())) {
            throw new BadRequestException("An order cannot be transferred to another user");
        }
        if (!users.existsById(order.getUser())) throw new BadRequestException("User not found");
        BigDecimal subtotal = priceAndReserve(order.getProducts(), quantities).subtotal();
        order.setProducts(quantities);
        order.setSubtotal(subtotal);
        order.setShippingCost(shippingCost);
        return orders.save(order);
    }

    @Transactional
    public void cancelOrder(String id) {
        Order order = getOrder(id);
        if (order.getStatus() == Order.Status.CANCELLED) return;
        requirePlaced(order);
        priceAndReserve(order.getProducts(), Map.of());
        order.cancel();
        orders.save(order);
    }

    private void requirePlaced(Order order) {
        if (order.getStatus() != Order.Status.PLACED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cancelled or legacy orders cannot be changed");
        }
    }

    private void recordOrder(String id) {
        if (users.recordOrder(id) != 1) throw new BadRequestException("User not found");
    }

    private Map<String, Integer> validate(OrderDTO input) {
        if (input == null || input.getUser() == null || input.getUser().isBlank()
                || input.getProducts() == null || input.getProducts().isEmpty()
                || input.getVersion() != null && input.getVersion() < 0) {
            throw new BadRequestException("A user and at least one product are required");
        }
        for (var line : input.getProducts().entrySet()) {
            String id = line.getKey();
            if (id == null || id.isBlank() || id.contains(".") || id.startsWith("$")
                    || line.getValue() == null || line.getValue() <= 0) {
                throw new BadRequestException("Product IDs and positive integer quantities are required");
            }
        }
        return new TreeMap<>(input.getProducts());
    }

    private record Basket(BigDecimal subtotal, List<Order.Line> lines) {}

    private Basket priceAndReserve(Map<String, Integer> previous, Map<String, Integer> next) {
        BigDecimal subtotal = new BigDecimal("0.00");
        List<Order.Line> lines = new ArrayList<>(next.size());
        var ids = new TreeSet<>(previous.keySet());
        ids.addAll(next.keySet());
        for (String id : ids) {
            Product product = products.findById(id).orElseThrow(() -> new BadRequestException("Product not found"));
            Integer stock = product.getQuantity();
            if (stock == null || stock < 0) throw new BadRequestException("Invalid product inventory");
            int quantity = next.getOrDefault(id, 0);
            int delta = quantity - previous.getOrDefault(id, 0);
            if (quantity > 0) {
                BigDecimal price = product.getPrice();
                if (price == null || price.signum() <= 0) throw new BadRequestException("Invalid product price");
                try {
                    price = price.setScale(2, RoundingMode.UNNECESSARY);
                    subtotal = subtotal.add(price.multiply(BigDecimal.valueOf(quantity)));
                    lines.add(new Order.Line(id, product.getName(), product.getImage(), quantity, price));
                } catch (ArithmeticException e) {
                    throw new BadRequestException("Product prices must use at most two decimal places");
                }
            }
            if (delta > stock) throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient stock");
            if (delta != 0) {
                Criteria criteria = Criteria.where("_id").is(id).and("quantity").gte(Math.max(delta, 0));
                if (delta < 0) criteria.lte(Integer.MAX_VALUE + (long) delta);
                var result = mongo.updateFirst(Query.query(criteria),
                        new Update().inc("quantity", -(long) delta).inc("version", 1), Product.class);
                if (result.getModifiedCount() != 1) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Inventory changed; retry with current data");
                }
            }
        }
        try {
            new Decimal128(subtotal);
            new Decimal128(subtotal.add(shippingCost));
        } catch (ArithmeticException | NumberFormatException e) {
            throw new BadRequestException("Order total exceeds supported decimal precision");
        }
        return new Basket(subtotal, lines);
    }

    private void authorize(String userId) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getAuthorities().stream().noneMatch(authority ->
                "ADMIN".equals(authority.getAuthority())
                        || ("USER".equals(authority.getAuthority()) && authentication.getName().equals(userId)))) {
            throw new AccessDeniedException("Order access denied");
        }
    }

    private String requireAdmin() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getAuthorities().stream().noneMatch(a -> "ADMIN".equals(a.getAuthority()))) {
            throw new AccessDeniedException("Shop staff only");
        }
        return authentication.getName();
    }
}
