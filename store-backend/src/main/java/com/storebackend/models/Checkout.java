package com.storebackend.models;

import com.storebackend.entities.Order;
import com.storebackend.exceptions.BadRequestException;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** What the customer reviewed. Only values re-read from inventory can become receipt prices. */
public record Checkout(String requestId, Order.Method method, Contact contact, String currency,
                       BigDecimal shippingCost, String pickup, Map<String, Item> items) {
    public record Item(int quantity, BigDecimal price, String name) {}

    public Map<String, Integer> quantities() {
        if (requestId == null || !requestId.matches("[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}")
                || items == null || items.isEmpty() || items.size() > 20
                || currency == null || shippingCost == null || method == null || contact == null
                || !contact.valid(method == Order.Method.DELIVERY)
                || method == Order.Method.PICKUP && (contact.address() != null || contact.country() != null)) {
            throw new BadRequestException("Invalid checkout");
        }
        Map<String, Integer> quantities = new TreeMap<>();
        items.forEach((id, item) -> {
            if (id == null || !id.matches("[a-zA-Z0-9_-]{1,64}") || item == null || item.quantity < 1
                    || item.quantity > 99 || item.price == null || item.name == null) {
                throw new BadRequestException("Invalid checkout item");
            }
            quantities.put(id, item.quantity);
        });
        return quantities;
    }

    public boolean matches(Order order) {
        if (order.getMethod() != method || !contact.equals(order.getContact()) || !currency.equals(order.getCurrency())
                || !Objects.equals(pickup, order.getPickup()) || shippingCost.compareTo(order.getShippingCost()) != 0
                || order.getLines().size() != items.size()) return false;
        return order.getLines().stream().allMatch(line -> {
            Item item = items.get(line.id());
            return item != null && item.quantity == line.quantity() && item.price.compareTo(line.price()) == 0
                    && item.name.equals(line.name());
        });
    }
}
