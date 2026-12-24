package com.storebackend.entities;

import com.storebackend.models.Contact;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

@Getter
@NoArgsConstructor
@Document(collection = "orders")
@CompoundIndex(name = "history", def = "{'user': 1, 'createdAt': -1, '_id': -1}")
public class Order {
    public enum Status { PLACED, CANCELLED }
    public enum Method { DELIVERY, PICKUP }
    public enum Payment { DUE, VOID }
    public record Line(String id, String name, String image, int quantity,
                       @Field(targetType = FieldType.DECIMAL128) BigDecimal price) {}

    @Id @Setter private String id;
    @Setter private String user;
    private Map<String, Integer> products;
    @Setter @Field(targetType = FieldType.DECIMAL128) private BigDecimal subtotal;
    @Setter @Field(targetType = FieldType.DECIMAL128) private BigDecimal shippingCost;
    // Missing status identifies legacy orders whose inventory was never reserved.
    @Setter private Status status;
    @Version @Setter private Long version;

    private Instant createdAt;
    private Method method;
    private String currency;
    private String pickup;
    private Contact contact;
    private List<Line> lines;
    private Payment payment;

    public Order(String user, Map<String, Integer> products, BigDecimal subtotal, BigDecimal shippingCost) {
        this.user = user;
        this.products = Map.copyOf(products);
        this.subtotal = subtotal;
        this.shippingCost = shippingCost;
        this.status = Status.PLACED;
        this.createdAt = Instant.now();
    }

    public Order(String id, String user, Map<String, Integer> products, BigDecimal subtotal, BigDecimal shippingCost,
                 Method method, String currency, String pickup, Contact contact, List<Line> lines) {
        this(user, products, subtotal, shippingCost);
        this.id = id;
        this.method = method;
        this.currency = currency;
        this.pickup = pickup;
        this.contact = contact;
        this.lines = List.copyOf(lines);
        this.payment = Payment.DUE;
    }

    public void cancel() {
        status = Status.CANCELLED;
        if (payment != null) payment = Payment.VOID;
    }

    public void setProducts(Map<String, Integer> products) {
        this.products = Map.copyOf(products);
    }

    public BigDecimal getTotal() {
        return subtotal == null || shippingCost == null ? null : subtotal.add(shippingCost);
    }
}
