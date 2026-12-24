package com.storebackend.service;

import com.storebackend.entities.Order;
import com.storebackend.entities.Product;
import com.storebackend.exceptions.BadRequestException;
import com.storebackend.models.OrderDTO;
import com.storebackend.repository.OrderRepository;
import com.storebackend.repository.ProductRepository;
import com.storebackend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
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

    public OrderService(OrderRepository orders, ProductRepository products, UserRepository users,
                        MongoTemplate mongo, @Value("${orders.shipping-cost:0.00}") BigDecimal shippingCost) {
        this.orders = orders;
        this.products = products;
        this.users = users;
        this.mongo = mongo;
        this.shippingCost = shippingCost.setScale(2, RoundingMode.UNNECESSARY);
        if (shippingCost.signum() < 0) throw new IllegalArgumentException("Shipping cost cannot be negative");
        new Decimal128(this.shippingCost);
    }

    public Order getOrder(String id) {
        if (id == null || id.isBlank()) throw new BadRequestException("Order ID is required");
        Order order = orders.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        authorize(order.getUser());
        return order;
    }

    @Transactional
    public Order newOrder(OrderDTO input) {
        Map<String, Integer> quantities = validate(input);
        authorize(input.getUser());
        requireUser(input.getUser());
        BigDecimal subtotal = priceAndReserve(Map.of(), quantities);
        return orders.save(new Order(input.getUser(), quantities, subtotal, shippingCost));
    }

    @Transactional
    public Order updateOrder(String id, OrderDTO input) {
        Order order = getOrder(id);
        requirePlaced(order);
        Map<String, Integer> quantities = validate(input);
        if (!Objects.equals(order.getVersion(), input.getVersion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order changed; refresh its version");
        }
        if (!order.getUser().equals(input.getUser())) {
            throw new BadRequestException("An order cannot be transferred to another user");
        }
        requireUser(order.getUser());
        BigDecimal subtotal = priceAndReserve(order.getProducts(), quantities);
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
        order.setStatus(Order.Status.CANCELLED);
        orders.save(order);
    }

    private void requirePlaced(Order order) {
        if (order.getStatus() != Order.Status.PLACED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cancelled or legacy orders cannot be changed");
        }
    }

    private void requireUser(String id) {
        if (!users.existsById(id)) throw new BadRequestException("User not found");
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

    private BigDecimal priceAndReserve(Map<String, Integer> previous, Map<String, Integer> next) {
        BigDecimal subtotal = new BigDecimal("0.00");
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
                    subtotal = subtotal.add(price.setScale(2, RoundingMode.UNNECESSARY)
                            .multiply(BigDecimal.valueOf(quantity)));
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
        return subtotal;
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
}
